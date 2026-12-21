package com.microgames.fallenempire.battle.combat;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.random.RandomGenerator;

import org.springframework.stereotype.Component;

import com.microgames.fallenempire.battle.entities.BattleAcquisition;
import com.microgames.fallenempire.battle.entities.BattleEndReason;
import com.microgames.fallenempire.battle.entities.BattleSide;
import com.microgames.fallenempire.battle.entities.BattleStack;
import com.microgames.fallenempire.battle.entities.BattleVisibility;
import com.microgames.fallenempire.battle.entities.IntelChannel;
import com.microgames.fallenempire.battle.entities.EmissionType;
import com.microgames.fallenempire.battle.entities.ModifierStat;
import com.microgames.fallenempire.battle.entities.SensorMode;
import com.microgames.fallenempire.battle.entities.SensorPower;
import com.microgames.fallenempire.battle.entities.ServicePriority;
import com.microgames.fallenempire.battle.entities.ShipClass;
import com.microgames.fallenempire.battle.entities.ShipClassWeapon;
import com.microgames.fallenempire.battle.entities.SideRole;
import com.microgames.fallenempire.battle.entities.StackStatus;
import com.microgames.fallenempire.battle.entities.Tactic;
import com.microgames.fallenempire.battle.entities.TrackingChannel;
import com.microgames.fallenempire.battle.entities.Weapon;
import com.microgames.fallenempire.battle.maneuvers.Bombing;
import com.microgames.fallenempire.battle.maneuvers.MissionControls;
import com.microgames.fallenempire.battle.maneuvers.Reconnaissance;
import com.microgames.fallenempire.battle.maneuvers.StackManeuvers;
import com.microgames.fallenempire.battle.objective.Morale;
import com.microgames.fallenempire.battle.objective.ObjectiveControl;
import com.microgames.fallenempire.battle.objective.ObjectiveReport;
import com.microgames.fallenempire.battle.rules.BattleRules;

/**
 * Resuelve el combate de un turno: visibilidad, adquisición, disparo simultáneo, daño y recursos del bando.
 * No toca la BD: trabaja sobre las entidades de CombatState (el servicio las guarda después).
 * El azar sale solo del RandomGenerator recibido, así que misma semilla + mismo estado = mismo resultado.
 *
 * Modelo: cada andanada se calcula con valores esperados (disparos x probabilidad de impacto x daño), con una
 * variación aleatoria de ±10 % por andanada. Es lo natural en un modelo de grupos con "bolsas" de casco y escudo,
 * y evita simular disparo a disparo.
 *
 * Objetivo: tras el combate, ObjectiveControl actualiza el control de Tierra de nadie y la moral de los bandos; un
 * bando con la moral a 0 pierde (BattleEndReason.MORALE).
 * Qué NO hace todavía: regenerar casco en Retaguardia, bufos de mando de la clase Capital ni la moral de cada clase
 * y grupo (el valor existe, pero aún no se usa).
 * Los grupos con las armas bloqueadas (FireControl: reconocimiento, bombardeo sin detectar, misión cancelada, retirada)
 * no disparan; el reconocimiento en misión responde el mismo tick en que le disparan. Tras el combate,
 * Reconnaissance.outcome decide si su misión fracasa (retirada), se cancela (vuelve al origen) o enciende los
 * postquemadores, y Bombing.outcome si el bombardeo ha sido detectado en la ida. El bombardeo que ataca prefiere a su
 * objetivo (pickTarget) y cumple si le lanza el torpedo (struckMissionTargets).
 */
@Component
public class CombatEngine {

    public TurnReport resolve(CombatState st, CombatCatalog cat, RandomGenerator rng) {
        StatResolver stats = new StatResolver(st.modifiers(), st.turn());
        Links links = new Links(st);
        initAmmo(st, cat);

        updateIntel(st, stats, links);
        updateTracking(st, cat, stats, links);

        List<Volley> volleys = fire(st, cat, stats, links, rng);
        // por andanada: daño al escudo, al casco, casco a través del escudo y lo que paró el blindaje
        List<double[]> dealt = new ArrayList<>();
        List<TurnReport.StackLoss> losses = applyDamage(st, volleys, rng, dealt);

        postTurn(st, stats);
        List<TurnReport.RepairReport> repairs = service(st, cat, stats);
        List<TurnReport.AmmoWarning> outOfAmmo = reloadAll(st, cat);
        ObjectiveReport objective = ObjectiveControl.resolve(st);
        Outcome outcome = checkEnd(st, cat);

        List<TurnReport.VolleyReport> volleyReports = new ArrayList<>();
        for (int i = 0; i < volleys.size(); i++) {
            Volley v = volleys.get(i);
            double[] d = dealt.get(i);
            volleyReports.add(new TurnReport.VolleyReport(v.shooter().getId(), v.target().getId(),
                    v.weapon().getCode(), v.shots(), v.intercepted(), v.hits(), v.rawDamage(), d[0], d[1], d[2],
                    d[3], v.flared()));
        }
        List<Long> destroyedIds = new ArrayList<>();
        for (BattleStack d : st.destroyedStacks()) {
            destroyedIds.add(d.getId());
        }
        List<TurnReport.SideStatus> statuses = new ArrayList<>();
        for (BattleSide side : List.of(st.attacker(), st.defender())) {
            statuses.add(new TurnReport.SideStatus(side.getSideRole(), side.getSupplies(),
                    side.getCommandPoints(), shipsOf(st, side)));
        }
        // Lo que pasa con el reconocimiento y la misión cancelada (Reconnaissance.outcome): fracasa si le disparan, se
        // cancela si lo detectan y, de vuelta, enciende los postquemadores.
        Set<Long> attacked = new HashSet<>();
        for (Volley v : volleys) {
            attacked.add(v.target().getId());
            v.target().setLastAttackedTurn(st.turn());
        }
        List<Long> failed = new ArrayList<>();
        List<Long> afterburnerReturns = new ArrayList<>();
        List<Long> cancelled = new ArrayList<>();
        List<Long> detected = new ArrayList<>();
        for (BattleStack s : st.allStacks()) {
            double enemyIntel = links.intel(st.enemyOf(s.getSide()), s);
            boolean wasAttacked = attacked.contains(s.getId());
            // Reconocimiento y misión cancelada: fracasa si le dispararon, se cancela si lo detectan (Reconnaissance).
            switch (Reconnaissance.outcome(s, enemyIntel, wasAttacked)) {
                case FAIL -> failed.add(s.getId());
                case CANCEL -> cancelled.add(s.getId());
                case AFTERBURNERS -> afterburnerReturns.add(s.getId());
                default -> { }
            }
            // Bombardeo en la ida: detectado si el enemigo lo ve o le disparan (Bombing).
            if (Bombing.outcome(s, enemyIntel, wasAttacked) == Bombing.Outcome.DETECTED) {
                detected.add(s.getId());
            }
        }
        return new TurnReport(st.turn(), volleyReports, losses, destroyedIds, failed, repairs, statuses,
                outcome.reason(), outcome.winner(), outOfAmmo, afterburnerReturns, objective, cancelled,
                detected, struckMissionTargets(st, volleys));
    }

    /**
     * Bombarderos que han lanzado su arma de misión (el torpedo) contra su objetivo este tick (misión cumplida, aunque
     * lo intercepten): Bombing.striking, Bombing.isStrikeWeapon y BattleStack.missionTargetId.
     */
    private static List<Long> struckMissionTargets(CombatState st, List<Volley> volleys) {
        Set<Long> struck = new java.util.TreeSet<>();
        for (Volley v : volleys) {
            BattleStack s = v.shooter();
            if (Bombing.striking(s) && Bombing.isStrikeWeapon(v.weapon())
                    && v.target().getId().equals(s.getMissionTargetId())) {
                struck.add(s.getId());
            }
        }
        return new ArrayList<>(struck);
    }

    // ---------- Quién combate ----------

    /**
     * Puede entrar en combate (rastrear y disparar) este tick. De viaje también, salvo con las armas bloqueadas
     * (FireControl: reconocimiento, misión cancelada o retirada).
     */
    static boolean canEngage(BattleStack s, int turn) {
        if (s.getShipCount() <= 0) {
            return false;
        }
        return !FireControl.weaponsLocked(s);   // bloqueadas: solo las bengalas (y devolver el fuego: fire)
    }

    // ---------- 1. Inteligencia ----------

    /**
     * Inteligencia de cada bando sobre cada grupo enemigo (IntelFormulas): con sus observadores activos se calcula el
     * objetivo y la velocidad, y la inteligencia se acerca al objetivo (sube a la velocidad del mejor observador o baja
     * al ritmo de pérdida, por el INFO_LOSS del grupo observado). La zona cuenta con los grupos del bando observado
     * (ZoneMass): bulto y enmascaramiento.
     */
    private void updateIntel(CombatState st, StatResolver stats, Links links) {
        for (BattleSide observer : st.sides()) {
            List<BattleStack> observers = observers(st, observer);
            BattleSide observed = st.enemyOf(observer);
            ZoneMass zones = ZoneMass.of(st, stats, st.stacksOf(observed));
            for (BattleStack target : st.stacksOf(observed)) {
                IntelReading reading = intelReading(st, stats, observers, target, zones);
                IntelFormulas.IntelTarget goal = reading.goal();
                BattleVisibility row = links.visibility(observer, target);
                double loss = stats.apply(ModifierStat.INFO_LOSS, target, 1.0);
                row.setIntel(IntelFormulas.step(row.getIntel(), goal.target(), goal.scanSpeed(), loss));
                row.setBestObserverId(gatherer(observers, goal));
                row.setDetectedBy(goal.target() > 0 ? reading.channel() : null);
                recordSignals(row, reading.signals());
            }
        }
    }

    /** Guarda la señal bruta de cada canal del tick (la de los disparos se pone a 0: la oye pulse, después). */
    static void recordSignals(BattleVisibility row, IntelSignals signals) {
        row.setRadarSignal(signals.radar());
        row.setElectronicSignal(signals.electronic());
        row.setThermalSignal(signals.thermal());
        row.setZoneSignal(signals.zone());
        row.setFireSignal(0);
    }

    /** El grupo que recolecta la inteligencia: el mejor observador, si su objetivo es mayor que 0; si no, null. */
    static Long gatherer(List<BattleStack> observers, IntelFormulas.IntelTarget goal) {
        if (goal.target() <= 0 || goal.bestIndex() < 0 || goal.bestIndex() >= observers.size()) {
            return null;
        }
        return observers.get(goal.bestIndex()).getId();
    }

    /** Grupos del bando que observan: los activos (no en tránsito). */
    static List<BattleStack> observers(CombatState st, BattleSide side) {
        List<BattleStack> result = new ArrayList<>();
        for (BattleStack s : st.stacksOf(side)) {
            if (!isInactive(s)) {
                result.add(s);
            }
        }
        return result;
    }

    /**
     * Objetivo y velocidad de escaneo de unos observadores sobre un blanco, por tres canales que junta
     * IntelFormulas.combine (manda el que más da, los otros suman un poco):
     *  - radar: la firma de radar del blanco frente a la que necesita su radar (cono × barrido ÷ potencia, distancia),
     *    con el techo de su frecuencia y su velocidad (cono, barrido y SENSORS / SENSORS_*_ZONE). Apagado en Pasivo;
     *  - pasivo electrónico: la emisión del radar del blanco frente a su sensibilidad electrónica (techo Posicionando);
     *  - pasivo térmico: la emisión de sus propulsores frente a su sensibilidad térmica (techo Analizando).
     * Cada observador suma sus naves y los puntos de su misión (INTEL_TARGET). Radar y térmico se enmascaran junto al
     * mayor de la zona (con la frecuencia del mejor observador de ese canal), y el bulto de la zona (radar y térmico
     * de todos sus grupos juntos, techo Contacto) es el mínimo.
     */
    static IntelFormulas.IntelTarget intelTarget(CombatState st, StatResolver stats, List<BattleStack> observers,
                                                 BattleStack target, ZoneMass zones) {
        return intelReading(st, stats, observers, target, zones).goal();
    }

    /**
     * El objetivo de un bando sobre un grupo, el canal que lo da (el más alto; ZONE si gana el bulto) y la señal bruta
     * de cada canal (solo informa).
     */
    record IntelReading(IntelFormulas.IntelTarget goal, IntelChannel channel, IntelSignals signals) {
    }

    static IntelReading intelReading(CombatState st, StatResolver stats, List<BattleStack> observers,
                                     BattleStack target, ZoneMass zones) {
        double signature = radarSignature(stats, target);
        double electronic = electronicEmission(stats, target);
        double thermal = thermalEmission(stats, target);
        int targetPosition = st.positionOf(target);
        int targetZone = st.zoneOf(target);
        double zoneSignature = zones.signature(targetZone);
        double zoneThermal = zones.thermal(targetZone);
        List<IntelFormulas.Observation> radar = new ArrayList<>();
        List<IntelFormulas.Observation> heardElectronic = new ArrayList<>();
        List<IntelFormulas.Observation> heardThermal = new ArrayList<>();
        List<IntelFormulas.Observation> bulkRadar = new ArrayList<>();
        List<IntelFormulas.Observation> bulkThermal = new ArrayList<>();
        for (BattleStack o : observers) {
            SensorProfile sensor = SensorProfile.of(o.getShipClass());
            int distance = Math.abs(st.positionOf(o) - targetPosition);
            SensorMode mode = MissionControls.sensorMode(o);   // el del jugador o el que fija su misión
            double power = sensorPower(o, mode, MissionControls.sensorPower(o));
            double speed = stats.apply(ModifierStat.SENSORS, o, 1.0);
            double mission = Math.max(0, stats.apply(ModifierStat.INTEL_TARGET, o, 0.0));
            double range = stats.apply(ModifierStat.SENSOR_RANGE, o, 1.0);
            // las listas en el orden de los observadores: el mejor de cada canal es su índice (gatherer)
            radar.add(sensor.observe(power, MissionControls.sensorSweep(o), speed, distance, range, signature, o.getShipCount(),
                    mission, mode.quality()));
            heardElectronic.add(sensor.hearElectronic(distance, range, electronic, o.getShipCount(), mission));
            heardThermal.add(sensor.hearThermal(distance, range, thermal, o.getShipCount(), mission));
            bulkRadar.add(sensor.observe(power, MissionControls.sensorSweep(o), speed, distance, range, zoneSignature,
                    o.getShipCount(), mission, mode.quality()));
            bulkThermal.add(sensor.hearThermal(distance, range, zoneThermal, o.getShipCount(), mission));
        }
        IntelFormulas.IntelTarget ownRadar = IntelFormulas.target(radar);
        IntelFormulas.IntelTarget ownThermal = IntelFormulas.target(heardThermal);
        IntelFormulas.IntelTarget maskedRadar = IntelFormulas.mask(ownRadar, signature,
                zones.biggestSignature(targetZone), frequencyOf(observers, ownRadar));
        IntelFormulas.IntelTarget ownElectronic = IntelFormulas.target(heardElectronic);
        IntelFormulas.IntelTarget maskedThermal = IntelFormulas.mask(ownThermal, thermal,
                zones.biggestThermal(targetZone), frequencyOf(observers, ownThermal));
        IntelFormulas.IntelTarget own = IntelFormulas.combine(List.of(maskedRadar, ownElectronic, maskedThermal));
        IntelFormulas.IntelTarget zoneSignal = IntelFormulas.combine(List.of(
                IntelFormulas.target(bulkRadar), IntelFormulas.target(bulkThermal)));
        IntelFormulas.IntelTarget bulk = IntelFormulas.bulk(zoneSignal);
        IntelFormulas.IntelTarget goal = IntelFormulas.withZone(own, bulk);
        IntelChannel channel = goal == bulk && bulk != own ? IntelChannel.ZONE
                : leadChannel(maskedRadar.target(), ownElectronic.target(), maskedThermal.target());
        IntelSignals signals = new IntelSignals(ownRadar.signal(), ownElectronic.signal(), ownThermal.signal(),
                zoneSignal.signal());
        return new IntelReading(goal, channel, signals);
    }

    /** Canal que da el objetivo más alto (en empate, radar, luego electrónico). */
    static IntelChannel leadChannel(double radar, double electronic, double thermal) {
        if (radar >= electronic && radar >= thermal) {
            return IntelChannel.RADAR;
        }
        return electronic >= thermal ? IntelChannel.ELECTRONIC : IntelChannel.THERMAL;
    }

    /** Frecuencia del sensor del mejor observador de un canal (la que rompe el enmascaramiento); 0 si no hay. */
    private static double frequencyOf(List<BattleStack> observers, IntelFormulas.IntelTarget channel) {
        int i = channel.bestIndex();
        return i < 0 || i >= observers.size() ? 0 : SensorProfile.of(observers.get(i).getShipClass()).frequency();
    }

    /**
     * Lo que hay de un bando en cada zona, para el bulto y el enmascaramiento: la suma y el mayor de las firmas de radar
     * y de las emisiones térmicas de sus grupos. Las naves del observador no cuentan.
     */
    record ZoneMass(double[] signatures, double[] thermals, double[] biggestSignatures, double[] biggestThermals) {

        static ZoneMass of(CombatState st, StatResolver stats, List<BattleStack> stacks) {
            int n = BattleRules.LAST_ZONE + 1;
            ZoneMass m = new ZoneMass(new double[n], new double[n], new double[n], new double[n]);
            for (BattleStack s : stacks) {
                int zone = st.zoneOf(s);
                if (zone < 0 || zone >= n) {
                    continue;
                }
                double sig = radarSignature(stats, s);
                double heat = thermalEmission(stats, s);
                m.signatures[zone] += sig;
                m.thermals[zone] += heat;
                m.biggestSignatures[zone] = Math.max(m.biggestSignatures[zone], sig);
                m.biggestThermals[zone] = Math.max(m.biggestThermals[zone], heat);
            }
            return m;
        }

        double signature(int zone) {
            return at(signatures, zone);
        }

        double thermal(int zone) {
            return at(thermals, zone);
        }

        double biggestSignature(int zone) {
            return at(biggestSignatures, zone);
        }

        double biggestThermal(int zone) {
            return at(biggestThermals, zone);
        }

        private static double at(double[] values, int zone) {
            return zone >= 0 && zone < values.length ? values[zone] : 0;
        }
    }

    /** Firma de grupo de serie (sin modificadores ni emisión): firma de la nave × factor del número de naves. */
    public static double baseGroupSignature(BattleStack s) {
        return s.getShipClass().getSignature() * IntelFormulas.groupFactor(s.getShipCount());
    }

    /** Firma con la que lo ve el radar: la física (tamaño, modificadores, tránsito) × el factor del número de naves. */
    public static double radarSignature(StatResolver stats, BattleStack s) {
        return physicalSignature(stats, s) * IntelFormulas.groupFactor(s.getShipCount());
    }

    /**
     * Emisión térmica del grupo (EmissionFormulas.groupThermal): la de su clase × la marcha (o los postquemadores
     * encendidos) × THERMAL_EMISSION × el tránsito × el factor del número de naves.
     */
    public static double thermalEmission(StatResolver stats, BattleStack s) {
        ShipClass c = s.getShipClass();
        double motion = StackManeuvers.afterburnersOn(s) ? c.getAfterburnerThermal()
                : EmissionFormulas.throttleFactor(StackManeuvers.throttle(s), StackManeuvers.CRUISE_THROTTLE);
        return EmissionFormulas.groupThermal(c.getThermalEmission(), motion,
                stats.apply(ModifierStat.THERMAL_EMISSION, s, 1.0) * transitFactor(s), s.getShipCount());
    }

    /** Emisión electrónica del grupo con su modo y su potencia (los del jugador o los que fija su misión). */
    public static double electronicEmission(StatResolver stats, BattleStack s) {
        return electronicEmission(stats, s, MissionControls.sensorMode(s), MissionControls.sensorPower(s));
    }

    /**
     * Emisión electrónica del grupo con ese modo y potencia (EmissionFormulas.groupElectronic): la del radar por nave
     * × lo que emite el modo (0 en Pasivo) × la potencia efectiva × ELECTRONIC_EMISSION × el tránsito × el factor del
     * número de naves. La tarjeta la usa para mostrar lo que delataría cada modo y potencia.
     */
    public static double electronicEmission(StatResolver stats, BattleStack s, SensorMode mode, SensorPower power) {
        SensorMode m = SensorMode.orDefault(mode);
        return EmissionFormulas.groupElectronic(s.getShipClass().getSensorEmission(), m.emission(),
                sensorPower(s, m, power), stats.apply(ModifierStat.ELECTRONIC_EMISSION, s, 1.0) * transitFactor(s),
                s.getShipCount());
    }

    /** En tránsito se le detecta peor por todos los canales (CombatFormulas.TRANSIT_SIGNATURE_MULTIPLIER). */
    private static double transitFactor(BattleStack s) {
        return s.getStatus() == StackStatus.IN_TRANSIT ? CombatFormulas.TRANSIT_SIGNATURE_MULTIPLIER : 1.0;
    }

    /**
     * Potencia efectiva de los sensores del grupo (IntelFormulas.powerFactor): la de su sensor × el ajuste elegido; solo
     * actúa en Activo (SensorMode.powered): en Pasivo, ×1.
     */
    public static double sensorPower(BattleStack s, SensorMode mode, SensorPower power) {
        return sensorPower(s.getShipClass(), mode, power);
    }

    /** Lo mismo para una clase (tarjeta del grupo y muestras de la herramienta). */
    public static double sensorPower(ShipClass c, SensorMode mode, SensorPower power) {
        if (!SensorMode.orDefault(mode).powered()) {
            return 1.0;   // en Pasivo la potencia no actúa: ni la del sensor ni el ajuste
        }
        return IntelFormulas.powerFactor(c.getSensorPower(), SensorPower.orDefault(power).factor());
    }

    // ---------- 2. Rastreo (computadora de tiro del grupo) y fijación propia de las armas ----------

    /**
     * Cada grupo tiene una computadora de tiro (ShipClass.trackTypes y trackAcquisition) con un pool de pistas
     * (ranura 0): los tipos que da su computadora, sin límite, entre principal, prioritaria, oportunidad y objetivo
     * (TrackingChannel.POOL). Las armas no rastrean: disparan a una pista cuya barra llega a su umbral. Los misiles y
     * torpedos (Weapon.lockTicks) además fijan su blanco a partir de la pista, y esa fijación se gasta al disparar. Las
     * reglas y constantes están en TrackingFormulas; cada paso es un método propio:
     *  1. keepPool: las pistas cuyo blanco no se puede rastrear (ninguna de sus armas tiene la inteligencia que pide
     *     sobre él o le alcanza) pierden barra poco a poco y se sueltan al quedar casi vacías.
     *  1b. chooseObjective: la pista Objetivo sigue solo al blanco objetivo de la misión (BattleStack.missionTargetId),
     *     y las demás ya no lo eligen. Es una pista más: las armas eligen entre las listas por daño esperado.
     *  2. choosePriority: el blanco que elige el jugador (BattleStack.priorityTargetId) o, si no, el que más vale para
     *     el grupo (daño esperado de todas sus armas); solo cambia si el nuevo vale un 25 % más.
     *  3. choosePrincipal: vacía, adopta la prioritaria con su barra (y la prioritaria busca otro) o el que más vale. La prioritaria pasa a principal
     *     (y la principal a prioritaria, sin perder ninguna barra) cuando su barra ya es tan alta y su blanco vale un
     *     50 % más (el del jugador, sin margen), o cuando el blanco de la principal no se puede rastrear.
     *  4. chooseOpportunity: lo que vale × lo rápido que se rastrea, mejor cerca; cambia si otro es un 25 % mejor o si
     *     su blanco ya no se puede rastrear (la oportunidad pasó).
     *  5. Sube la barra de cada pista (la de oportunidad, más deprisa).
     *  6. updateWeaponLock: cada misil o torpedo elige su blanco entre las pistas listas para él y sube su fijación
     *     según la pista de ese blanco.
     */
    private void updateTracking(CombatState st, CombatCatalog cat, StatResolver stats, Links links) {
        for (BattleStack shooter : st.allStacks()) {
            // Rastrea quien puede entrar en combate (canEngage). El reconocimiento en misión sigue rastreando con las
            // armas bloqueadas, para poder devolver el fuego.
            boolean tracks = canEngage(shooter, st.turn())
                    || (shooter.getShipCount() > 0 && FireControl.keepsTracking(shooter));
            if (!tracks) {
                continue;
            }
            List<ShipClassWeapon> weapons = cat.loadout(shooter.getShipClass().getId()).stream()
                    .filter(s -> !s.getWeapon().isPassive()).toList();
            if (weapons.isEmpty()) {
                continue;
            }
            updateTracks(st, cat, stats, links, shooter, weapons);
            for (ShipClassWeapon slot : weapons) {
                if (TrackingFormulas.needsWeaponLock(slot.getWeapon().getLockTicks())) {
                    updateWeaponLock(st, cat, stats, links, shooter, slot);
                }
            }
        }
    }

    /** Lo que hace falta para elegir las pistas de un grupo en un tick. */
    private record TrackContext(CombatState st, CombatCatalog cat, StatResolver stats, Links links,
                                BattleStack shooter, List<ShipClassWeapon> weapons, List<BattleStack> candidates,
                                Map<TrackingChannel, BattleAcquisition> pool, Map<Long, Double> values) {
        boolean has(TrackingChannel ch) {
            return shooter.getShipClass().hasTrack(ch);   // los tipos de pista de su computadora de tiro
        }

        boolean trackable(BattleStack t) {
            return candidates.contains(t);
        }

        /** El blanco ya lo sigue otra pista distinta de 'ch'. */
        boolean takenByOther(TrackingChannel ch, BattleStack t) {
            return pool.entrySet().stream().anyMatch(e -> e.getKey() != ch && e.getValue().getTargetStack() == t);
        }
    }

    private void updateTracks(CombatState st, CombatCatalog cat, StatResolver stats, Links links, BattleStack shooter,
                              List<ShipClassWeapon> weapons) {
        List<BattleStack> candidates = new ArrayList<>();
        for (BattleStack t : st.stacksOf(st.enemyOf(shooter.getSide()))) {
            if (weapons.stream().anyMatch(s -> trackable(st, cat, stats, links, shooter, s.getWeapon(), t))) {
                candidates.add(t);
            }
        }
        TrackContext ctx = new TrackContext(st, cat, stats, links, shooter, weapons, candidates,
                new java.util.EnumMap<>(TrackingChannel.class),
                new HashMap<>());
        keepPool(ctx);
        if (ctx.has(TrackingChannel.OBJECTIVE)) {
            chooseObjective(ctx);   // primero: las demás pistas no siguen al objetivo de la misión
        }
        if (ctx.has(TrackingChannel.PRIORITY)) {
            choosePriority(ctx);
        }
        if (ctx.has(TrackingChannel.PRINCIPAL)) {
            choosePrincipal(ctx);
        }
        if (ctx.has(TrackingChannel.OPPORTUNITY)) {
            chooseOpportunity(ctx);
        }
        for (BattleAcquisition a : ctx.pool().values()) {
            BattleStack t = a.getTargetStack();
            if (ctx.trackable(t)) {
                a.setProgress(TrackingFormulas.grown(a.getProgress(),
                        trackRate(stats, links, shooter, t, a.getChannel() == TrackingChannel.OPPORTUNITY)));
            }
        }
    }

    /** 1. Las pistas que ya tenía: las que no se pueden rastrear pierden barra; sin barra (o sin pista libre), se sueltan. */
    private static void keepPool(TrackContext ctx) {
        for (BattleAcquisition a : ctx.links().rowsOf(ctx.shooter(), BattleAcquisition.POOL_SLOT)) {
            TrackingChannel ch = a.getChannel();
            if (ch == null || !ch.isPool() || !ctx.has(ch) || ctx.pool().containsKey(ch)
                    || a.getTargetStack().getShipCount() <= 0) {
                ctx.links().drop(a);
                continue;
            }
            if (!ctx.trackable(a.getTargetStack())) {
                a.setProgress(TrackingFormulas.decayed(a.getProgress(), ctx.shooter().getShipClass().getTrackRetention()));
                if (TrackingFormulas.lost(a.getProgress())) {
                    ctx.links().drop(a);
                    continue;
                }
            }
            ctx.pool().put(ch, a);
        }
    }

    /**
     * 1b. Pista Objetivo: solo sigue al blanco objetivo de la misión del grupo (BattleStack.missionTargetId). Si otra
     * pista ya lo seguía, se cambian los papeles (con su barra). Sin objetivo, la pista se suelta; si el objetivo no se
     * puede rastrear ahora, conserva la pista (pierde barra en keepPool) o espera.
     */
    private static void chooseObjective(TrackContext ctx) {
        BattleAcquisition current = ctx.pool().get(TrackingChannel.OBJECTIVE);
        BattleStack target = missionTarget(ctx.st(), ctx.shooter());
        if (target == null) {
            if (current != null) {
                ctx.links().drop(current);
                ctx.pool().remove(TrackingChannel.OBJECTIVE);
            }
            return;
        }
        if (current != null && current.getTargetStack() == target) {
            return;
        }
        if (ctx.trackable(target)) {
            assign(ctx, TrackingChannel.OBJECTIVE, target);
        } else if (current != null) {
            ctx.links().drop(current);   // seguía a otro: el objetivo ha cambiado
            ctx.pool().remove(TrackingChannel.OBJECTIVE);
        }
    }

    /** Blanco objetivo de la misión del grupo si sigue vivo en el bando enemigo; null si no hay. */
    private static BattleStack missionTarget(CombatState st, BattleStack shooter) {
        Long id = shooter.getMissionTargetId();
        if (id == null) {
            return null;
        }
        return st.stacksOf(st.enemyOf(shooter.getSide())).stream()
                .filter(s -> s.getId().equals(id) && s.getShipCount() > 0).findFirst().orElse(null);
    }

    /** 2. Pista prioritaria: la del jugador o la que más vale para el grupo. */
    private void choosePriority(TrackContext ctx) {
        BattleStack pinned = pinnedTarget(ctx.st(), ctx.shooter());
        if (pinned != null) {
            BattleAcquisition principal = ctx.pool().get(TrackingChannel.PRINCIPAL);
            BattleAcquisition objective = ctx.pool().get(TrackingChannel.OBJECTIVE);
            // ya lo sigue la principal o la de Objetivo: la prioritaria queda para otro
            boolean alreadyPrincipal = (principal != null && principal.getTargetStack() == pinned)
                    || (objective != null && objective.getTargetStack() == pinned);
            if (ctx.trackable(pinned) && !alreadyPrincipal) {
                assign(ctx, TrackingChannel.PRIORITY, pinned);
            }
            if (!alreadyPrincipal) {
                return;   // aunque no se vea ahora, la prioritaria sigue siendo la del jugador
            }
        }
        BattleAcquisition current = ctx.pool().get(TrackingChannel.PRIORITY);
        BattleStack best = bestByValue(ctx, TrackingChannel.PRIORITY);
        if (best == null || (current != null && current.getTargetStack() == best)) {
            return;
        }
        if (current == null || !ctx.trackable(current.getTargetStack())
                || TrackingFormulas.worthSwitching(value(ctx, current.getTargetStack()), value(ctx, best),
                        TrackingFormulas.CHANNEL_SWITCH_MARGIN)) {
            assign(ctx, TrackingChannel.PRIORITY, best);
        }
    }

    /** 3. Pista principal: estable; solo la releva la prioritaria. */
    private void choosePrincipal(TrackContext ctx) {
        BattleAcquisition principal = ctx.pool().get(TrackingChannel.PRINCIPAL);
        BattleAcquisition priority = ctx.pool().get(TrackingChannel.PRIORITY);
        if (principal == null) {
            if (priority != null) {
                swap(ctx, TrackingChannel.PRIORITY, TrackingChannel.PRINCIPAL);
                if (pinnedTarget(ctx.st(), ctx.shooter()) == null) {
                    choosePriority(ctx);   // la prioritaria queda libre: busca otro
                }
            } else {
                BattleStack best = bestByValue(ctx, TrackingChannel.PRINCIPAL);
                if (best != null) {
                    assign(ctx, TrackingChannel.PRINCIPAL, best);
                }
            }
            return;
        }
        if (priority == null || !ctx.trackable(priority.getTargetStack())
                || priority.getProgress() < principal.getProgress() - 1e-9) {
            if (priority != null && ctx.trackable(priority.getTargetStack()) && !ctx.trackable(principal.getTargetStack())
                    && priority.getProgress() > principal.getProgress()) {
                swap(ctx, TrackingChannel.PRIORITY, TrackingChannel.PRINCIPAL);   // la principal se ha perdido
            }
            return;
        }
        boolean pinned = priority.getTargetStack() == pinnedTarget(ctx.st(), ctx.shooter());
        if (pinned || !ctx.trackable(principal.getTargetStack())
                || TrackingFormulas.worthSwitching(value(ctx, principal.getTargetStack()),
                        value(ctx, priority.getTargetStack()), TrackingFormulas.PRINCIPAL_SWITCH_MARGIN)) {
            swap(ctx, TrackingChannel.PRIORITY, TrackingChannel.PRINCIPAL);
        }
    }

    /** 4. Pista de oportunidad: lo que se puede aprovechar ahora. */
    private void chooseOpportunity(TrackContext ctx) {
        BattleAcquisition current = ctx.pool().get(TrackingChannel.OPPORTUNITY);
        BattleStack best = null;
        double bestScore = -1;
        int bestDistance = Integer.MAX_VALUE;
        for (BattleStack t : ctx.candidates()) {
            if (ctx.takenByOther(TrackingChannel.OPPORTUNITY, t)) {
                continue;
            }
            double score = opportunityScore(ctx, t);
            int d = distance(ctx.st(), ctx.cat(), ctx.shooter(), t);
            if (score > bestScore + 1e-12 || (Math.abs(score - bestScore) <= 1e-12 && d < bestDistance)) {
                best = t;
                bestScore = score;
                bestDistance = d;
            }
        }
        if (best == null || (current != null && current.getTargetStack() == best)) {
            return;
        }
        if (current == null || !ctx.trackable(current.getTargetStack())
                || TrackingFormulas.worthSwitching(opportunityScore(ctx, current.getTargetStack()), bestScore,
                        TrackingFormulas.CHANNEL_SWITCH_MARGIN)) {
            assign(ctx, TrackingChannel.OPPORTUNITY, best);
        }
    }

    private double opportunityScore(TrackContext ctx, BattleStack t) {
        return TrackingFormulas.opportunityScore(value(ctx, t),
                trackRate(ctx.stats(), ctx.links(), ctx.shooter(), t, true),
                CombatFormulas.distanceSteps(distance(ctx.st(), ctx.cat(), ctx.shooter(), t)));
    }

    /** El que más vale para el grupo entre los que puede elegir y no sigue otra pista. Empate: el más cercano. */
    private BattleStack bestByValue(TrackContext ctx, TrackingChannel ch) {
        BattleStack best = null;
        double bestValue = -1;
        int bestDistance = Integer.MAX_VALUE;
        for (BattleStack t : ctx.candidates()) {
            if (ctx.takenByOther(ch, t)) {
                continue;
            }
            double v = value(ctx, t);
            int d = distance(ctx.st(), ctx.cat(), ctx.shooter(), t);
            if (v > bestValue + 1e-12 || (Math.abs(v - bestValue) <= 1e-12 && d < bestDistance)) {
                best = t;
                bestValue = v;
                bestDistance = d;
            }
        }
        return best;
    }

    /** Lo que vale un blanco para el grupo: el daño esperado de todas sus armas que le alcanzan (calculado una vez). */
    private double value(TrackContext ctx, BattleStack t) {
        return ctx.values().computeIfAbsent(t.getId(), k -> {
            double total = 0;
            for (ShipClassWeapon slot : ctx.weapons()) {
                if (trackable(ctx.st(), ctx.cat(), ctx.stats(), ctx.links(), ctx.shooter(), slot.getWeapon(), t)) {
                    total += expectedDamage(ctx.st(), ctx.cat(), ctx.stats(), ctx.links(), ctx.shooter(), slot, t);
                }
            }
            return total;
        });
    }

    /**
     * Pone el blanco en esa pista. Si otra pista ya lo seguía, se cambian los papeles (ninguna pierde su barra); si no,
     * la pista suelta lo suyo y empieza de cero.
     */
    private static void assign(TrackContext ctx, TrackingChannel ch, BattleStack target) {
        BattleAcquisition current = ctx.pool().get(ch);
        if (current != null && current.getTargetStack() == target) {
            return;
        }
        TrackingChannel holder = ctx.pool().entrySet().stream().filter(e -> e.getValue().getTargetStack() == target)
                .map(Map.Entry::getKey).findFirst().orElse(null);
        if (holder != null) {
            swap(ctx, holder, ch);
            return;
        }
        if (current != null) {
            ctx.links().drop(current);
        }
        ctx.pool().put(ch, ctx.links().track(ctx.shooter(), BattleAcquisition.POOL_SLOT, target, ch));
    }

    /** Cambia los papeles de dos pistas (o mueve una a la otra si esta está vacía), con sus barras. */
    private static void swap(TrackContext ctx, TrackingChannel a, TrackingChannel b) {
        BattleAcquisition ra = ctx.pool().remove(a);
        BattleAcquisition rb = ctx.pool().remove(b);
        if (ra != null) {
            ra.setChannel(b);
            ctx.pool().put(b, ra);
        }
        if (rb != null) {
            rb.setChannel(a);
            ctx.pool().put(a, rb);
        }
    }

    /** Blanco prioritario del jugador si sigue vivo en el bando enemigo; si ya no existe, se borra. */
    private static BattleStack pinnedTarget(CombatState st, BattleStack shooter) {
        Long id = shooter.getPriorityTargetId();
        if (id == null) {
            return null;
        }
        BattleStack t = st.stacksOf(st.enemyOf(shooter.getSide())).stream()
                .filter(s -> s.getId().equals(id) && s.getShipCount() > 0).findFirst().orElse(null);
        if (t == null) {
            shooter.setPriorityTargetId(null);
        }
        return t;
    }

    /**
     * 6. Fijación propia de un misil o torpedo: elige su blanco entre las pistas listas para él (el objetivo del
     * bombardeo en misión o el del jugador, si está; si no, el de más daño esperado, y solo cambia si otro vale un 50 %
     * más: perdería la fijación) y la sube
     * según la pista de ese blanco.
     */
    private void updateWeaponLock(CombatState st, CombatCatalog cat, StatResolver stats, Links links,
                                  BattleStack shooter, ShipClassWeapon slot) {
        Weapon w = slot.getWeapon();
        List<BattleStack> ready = new ArrayList<>();
        for (BattleStack t : st.stacksOf(st.enemyOf(shooter.getSide()))) {
            if (trackReady(st, cat, stats, links, shooter, w, t)) {
                ready.add(t);
            }
        }
        BattleAcquisition lock = null;
        for (BattleAcquisition a : links.rowsOf(shooter, slot.getSlot())) {
            if (lock == null && a.getChannel() == TrackingChannel.WEAPON && ready.contains(a.getTargetStack())) {
                lock = a;
            } else {
                links.drop(a);
            }
        }
        // El bombardeo en misión fija al objetivo de la misión; si no, el blanco que eligió el jugador.
        BattleStack objective = Bombing.inMission(shooter) ? missionTarget(st, shooter) : null;
        BattleStack pinned = objective != null && ready.contains(objective) ? objective : pinnedTarget(st, shooter);
        BattleStack best = ready.contains(pinned) ? pinned : null;
        if (best == null) {
            double bestScore = -1;
            for (BattleStack t : ready) {
                double score = expectedDamage(st, cat, stats, links, shooter, slot, t);
                if (score > bestScore + 1e-12) {
                    best = t;
                    bestScore = score;
                }
            }
        }
        if (best == null) {
            return;
        }
        if (lock == null) {
            lock = links.track(shooter, slot.getSlot(), best, TrackingChannel.WEAPON);
        } else if (lock.getTargetStack() != best && (best == pinned || TrackingFormulas.worthSwitching(
                expectedDamage(st, cat, stats, links, shooter, slot, lock.getTargetStack()),
                expectedDamage(st, cat, stats, links, shooter, slot, best), TrackingFormulas.WEAPON_SWITCH_MARGIN))) {
            links.drop(lock);
            lock = links.track(shooter, slot.getSlot(), best, TrackingChannel.WEAPON);
        }
        BattleAcquisition track = links.acquisitionOrNull(shooter, BattleAcquisition.POOL_SLOT, lock.getTargetStack());
        lock.setProgress(TrackingFormulas.grown(lock.getProgress(),
                TrackingFormulas.weaponLockRate(track == null ? 0 : track.getProgress(), w.getLockTicks())));
    }

    /** El arma puede seguir al blanco y la pista del grupo sobre él llega a su umbral. */
    private static boolean trackReady(CombatState st, CombatCatalog cat, StatResolver stats, Links links,
                                      BattleStack shooter, Weapon w, BattleStack t) {
        if (!trackable(st, cat, stats, links, shooter, w, t)) {
            return false;
        }
        BattleAcquisition track = links.acquisitionOrNull(shooter, BattleAcquisition.POOL_SLOT, t);
        return track != null && TrackingFormulas.ready(track.getProgress(), w.getLockThreshold());
    }

    /** Lo que sube en un tick la pista del grupo sobre el blanco (TrackingFormulas.trackRate). */
    static double trackRate(StatResolver stats, Links links, BattleStack shooter, BattleStack t, boolean opportunity) {
        return TrackingFormulas.trackRate(
                stats.apply(ModifierStat.ACQUISITION, shooter, shooter.getShipClass().getTrackAcquisition()),
                stats.apply(ModifierStat.TRACKABILITY, t, 1.0), links.intel(shooter.getSide(), t), opportunity,
                shooter.getShipClass().getTrackOpportunityBonus());
    }

    /**
     * Daño esperado de una andanada del arma contra el blanco: disparos × impacto × daño efectivo de un impacto sobre
     * su nave media (escudo con su dureza, paso al casco y blindaje: impactValue), por el peso del tamaño preferido del
     * arma, por la prioridad de su clase si se conoce (TrackingFormulas.classPriority) y casi nada si apenas se le acierta
     * (focusWeight). No mira lo que disparan las demás armas: el daño de sobra lo reparten el fuego concentrado y el
     * disperso.
     */
    private double expectedDamage(CombatState st, CombatCatalog cat, StatResolver stats, Links links,
                                  BattleStack shooter, ShipClassWeapon slot, BattleStack t) {
        Weapon w = slot.getWeapon();
        int distance = distance(st, cat, shooter, t);
        double hit = hitChance(cat, stats, links, shooter, w, t, distance);
        double intel = links.intel(shooter.getSide(), t);
        TargetEstimate estimate = TargetEstimate.of(t, intel, cat);
        double useful = Math.min(estimate.lifeLeft(),   // más daño del que le queda no sirve (un grupo de 1 nave)
                (double) slot.getMounts() * shooter.getShipCount() * hit * impactValue(stats, shooter, w, t, estimate));
        double score = useful * TrackingFormulas.focusWeight(hit)
                * TrackingFormulas.classPriority(t.getShipClass().getTargetPriority(), intel);
        if (w.getPreferredSize() != null && w.getPreferredSize() == t.getShipClass().getSize()) {
            score *= CombatFormulas.PREFERRED_TARGET_WEIGHT;   // prioridad de objetivo del arma
        }
        return score;
    }

    /** El arma puede seguir al blanco: tiene sobre él la inteligencia mínima del arma y le alcanza. */
    private static boolean trackable(CombatState st, CombatCatalog cat, StatResolver stats, Links links,
                                     BattleStack shooter, Weapon w, BattleStack t) {
        if (!TrackingFormulas.intelEnough(links.intel(shooter.getSide(), t), w.getMinIntel())) {
            return false;
        }
        int zones = Math.abs(st.zoneOf(shooter) - st.zoneOf(t));
        if (zones > stats.apply(ModifierStat.REACH, shooter, NO_REACH_LIMIT) + 1e-9) {
            return false;   // REACH limita a cuántas zonas disparan sus armas
        }
        return cat.reaches(w, distance(st, cat, shooter, t));
    }

    /** Distancia entre dos grupos: unidades del eje entre sus posiciones (también a mitad de viaje). */
    private static int distance(CombatState st, CombatCatalog cat, BattleStack shooter, BattleStack target) {
        return Math.abs(st.positionOf(shooter) - st.positionOf(target));
    }

    // ---------- 3. Disparo (se calcula todo con el estado de inicio de turno) ----------

    private List<Volley> fire(CombatState st, CombatCatalog cat, StatResolver stats, Links links,
                              RandomGenerator rng) {
        List<Volley> volleys = new ArrayList<>();
        Map<Long, Double> interceptLeft = new HashMap<>();   // misiles que aún puede atacar cada grupo este turno
        Map<Long, Long> interceptsMade = new HashMap<>();    // intentos de intercepción: cada uno ocupa un arma antiaérea

        // 1. Disparan los grupos que pueden combatir.
        shoot(fireTasks(st, cat, stats, links, s -> canEngage(s, st.turn())), st, cat, stats, links, rng, volleys,
                interceptLeft, interceptsMade);
        // 2. Devolver el fuego: los grupos con las armas bloqueadas que responden (FireControl.returnsFire) disparan en
        //    el mismo tick en que les han disparado. Es simultáneo: el daño se aplica después de todos los disparos.
        Set<Long> attacked = new HashSet<>();
        for (Volley v : volleys) {
            attacked.add(v.target().getId());
        }
        shoot(fireTasks(st, cat, stats, links, s -> s.getShipCount() > 0 && !canEngage(s, st.turn())
                        && FireControl.returnsFire(s) && attacked.contains(s.getId())),
                st, cat, stats, links, rng, volleys, interceptLeft, interceptsMade);
        pulse(st, volleys, links, stats);
        return volleys;
    }

    /** Armas listas de los grupos que disparan en esta pasada, ordenadas para disparar (fireOrder). */
    private List<FireTask> fireTasks(CombatState st, CombatCatalog cat, StatResolver stats, Links links,
                                     java.util.function.Predicate<BattleStack> shooters) {
        // Las armas listas disparan de una en una (fireOrder): primero los misiles, luego las que más daño esperan hacer.
        List<FireTask> tasks = new ArrayList<>();
        for (BattleStack shooter : st.allStacks()) {
            if (!shooters.test(shooter)) {
                continue;
            }
            for (ShipClassWeapon slot : cat.loadout(shooter.getShipClass().getId())) {
                if (!weaponReady(st, shooter, slot) || FireControl.weaponLocked(shooter, slot.getWeapon())) {
                    continue;   // sin cargar, recargando o bloqueada por su situación (el torpedo del bombardeo)
                }
                double best = -1;
                for (BattleStack t : st.stacksOf(st.enemyOf(shooter.getSide()))) {
                    if (canAttack(st, cat, stats, links, shooter, slot, t)) {
                        best = Math.max(best, expectedDamage(st, cat, stats, links, shooter, slot, t));
                    }
                }
                if (best >= 0) {
                    tasks.add(new FireTask(shooter, slot, best));
                }
            }
        }
        tasks.sort(fireOrder());
        return tasks;
    }

    /** Dispara las armas de la pasada, en su orden, y añade sus andanadas a volleys. */
    private void shoot(List<FireTask> tasks, CombatState st, CombatCatalog cat, StatResolver stats, Links links,
                       RandomGenerator rng, List<Volley> volleys, Map<Long, Double> interceptLeft,
                       Map<Long, Long> interceptsMade) {
        for (FireTask task : tasks) {
            BattleStack shooter = task.shooter();
            ShipClassWeapon slot = task.slot();
            int slotNo = slot.getSlot();
            Weapon w = slot.getWeapon();
            // Cada disparo del arma gasta 1 munición por nave; con cadencia menor que 1 dispara varias veces por turno.
            boolean firedAny = false;
            double cadence = w.getCadence();
            for (int round = 0; round < Ammo.shotsPerTurn(cadence) && Ammo.loaded(shooter, slotNo); round++) {
            BattleStack target = pickTarget(st, cat, stats, links, shooter, slot);
            if (target == null) {
                break;
            }
            int distance = distance(st, cat, shooter, target);

            long shots = (long) slot.getMounts() * shooter.getShipCount();
            // Cada intento de intercepción de este turno ha ocupado un arma antiaérea del grupo.
            if (w.getInterceptCapacity() > 0) {
                long busy = interceptsMade.getOrDefault(shooter.getId(), 0L);
                long lost = Math.min(shots, busy);
                interceptsMade.put(shooter.getId(), busy - lost);
                shots -= lost;
                if (shots <= 0) {
                    break;   // todas sus armas antiaéreas están interceptando
                }
            }

            // Defensa contra misiles: primero los antiaéreos que cubren al blanco (los más avanzados primero), luego
            // la defensa propia del blanco. Las dos rinden más cuanto más lejos se lanzó el misil.
            List<BattleStack> escorts = w.isInterceptable() ? escortsOf(st, cat, target) : List.of();
            ShipClassWeapon flares = w.isInterceptable()
                    ? Countermeasures.slotOf(cat.loadout(target.getShipClass().getId())) : null;
            double selfDefense = flares == null ? 0
                    : CombatFormulas.missileStopChance(flares.getWeapon().getSelfDefense(), distance,
                            w.getMissileSpeed());
            int shooterPosition = st.positionOf(shooter);

            double chance = hitChance(cat, stats, links, shooter, w, target, distance);
            double damagePerHit = baseDamage(cat, stats, shooter, w, target);   // sin dado: el azar está en los impactos
            double armorFactor = armorFactor(stats, shooter, w, target);
            double penetration = stats.apply(ModifierStat.PENETRATION, shooter, w.getPenetration());

            // Cada disparo tira su dado. Una cuarta parte de las naves hace fuego focalizado (sus impactos forman el
            // paquete de esa nave); el resto, disperso. Un misil puede caer antes ante los antiaéreos o la defensa
            // propia del blanco.
            // Las armas ocupadas interceptando son las últimas (las del fuego disperso).
            int focusShips = CombatFormulas.focusShips(shooter.getShipCount(),
                    stats.apply(ModifierStat.FOCUS_FIRE, shooter, 1.0));
            int[] focusHits = new int[focusShips];
            int spreadHits = 0;
            long intercepted = 0;
            long flaredOff = 0;
            long fired = 0;
            for (int ship = 0; ship < shooter.getShipCount(); ship++) {
                for (int m = 0; m < slot.getMounts(); m++) {
                    if (fired++ >= shots) {
                        break;
                    }
                    MissileStop stop = w.isInterceptable()
                            ? missileStopped(st, cat, stats, escorts, interceptLeft, interceptsMade,
                                    shooterPosition, w.getMissileSpeed(), target, flares, selfDefense, rng)
                            : MissileStop.NONE;
                    if (stop != MissileStop.NONE) {
                        intercepted++;
                        if (stop == MissileStop.FLARES) {
                            flaredOff++;
                        }
                        continue;
                    }
                    if (rng.nextDouble() < chance) {
                        if (ship < focusShips) {
                            focusHits[ship]++;
                        } else {
                            spreadHits++;
                        }
                    }
                }
            }
            int hits = spreadHits;
            for (int h : focusHits) {
                hits += h;
            }

            volleys.add(new Volley(shooter, target, w, shots, intercepted, flaredOff, hits, damagePerHit, armorFactor,
                    penetration, focusHits, spreadHits));

            Ammo.consume(shooter, slotNo, 1.0);
            spendWeaponLock(links, shooter, slot, target);
            ActiveCombat.mark(shooter, st.turn());
            ActiveCombat.mark(target, st.turn());
            firedAny = true;
            shooter.setTargetId(slotNo, target.getId());
            shooter.setFiredTurn(slotNo, st.turn());
            }
            // Con cargador, el siguiente disparo espera su cadencia; vacío, la recarga la fija Ammo.reload al final.
            if (firedAny) {
                int next = st.turn() + (Ammo.loaded(shooter, slotNo) ? Ammo.interval(cadence) : 1);
                shooter.setReadyAt(slotNo, next);
            }
        }
    }

    /**
     * Disparar delata al grupo con un pulso (docs/diseno-sensores.md): cada andanada emite la emisión de su arma ×
     * disparos^0,68 (IntelFormulas.volleyEmission) por su canal, × REVEAL del que dispara. Lo de cada grupo se suma
     * por canal; los observadores enemigos lo oyen con su sensor pasivo (distancia,
     * sensibilidad y techo del canal) y la inteligencia salta la mitad del camino hacia ese objetivo
     * (IntelFormulas.pulsed). Si nadie lo oye, nada. Se aplica al terminar todos los disparos, así ambos bandos disparan
     * con lo que sabían al empezar el tick.
     */
    private static void pulse(CombatState st, List<Volley> volleys, Links links, StatResolver stats) {
        Map<Long, BattleStack> shooters = new LinkedHashMap<>();
        Map<Long, double[]> emissions = new HashMap<>();   // por grupo: { térmica, electrónica }
        for (Volley v : volleys) {
            Weapon w = v.weapon();
            double factor = stats.apply(ModifierStat.REVEAL, v.shooter(), 1.0);
            double e = IntelFormulas.volleyEmission(w.getEmission(), v.shots()) * factor;
            if (e <= 0) {
                continue;
            }
            shooters.putIfAbsent(v.shooter().getId(), v.shooter());
            double[] byType = emissions.computeIfAbsent(v.shooter().getId(), id -> new double[2]);
            byType[w.getEmissionType() == EmissionType.ELECTRONIC ? 1 : 0] += e;
        }
        for (BattleStack shooter : shooters.values()) {
            double[] byType = emissions.get(shooter.getId());
            BattleSide listener = st.enemyOf(shooter.getSide());
            IntelFormulas.IntelTarget heard = pulseTarget(st, stats, observers(st, listener), shooter, byType[0],
                    byType[1]);
            if (heard.signal() > 0) {
                links.visibility(listener, shooter).setFireSignal(heard.signal());   // solo informa: señal oída
            }
            if (heard.target() <= 0) {
                continue;
            }
            BattleVisibility row = links.visibility(listener, shooter);
            double before = row.getIntel();
            row.setIntel(IntelFormulas.pulsed(before, heard.target()));
            if (row.getIntel() > before) {
                row.setDetectedBy(IntelChannel.FIRE);
            }
        }
    }

    /** Lo que oyen unos observadores de las emisiones de un disparo (térmica y electrónica), juntando los dos canales. */
    static IntelFormulas.IntelTarget pulseTarget(CombatState st, StatResolver stats, List<BattleStack> observers,
                                                 BattleStack shooter, double thermal, double electronic) {
        int position = st.positionOf(shooter);
        List<IntelFormulas.Observation> heardThermal = new ArrayList<>();
        List<IntelFormulas.Observation> heardElectronic = new ArrayList<>();
        for (BattleStack o : observers) {
            SensorProfile sensor = SensorProfile.of(o.getShipClass());
            int distance = Math.abs(st.positionOf(o) - position);
            double range = stats.apply(ModifierStat.SENSOR_RANGE, o, 1.0);
            heardThermal.add(sensor.hearThermal(distance, range, thermal, o.getShipCount(), 0));
            heardElectronic.add(sensor.hearElectronic(distance, range, electronic, o.getShipCount(), 0));
        }
        return IntelFormulas.combine(List.of(IntelFormulas.target(heardThermal), IntelFormulas.target(heardElectronic)));
    }

    /** El arma puede disparar este tick: cargada y lista (ni recargando ni esperando su cadencia). */
    private static boolean weaponReady(CombatState st, BattleStack shooter, ShipClassWeapon slot) {
        int readyAt = shooter.readyAt(slot.getSlot());
        return readyAt <= st.turn() && Ammo.loaded(shooter, slot.getSlot()) && !slot.getWeapon().isPassive();
    }

    /**
     * Orden de disparo: primero los misiles (los antiaéreos que los interceptan ya no disparan con esas armas), luego
     * las armas que más daño esperan hacer a su mejor blanco; en empate, por grupo y ranura.
     */
    private static Comparator<FireTask> fireOrder() {
        return Comparator.comparing((FireTask task) -> !task.slot().getWeapon().isInterceptable())
                .thenComparing(Comparator.comparingDouble(FireTask::expectedDamage).reversed())
                .thenComparing(task -> task.shooter().getId())
                .thenComparingInt(task -> task.slot().getSlot());
    }

    /**
     * Blanco de un disparo, entre los que el arma puede atacar (canAttack):
     *  1. la pista principal del grupo, salvo que otro blanco espere TrackingFormulas.FIRE_SWITCH_MARGIN veces más
     *     daño;
     *  2. el de más daño esperado (empate: el más cercano).
     */
    private BattleStack pickTarget(CombatState st, CombatCatalog cat, StatResolver stats, Links links,
                                   BattleStack shooter, ShipClassWeapon slot) {
        List<BattleStack> options = new ArrayList<>();
        for (BattleStack t : st.stacksOf(st.enemyOf(shooter.getSide()))) {
            if (canAttack(st, cat, stats, links, shooter, slot, t)) {
                options.add(t);
            }
        }
        if (options.isEmpty()) {
            return null;
        }
        BattleStack objective = strikeObjective(shooter, options);
        if (objective != null) {
            return objective;   // el bombardeo que ataca dispara a su objetivo si puede (Bombing)
        }
        BattleStack best = mostDamage(st, cat, stats, links, shooter, slot, options);
        BattleStack principal = principalTarget(links, shooter);
        if (principal != null && principal != best && options.contains(principal)
                && !TrackingFormulas.worthSwitching(expectedDamage(st, cat, stats, links, shooter, slot, principal),
                        expectedDamage(st, cat, stats, links, shooter, slot, best),
                        TrackingFormulas.FIRE_SWITCH_MARGIN)) {
            return principal;
        }
        return best;
    }

    /**
     * Objetivo de la misión de un bombardeo que ataca (Bombing.striking), si el arma puede dispararle (está entre sus
     * opciones: pista lista y a su alcance); si no, null y elige como siempre.
     */
    private static BattleStack strikeObjective(BattleStack shooter, List<BattleStack> options) {
        if (!Bombing.striking(shooter) || shooter.getMissionTargetId() == null) {
            return null;
        }
        return options.stream().filter(t -> t.getId().equals(shooter.getMissionTargetId())).findFirst().orElse(null);
    }

    /** El de más daño esperado del arma (empate: el más cercano, luego el de menor id); null si no hay ninguno. */
    private BattleStack mostDamage(CombatState st, CombatCatalog cat, StatResolver stats, Links links,
                                   BattleStack shooter, ShipClassWeapon slot, List<BattleStack> options) {
        BattleStack best = null;
        double bestScore = -1;
        int bestDistance = Integer.MAX_VALUE;
        for (BattleStack t : options) {
            double score = expectedDamage(st, cat, stats, links, shooter, slot, t);
            int d = distance(st, cat, shooter, t);
            if (score > bestScore + 1e-12 || (Math.abs(score - bestScore) <= 1e-12 && d < bestDistance)) {
                best = t;
                bestScore = score;
                bestDistance = d;
            }
        }
        return best;
    }

    /** Blanco de la pista principal de la computadora de tiro del grupo, o null. */
    private static BattleStack principalTarget(Links links, BattleStack shooter) {
        return links.rowsOf(shooter, BattleAcquisition.POOL_SLOT).stream()
                .filter(a -> a.getChannel() == TrackingChannel.PRINCIPAL)
                .map(BattleAcquisition::getTargetStack).findFirst().orElse(null);
    }

    /** Distancia sin límite para REACH: multiplicada por 0 deja las armas solo para su propia zona. */
    private static final double NO_REACH_LIMIT = 99;

    /** El arma puede atacar al grupo: un canal de su computadora lo sigue con la barra en su umbral y le alcanza. */
    private static boolean canAttack(CombatState st, CombatCatalog cat, StatResolver stats, Links links,
                                     BattleStack shooter, ShipClassWeapon slot, BattleStack t) {
        Weapon w = slot.getWeapon();
        if (!trackable(st, cat, stats, links, shooter, w, t)) {
            return false;
        }
        if (!trackReady(st, cat, stats, links, shooter, w, t)) {
            return false;
        }
        if (!TrackingFormulas.needsWeaponLock(w.getLockTicks())) {
            return true;
        }
        BattleAcquisition lock = links.acquisitionOrNull(shooter, slot.getSlot(), t);
        return lock != null && TrackingFormulas.ready(lock.getProgress(), 1.0);
    }

    /** Tras disparar, el misil o torpedo gasta su fijación: tiene que volver a fijar. */
    private static void spendWeaponLock(Links links, BattleStack shooter, ShipClassWeapon slot, BattleStack target) {
        if (!TrackingFormulas.needsWeaponLock(slot.getWeapon().getLockTicks())) {
            return;
        }
        BattleAcquisition lock = links.acquisitionOrNull(shooter, slot.getSlot(), target);
        if (lock != null) {
            lock.setProgress(0);
        }
    }

    private static double hitChance(CombatCatalog cat, StatResolver stats, Links links, BattleStack shooter, Weapon w,
                                    BattleStack target, int distance) {
        // Un misil que no han detenido el antiaéreo ni la defensa propia del blanco impacta (casi) seguro.
        if (w.isInterceptable()) {
            return CombatFormulas.MISSILE_HIT_CHANCE;
        }
        return CombatFormulas.hitChance(
                CombatFormulas.sizeFactor(target.getShipClass().getSignature(), w.getResolution()),
                CombatFormulas.signatureBonus(impactSignature(stats, target), w.getMinSignature()),
                CombatFormulas.intelAccuracyFactor(links.intel(shooter.getSide(), target)),
                CombatFormulas.dodgeFactor(evasion(stats, target), CombatFormulas.distanceSteps(distance),
                        w.getProjectileSpeed(), stats.apply(ModifierStat.TRACKING, shooter, w.getTrackingSpeed())),
                stats.apply(ModifierStat.ACCURACY, shooter, 1.0));
    }

    /** Daño por impacto antes de la variación: daño del arma (con modificadores) x eficacia de clase contra clase. */
    private static double baseDamage(CombatCatalog cat, StatResolver stats, BattleStack shooter, Weapon w,
                                     BattleStack target) {
        return stats.apply(ModifierStat.DAMAGE, shooter, w.getDamage());
    }

    /**
     * Daño efectivo de un impacto del arma sobre la nave media del blanco tal como la computadora la estima
     * (TargetEstimate: escudo, dureza y blindaje), con el paso al casco: lo que quita entre escudo y casco
     * (CombatFormulas.impact).
     */
    private static double impactValue(StatResolver stats, BattleStack shooter, Weapon w, BattleStack target,
                                      TargetEstimate e) {
        double pen = stats.apply(ModifierStat.PENETRATION, shooter, w.getPenetration());
        return CombatFormulas.impact(stats.apply(ModifierStat.DAMAGE, shooter, w.getDamage()), pen, e.hardness(),
                e.shieldPerShip(), e.maxShield(), CombatFormulas.armorFactor(pen, e.armor()), Double.MAX_VALUE).total();
    }

    private static double armorFactor(StatResolver stats, BattleStack shooter, Weapon w, BattleStack target) {
        return CombatFormulas.armorFactor(stats.apply(ModifierStat.PENETRATION, shooter, w.getPenetration()),
                target.getShipClass().getArmor());
    }

    /**
     * Grupos que defienden al blanco de un misil: los propios con antiaéreo cuyo alcance llega hasta el blanco
     * (distancia entre posiciones), del más avanzado hacia el enemigo al más retrasado.
     */
    static List<BattleStack> escortsOf(CombatState st, CombatCatalog cat, BattleStack target) {
        SideRole role = target.getSide().getSideRole();
        int targetPosition = st.positionOf(target);
        List<BattleStack> escorts = new ArrayList<>();
        for (BattleStack x : st.stacksOf(target.getSide())) {
            ShipClassWeapon aa = interceptSlot(cat, x);
            if (aa != null && x.getShipCount() > 0
                    && Math.abs(st.positionOf(x) - targetPosition) <= aa.getWeapon().getRangeUnits()) {
                escorts.add(x);
            }
        }
        // hacia el enemigo: el atacante avanza subiendo la posición y el defensor bajándola
        int toward = role == SideRole.ATTACKER ? -1 : 1;
        escorts.sort(Comparator.comparingInt((BattleStack x) -> toward * st.positionOf(x))
                .thenComparing(BattleStack::getId));
        return escorts;
    }

    /** Ranura del antiaéreo del grupo (la primera que intercepta: Weapon.interceptCapacity > 0), o null. */
    private static ShipClassWeapon interceptSlot(CombatCatalog cat, BattleStack x) {
        for (ShipClassWeapon slot : cat.loadout(x.getShipClass().getId())) {
            if (slot.getWeapon().getInterceptCapacity() > 0) {
                return slot;
            }
        }
        return null;
    }

    /**
     * Misiles por tick que puede atender un grupo con sus antiaéreos: los disparos por tick de su cadencia × monturas ×
     * naves. El antiaéreo de cadencia 0,5 atiende 2 misiles por montura.
     */
    private static double baseInterceptCapacity(CombatCatalog cat, BattleStack x) {
        double total = 0;
        for (ShipClassWeapon slot : cat.loadout(x.getShipClass().getId())) {
            if (slot.getWeapon().getInterceptCapacity() > 0) {
                int perTick = Ammo.shotsPerTurn(slot.getWeapon().getCadence());
                total += perTick * (double) slot.getMounts() * x.getShipCount();
            }
        }
        return total;
    }

    /**
     * Un misil cae antes de llegar: cada grupo de escolta con capacidad libre lo atiende (gasta 1 de su capacidad y 1
     * munición de una montura, que ya no dispara ese tick) y le hace un intento por tick de su vuelo simulado
     * (CombatFormulas.interceptAttempts), cada uno con INTERCEPT_ATTEMPT_CHANCE; si pasa, el blanco aún
     * puede desviarlo con sus bengalas. Devuelve qué lo paró (para el informe).
     */
    private MissileStop missileStopped(CombatState st, CombatCatalog cat, StatResolver stats, List<BattleStack> escorts,
                                   Map<Long, Double> interceptLeft, Map<Long, Long> interceptsMade,
                                   int shooterPosition, double missileSpeed, BattleStack target,
                                   ShipClassWeapon flares, double selfDefense, RandomGenerator rng) {
        for (BattleStack escort : escorts) {
            ShipClassWeapon aa = interceptSlot(cat, escort);
            if (aa == null || !Ammo.loaded(escort, aa.getSlot())) {
                continue;   // su antiaéreo no tiene munición en el cargador
            }
            double left = interceptLeft.computeIfAbsent(escort.getId(),
                    k -> baseInterceptCapacity(cat, escort));
            if (left < 1 - 1e-9) {
                continue;
            }
            interceptLeft.put(escort.getId(), left - 1);
            interceptsMade.merge(escort.getId(), 1L, Long::sum);
            ActiveCombat.mark(escort, st.turn());   // el antiaéreo "dispara" al misil
            // Atender un misil es el disparo de una montura: 1 munición, haga los intentos que haga (todas las monturas
            // de todas las naves gastan 1 por nave, como una andanada).
            Ammo.consume(escort, aa.getSlot(), 1.0 / Math.max(1, (double) escort.getShipCount() * aa.getMounts()));
            double chance = CombatFormulas.antiAirStopChance(CombatFormulas.INTERCEPT_ATTEMPT_CHANCE,
                    Math.abs(shooterPosition - st.positionOf(escort)), missileSpeed);
            if (rng.nextDouble() < chance) {
                return MissileStop.ANTI_AIR;
            }
        }
        return flared(st, target, flares, selfDefense, rng) ? MissileStop.FLARES : MissileStop.NONE;
    }

    /**
     * Bengalas del blanco: si le quedan, cada misil lanzado contra él gasta 1 bengala de una nave y se desvía con su
     * probabilidad (ya con la distancia y la velocidad del misil). Sin bengalas, nada lo para.
     */
    private static boolean flared(CombatState st, BattleStack target, ShipClassWeapon flares, double chance,
                                  RandomGenerator rng) {
        if (flares == null || chance <= 0 || !Ammo.loaded(target, flares.getSlot())) {
            return false;
        }
        Ammo.consume(target, flares.getSlot(), 1.0 / Math.max(1, target.getShipCount()));
        ActiveCombat.mark(target, st.turn());
        return rng.nextDouble() < chance;
    }

    // ---------- 4. Daño y bajas ----------

    /**
     * Daño con naves virtuales. Al recibir su primer impacto del turno, el grupo se convierte (solo en memoria) en N
     * naves iguales con la vida de la nave media: escudo total / N y casco total / N. Así el estado del grupo se
     * refleja en sus naves (si el grupo está al 70 % de casco, cada nave también).
     *  - Fuego focalizado: el paquete de cada nave (sus impactos x daño) cae sobre la nave en el punto de mira hasta
     *    destruirla; lo que sobra del paquete que la destruye se pierde (overkill) y el siguiente va a otra nave.
     *  - Fuego disperso: cada impacto va a una nave viva al azar. Una nave cae en cuanto su casco llega a 0.
     * Escudo y penetración se aplican por impacto con el escudo que le queda a esa nave (un escudo desgastado deja
     * pasar más); lo que llega al casco se reduce con el blindaje.
     * Al terminar, las naves vivas vuelven a ser el grupo: se cuentan y se suman su casco y su escudo.
     */
    private List<TurnReport.StackLoss> applyDamage(CombatState st, List<Volley> volleys, RandomGenerator rng,
                                                   List<double[]> dealt) {
        Map<Long, VirtualGroup> groups = new LinkedHashMap<>();
        for (Volley v : volleys) {
            BattleStack t = v.target();
            VirtualGroup g = groups.computeIfAbsent(t.getId(), k -> new VirtualGroup(t));
            double[] d = new double[4];
            dealt.add(d);
            for (int h : v.focusHits()) {
                if (h > 0 && g.aliveCount() > 0) {
                    g.hit(g.focused(), h * v.damagePerHit(), v.penetration(), v.armorFactor(), d);
                }
            }
            for (int i = 0; i < v.spreadHits() && g.aliveCount() > 0; i++) {
                g.hit(g.randomAlive(rng), v.damagePerHit(), v.penetration(), v.armorFactor(), d);
            }
        }

        List<TurnReport.StackLoss> losses = new ArrayList<>();
        for (BattleStack t : st.allStacks()) {
            VirtualGroup g = groups.get(t.getId());
            if (g == null) {
                continue;
            }
            int before = t.getShipCount();
            double hullBefore = t.getHullPool();
            double shieldBefore = t.getShieldPool();
            g.collapse();
            if (t.getShipCount() == 0) {
                st.destroy(t);
            }
            losses.add(new TurnReport.StackLoss(t.getId(), before - t.getShipCount(),
                    hullBefore - t.getHullPool(), shieldBefore - t.getShieldPool()));
        }
        return losses;
    }

    /** Naves de un grupo durante la fase de daño (solo en memoria; no se guardan). */
    private static final class VirtualGroup {
        private final BattleStack stack;
        private final double[] shield;
        private final double[] hull;
        private final int[] alive;     // índices de las naves vivas (se quitan intercambiando con la última)
        private int aliveCount;
        private int focused = -1;      // nave en el punto de mira del fuego focalizado
        private final double hardness;  // dureza del escudo de la clase
        private final double maxShield; // escudo máximo por nave: el escudo desgastado es menos duro

        VirtualGroup(BattleStack stack) {
            this.stack = stack;
            this.hardness = stack.getShipClass().getShieldHardness();
            this.maxShield = stack.getShipClass().getShield();
            int n = stack.getShipCount();
            shield = new double[n];
            hull = new double[n];
            alive = new int[n];
            double avgShield = n > 0 ? stack.getShieldPool() / n : 0;
            double avgHull = n > 0 ? stack.getHullPool() / n : 0;
            for (int i = 0; i < n; i++) {
                shield[i] = avgShield;
                hull[i] = avgHull;
                alive[i] = i;
            }
            aliveCount = n;
        }

        int aliveCount() {
            return aliveCount;
        }

        /** La nave en el punto de mira; si no hay (o cayó), la siguiente viva. */
        int focused() {
            if (focused < 0 || hull[focused] <= 1e-9) {
                focused = alive[0];
            }
            return focused;
        }

        int randomAlive(RandomGenerator rng) {
            int pick = Math.min(aliveCount - 1, (int) (rng.nextDouble() * aliveCount));
            return alive[pick];
        }

        /**
         * Aplica un impacto (o un paquete) a una nave; si su casco llega a 0, cae y el daño sobrante se pierde.
         * Suma en dealt lo causado: [0] escudo, [1] casco, [2] la parte del casco que pasó a través del escudo
         * (penetración, con la nave aún con escudo) y [3] lo que paró el blindaje.
         */
        void hit(int ship, double damage, double penetration, double armorFactor, double[] dealt) {
            if (hull[ship] <= 1e-9) {
                return;
            }
            CombatFormulas.Impact r = CombatFormulas.impact(damage, penetration, hardness, shield[ship], maxShield,
                    armorFactor, hull[ship]);
            shield[ship] -= r.shield();
            hull[ship] -= r.hull();
            dealt[0] += r.shield();
            dealt[1] += r.hull();
            dealt[2] += r.penetrated();
            dealt[3] += r.armor();
            if (hull[ship] <= 1e-9) {
                hull[ship] = 0;
                shield[ship] = 0;
                for (int i = 0; i < aliveCount; i++) {
                    if (alive[i] == ship) {
                        alive[i] = alive[aliveCount - 1];
                        aliveCount--;
                        break;
                    }
                }
            }
        }

        /** Las naves vivas vuelven a ser el grupo: número de naves, casco total y escudo total. */
        void collapse() {
            double h = 0;
            double s = 0;
            for (int i = 0; i < aliveCount; i++) {
                h += hull[alive[i]];
                s += shield[alive[i]];
            }
            stack.setShipCount(aliveCount);
            stack.setHullPool(aliveCount == 0 ? 0 : h);
            stack.setShieldPool(aliveCount == 0 ? 0 : s);
        }
    }

    // ---------- 5. Recursos y regeneración (tras el cálculo de batalla) ----------

    /** Regeneración del escudo tras el combate, hasta su máximo; no regenera mientras está en combate activo. */
    static void regenerateShield(StatResolver stats, BattleStack s, int turn) {
        ShipClass c = s.getShipClass();
        if (c.getShield() <= 0 || c.getShieldRegen() <= 0 || ActiveCombat.inCombat(s, turn)) {
            return;
        }
        double regen = stats.apply(ModifierStat.SHIELD_REGEN, s, c.getShieldRegen()) * s.getShipCount();
        s.setShieldPool(Math.min((double) s.getShipCount() * c.getShield(), s.getShieldPool() + Math.max(0, regen)));
    }

    private void postTurn(CombatState st, StatResolver stats) {
        for (BattleSide side : st.sides()) {
            for (BattleStack s : st.stacksOf(side)) {
                regenerateShield(stats, s, st.turn());
            }

            if (st.turn() > 0 && st.strategyEveryTurns() > 0 && st.turn() % st.strategyEveryTurns() == 0) {
                side.setCommandPoints(side.getCommandPoints() + CombatFormulas.COMMAND_POINTS_PER_ROUND);
            }
        }
    }

    // ---------- 5. Servicio: reparación y reabastecimiento (bahías) ----------

    /** Código de la misión con la que un grupo pide munición: las bahías lo atienden primero. */
    public static final String RESUPPLY_ORDER_CODE = "RESUPPLY";

    /**
     * Tras el combate, cada grupo con bahías de servicio (no de viaje) atiende a los grupos propios a su alcance (el de
     * la bahía, en unidades) que no estén en combate activo (ActiveCombat): en cada tick repara o reabastece, no las
     * dos cosas. Su táctica decide qué intenta primero (ServicePriority; por defecto, reparar); si no hay nada que
     * hacer, pasa a lo otro. A los que atiende les recarga además el combustible (Fuel) con el presupuesto que sobre; si
     * no tiene nada que reparar ni reabastecer, reposta a los grupos a su alcance a los que les falte. Cada vez que
     * trabaja, cada bahía espera su cadencia; no gasta munición.
     */
    private List<TurnReport.RepairReport> service(CombatState st, CombatCatalog cat, StatResolver stats) {
        List<TurnReport.RepairReport> reports = new ArrayList<>();
        for (BattleStack support : st.allStacks()) {
            if (support.getShipCount() <= 0 || isInactive(support)) {
                continue;
            }
            Bays bays = readyBays(st, cat, stats, support);
            if (bays.slots().isEmpty()) {
                continue;
            }
            List<BattleStack> reach = serviceTargets(st, support, bays.range());
            boolean resupplyFirst = servicePriority(support) == ServicePriority.RESUPPLY;
            Map<Long, double[]> given = resupplyFirst ? resupply(st, cat, support, reach, bays.budget())
                    : repairAllies(reach, bays.hull(), bays.shield());
            if (given.isEmpty()) {
                given = resupplyFirst ? repairAllies(reach, bays.hull(), bays.shield())
                        : resupply(st, cat, support, reach, bays.budget());
            }
            refuel(st, support, reach, given, bays.budget());
            given.forEach((id, v) -> reports.add(new TurnReport.RepairReport(support.getId(), id, v[0], v[1], v[2],
                    v[3], v[4])));
            if (!given.isEmpty()) {
                spendBays(st, support, bays);
            }
        }
        return reports;
    }

    /** Lo que da el servicio a cada grupo: { casco, escudo, suministros en munición, % de combustible, suministros en él }. */
    private static final int SERVICE_FIELDS = 5;

    /**
     * Combustible de las bahías: a los grupos que han atendido, con el presupuesto que no gastaron en munición; si no
     * han atendido a nadie, a los de su alcance a los que les falte, primero al que menos tenga. Paga con el
     * presupuesto de las bahías y los suministros del bando (Fuel.refill).
     */
    private static void refuel(CombatState st, BattleStack support, List<BattleStack> reach,
                               Map<Long, double[]> given, double budget) {
        double left = budget - given.values().stream().mapToDouble(v -> v[2]).sum();
        List<BattleStack> targets = given.isEmpty()
                ? reach.stream().filter(a -> Fuel.missing(a) > Fuel.EPS)
                        .sorted(Comparator.comparingDouble(BattleStack::getFuel).thenComparing(BattleStack::getId))
                        .toList()
                : reach.stream().filter(a -> given.containsKey(a.getId())).toList();
        for (BattleStack a : targets) {
            double[] r = Fuel.refill(a, support.getSide(), left);
            if (r[0] <= Fuel.EPS) {
                continue;
            }
            left -= r[1];
            double[] v = given.computeIfAbsent(a.getId(), k -> new double[SERVICE_FIELDS]);
            v[3] += r[0];
            v[4] += r[1];
        }
    }

    /** Bahías listas de un grupo, con su capacidad de este tick y su alcance. */
    private record Bays(List<ShipClassWeapon> slots, double hull, double shield,
                        double budget, int range) {
    }

    private static Bays readyBays(CombatState st, CombatCatalog cat, StatResolver stats, BattleStack support) {
        List<ShipClassWeapon> slots = new ArrayList<>();
        double hull = 0;
        double shield = 0;
        double budget = 0;
        int range = 0;
        for (ShipClassWeapon slot : cat.loadout(support.getShipClass().getId())) {
            Weapon w = slot.getWeapon();
            int readyAt = support.readyAt(slot.getSlot());
            if (!w.isService() || readyAt > st.turn()) {
                continue;   // no es bahía, o esperando su cadencia
            }
            // Con cadencia < 1 trabaja varias veces por tick. No gasta munición.
            int times = Ammo.shotsPerTurn(w.getCadence());
            slots.add(slot);
            double perBay = (double) slot.getMounts() * support.getShipCount() * times;
            hull += w.getRepairHull() * perBay;
            shield += w.getRepairShield() * perBay;
            budget += w.getResupplyBudget() * perBay;
            range = Math.max(range, w.getRangeUnits());
        }
        return new Bays(slots, hull, shield, budget, range);
    }

    /** Grupos propios vivos a su alcance (él incluido) que no están en combate activo. */
    private static List<BattleStack> serviceTargets(CombatState st, BattleStack support, int range) {
        int position = st.positionOf(support);
        List<BattleStack> result = new ArrayList<>();
        for (BattleStack a : st.stacksOf(support.getSide())) {
            if (a.getShipCount() > 0 && Math.abs(st.positionOf(a) - position) <= range
                    && !ActiveCombat.inCombat(a, st.turn())) {
                result.add(a);
            }
        }
        return result;
    }

    /** Lo que hacen primero sus bahías, según su táctica activa (sin táctica que diga otra cosa: reparar). */
    static ServicePriority servicePriority(BattleStack s) {
        Tactic t = s.getActiveTactic();
        return t != null && t.getServicePriority() != null ? t.getServicePriority() : ServicePriority.REPAIR;
    }

    /** Reparte el casco y el escudo: cada uno al de menor porcentaje primero y lo que sobra al siguiente. */
    private static Map<Long, double[]> repairAllies(List<BattleStack> allies, double hull, double shield) {
        Map<Long, double[]> given = new LinkedHashMap<>();
        spreadRepair(allies, hull, true, given);
        spreadRepair(allies, shield, false, given);
        return given;
    }

    /**
     * Reabastece con el presupuesto de las bahías (suministros): primero a los que lo piden con la misión de
     * reabastecimiento, luego al de menor munición en %; a cada uno, primero la munición más cara (los misiles) y con lo
     * que sobra la siguiente arma y el siguiente grupo. Cada munición por nave cuesta Weapon.ammoCost × naves, del
     * presupuesto y de los suministros del bando. Las bahías no llevan munición que reponer.
     */
    private static Map<Long, double[]> resupply(CombatState st, CombatCatalog cat, BattleStack support,
                                                List<BattleStack> allies, double budget) {
        Map<Long, double[]> given = new LinkedHashMap<>();
        BattleSide side = support.getSide();
        List<BattleStack> order = allies.stream()
                .filter(a -> ammoShare(cat, a) < 1 - 1e-9)
                .sorted(Comparator.comparing((BattleStack a) -> !requestsResupply(a))
                        .thenComparingDouble(a -> ammoShare(cat, a))
                        .thenComparing(BattleStack::getId))
                .toList();
        for (BattleStack r : order) {
            List<ShipClassWeapon> slots = cat.loadout(r.getShipClass().getId()).stream()
                    .sorted(Comparator.comparingDouble((ShipClassWeapon x) -> -x.getWeapon().getAmmoCost())
                            .thenComparingInt(ShipClassWeapon::getSlot))
                    .toList();
            double spent = 0;
            for (ShipClassWeapon slot : slots) {
                double available = Math.min(budget, side.getSupplies());
                if (available <= Ammo.EPS) {
                    break;
                }
                Weapon w = slot.getWeapon();
                if (w.isService()) {
                    continue;   // las bahías no gastan munición: no hay nada que reponerles
                }
                int n = slot.getSlot();
                double missing = Ammo.missing(r, n, w);
                double perUnit = Math.max(0, w.getAmmoCost()) * r.getShipCount();
                if (missing <= Ammo.EPS) {
                    continue;
                }
                double add = perUnit > 0 ? Math.min(missing, available / perUnit) : missing;
                double cost = add * perUnit;
                Ammo.refill(r, n, w, add);
                budget -= cost;
                side.setSupplies(Math.max(0, side.getSupplies() - cost));
                spent += cost;
            }
            if (spent > Ammo.EPS) {
                given.computeIfAbsent(r.getId(), k -> new double[SERVICE_FIELDS])[2] += spent;
            }
            if (Math.min(budget, side.getSupplies()) <= Ammo.EPS) {
                break;
            }
        }
        return given;
    }

    /** El grupo pide munición con la misión de reabastecimiento. */
    static boolean requestsResupply(BattleStack s) {
        return s.getMissionOrder() != null && RESUPPLY_ORDER_CODE.equals(s.getMissionOrder().getCode());
    }

    /** Munición que le queda (cargador y reserva de sus armas, sin las bahías) respecto a la que lleva llena, de 0 a 1. */
    static double ammoShare(CombatCatalog cat, BattleStack s) {
        double have = 0;
        double full = 0;
        for (ShipClassWeapon slot : cat.loadout(s.getShipClass().getId())) {
            Weapon w = slot.getWeapon();
            if (w.isService()) {
                continue;   // las bahías no cuentan: no gastan munición
            }
            double magazine = Ammo.magazine(s, slot.getSlot());
            double reserve = Ammo.reserve(s, slot.getSlot());
            double capacity = Math.max(1, w.getMagazineSize()) + Math.max(0, w.getAmmoCapacity());
            have += magazine < 0 || reserve < 0 ? capacity : magazine + reserve;
            full += capacity;
        }
        return full <= 0 ? 1 : have / full;
    }

    /**
     * Las bahías que han trabajado esperan su cadencia. No gastan munición: lo que limita el servicio son los
     * suministros del bando (reabastecer y repostar los pagan) y el presupuesto de cada bahía.
     */
    private static void spendBays(CombatState st, BattleStack support, Bays bays) {
        for (ShipClassWeapon bay : bays.slots()) {
            support.setReadyAt(bay.getSlot(), st.turn() + Ammo.interval(bay.getWeapon()));
        }
    }


    private static void spreadRepair(List<BattleStack> allies, double amount, boolean hull,
                                     Map<Long, double[]> given) {
        List<BattleStack> damaged = allies.stream()
                .filter(a -> repairMax(a, hull) - repairPool(a, hull) >= 1)
                .sorted(Comparator.comparingDouble((BattleStack a) -> repairPool(a, hull) / repairMax(a, hull))
                        .thenComparing(BattleStack::getId))
                .toList();
        for (BattleStack a : damaged) {
            if (amount <= 0) {
                break;
            }
            double add = Math.min(amount, repairMax(a, hull) - repairPool(a, hull));
            if (hull) {
                a.setHullPool(a.getHullPool() + add);
            } else {
                a.setShieldPool(a.getShieldPool() + add);
            }
            amount -= add;
            given.computeIfAbsent(a.getId(), k -> new double[SERVICE_FIELDS])[hull ? 0 : 1] += add;
        }
    }

    private static double repairMax(BattleStack s, boolean hull) {
        return (double) s.getShipCount() * (hull ? s.getShipClass().getHull() : s.getShipClass().getShield());
    }

    private static double repairPool(BattleStack s, boolean hull) {
        return hull ? s.getHullPool() : s.getShieldPool();
    }

    // ---------- 6. Fin de batalla ----------

    private Outcome checkEnd(CombatState st, CombatCatalog cat) {
        BattleEndReason attackerLoss = lossReason(st, cat, st.attacker());
        BattleEndReason defenderLoss = lossReason(st, cat, st.defender());
        if (attackerLoss == null && defenderLoss == null) {
            return st.turn() >= BattleRules.MAX_TICKS ? turnLimitOutcome(st) : new Outcome(null, null);
        }
        if (attackerLoss != null && defenderLoss != null) {
            return new Outcome(attackerLoss, null);                  // empate: los dos caen a la vez
        }
        if (attackerLoss != null) {
            return new Outcome(attackerLoss, SideRole.DEFENDER);
        }
        return new Outcome(defenderLoss, SideRole.ATTACKER);
    }

    /**
     * Límite de turnos: gana el bando que conserve al menos TURN_LIMIT_HULL_RATIO veces el casco total del otro
     * (sumando todas sus naves); si no, empate.
     */
    private static Outcome turnLimitOutcome(CombatState st) {
        double attackerHull = hullOf(st, st.attacker());
        double defenderHull = hullOf(st, st.defender());
        SideRole winner = null;
        if (attackerHull >= BattleRules.TURN_LIMIT_HULL_RATIO * defenderHull) {
            winner = SideRole.ATTACKER;
        } else if (defenderHull >= BattleRules.TURN_LIMIT_HULL_RATIO * attackerHull) {
            winner = SideRole.DEFENDER;
        }
        return new Outcome(BattleEndReason.TURN_LIMIT, winner);
    }

    private static double hullOf(CombatState st, BattleSide side) {
        double hull = 0;
        for (BattleStack s : st.stacksOf(side)) {
            if (s.getShipCount() > 0) {
                hull += s.getHullPool();
            }
        }
        return hull;
    }

    /** Por qué un bando pierde (sin naves o sin moral); null si sigue en pie. */
    private BattleEndReason lossReason(CombatState st, CombatCatalog cat, BattleSide side) {
        if (shipsOf(st, side) == 0) {
            return BattleEndReason.ANNIHILATION;
        }
        if (Morale.broken(side)) {
            return BattleEndReason.MORALE;
        }
        return null;
    }

    // ---------- 6. Munición ----------

    /** Grupos que aún no tienen la munición contada (nuevos): cargador lleno y reserva completa. */
    private static void initAmmo(CombatState st, CombatCatalog cat) {
        for (BattleStack s : st.allStacks()) {
            for (ShipClassWeapon slot : cat.loadout(s.getShipClass().getId())) {
                Ammo.init(s, slot.getSlot(), slot.getWeapon());
            }
        }
    }

    /**
     * Al final del turno, los cargadores vacíos se llenan desde la reserva y el arma recarga (Weapon.cooldownTurns).
     * Devuelve las armas sin munición (ni cargador ni reserva), para avisar al jugador.
     */
    private static List<TurnReport.AmmoWarning> reloadAll(CombatState st, CombatCatalog cat) {
        List<TurnReport.AmmoWarning> dry = new ArrayList<>();
        for (BattleStack s : st.allStacks()) {
            if (s.getShipCount() <= 0) {
                continue;
            }
            for (ShipClassWeapon slot : cat.loadout(s.getShipClass().getId())) {
                int n = slot.getSlot();
                s.setReadyAt(n, Ammo.reload(s, n, slot.getWeapon(), st.turn(), s.readyAt(n)));
                if (Ammo.dry(s, n)) {
                    dry.add(new TurnReport.AmmoWarning(s.getId(), slot.getWeapon().getCode()));
                }
            }
        }
        return dry;
    }

    // ---------- Ayudas ----------

    private static boolean isInactive(BattleStack s) {
        return s.getStatus() == StackStatus.IN_TRANSIT;
    }

    /**
     * Firma física del grupo (su tamaño): la de la nave con sus modificadores y el tránsito, sin marcha, postquemadores
     * ni emisiones.
     */
    static double physicalSignature(StatResolver stats, BattleStack s) {
        return stats.apply(ModifierStat.SIGNATURE, s, s.getShipClass().getSignature()) * transitFactor(s);
    }

    /**
     * Firma con la que se apunta al grupo (bonus de impacto frente a la firma mínima del arma): la física × el factor
     * del número de naves del impacto (CombatFormulas.impactGroupFactor). Un blanco grande se acierta mejor; uno que
     * acelera o emite, no.
     */
    static double impactSignature(StatResolver stats, BattleStack s) {
        return physicalSignature(stats, s) * CombatFormulas.impactGroupFactor(s.getShipClass().getSize(), s.getShipCount());
    }

    /**
     * Evasión del grupo (lo que esquiva): su velocidad actual (marcha o postquemadores, con los modificadores de
     * velocidad) / 100 × maniobrabilidad (con las maniobras de emergencia, EmergencyManeuvers), con el modificador de
     * evasión.
     */
    static double evasion(StatResolver stats, BattleStack s) {
        double speed = stats.apply(ModifierStat.SPEED, s, StackManeuvers.currentSpeed(s));
        return stats.apply(ModifierStat.EVASION, s,
                CombatFormulas.evasion(speed, EmergencyManeuvers.maneuverability(s)));
    }

    private static int shipsOf(CombatState st, BattleSide side) {
        int ships = 0;
        for (BattleStack s : st.stacksOf(side)) {
            ships += s.getShipCount();
        }
        return ships;
    }

    /**
     * Andanada de un arma de un grupo: impactos reales (cada disparo tira su dado), con el daño por impacto ya
     * multiplicado y con su variación. focusHits = impactos de cada nave que hace fuego focalizado (su paquete);
     * spreadHits = impactos del fuego disperso, cada uno contra una nave al azar.
     */
    private record Volley(BattleStack shooter, BattleStack target, Weapon weapon, long shots, long intercepted,
                          long flared, int hits, double damagePerHit, double armorFactor, double penetration,
                          int[] focusHits, int spreadHits) {

        double rawDamage() {
            return hits * damagePerHit;
        }
    }

    /** Qué paró un misil antes de llegar: nada, los antiaéreos de la escolta o las bengalas del blanco. */
    private enum MissileStop { NONE, ANTI_AIR, FLARES }

    /** Un arma lista de un grupo y cuántos blancos puede atacar (para el orden de elección). */
    private record FireTask(BattleStack shooter, ShipClassWeapon slot, double expectedDamage) {
    }

    private record Outcome(BattleEndReason reason, SideRole winner) {
    }

    /** Búsqueda de filas de visibilidad y adquisición; crea las que faltan y las añade al estado. */
    private static final class Links {
        private final CombatState st;
        private final Map<String, BattleVisibility> visibility = new HashMap<>();
        private final Map<String, BattleAcquisition> acquisition = new HashMap<>();
        private final Map<String, BattleAcquisition> released = new HashMap<>();   // soltadas este turno

        Links(CombatState st) {
            this.st = st;
            for (BattleVisibility v : st.visibilities()) {
                visibility.put(key(v.getObserverSide().getId(), v.getTargetStack().getId()), v);
            }
            for (BattleAcquisition a : st.acquisitions()) {
                acquisition.put(lockKey(a.getAttackerStack().getId(), a.getSlot(), a.getTargetStack().getId()), a);
            }
        }

        private static String key(Long a, Long b) {
            return a + ":" + b;
        }

        BattleVisibility visibility(BattleSide observer, BattleStack target) {
            return visibility.computeIfAbsent(key(observer.getId(), target.getId()), k -> {
                BattleVisibility v = new BattleVisibility();
                v.setObserverSide(observer);
                v.setTargetStack(target);
                st.visibilities().add(v);
                return v;
            });
        }

        double intel(BattleSide observer, BattleStack target) {
            BattleVisibility v = visibility.get(key(observer.getId(), target.getId()));
            return v == null ? 0 : v.getIntel();
        }

        private static String lockKey(Long shooter, int slot, Long target) {
            return shooter + ":" + slot + ":" + target;
        }

        BattleAcquisition acquisitionOrNull(BattleStack shooter, int slot, BattleStack target) {
            return acquisition.get(lockKey(shooter.getId(), slot, target.getId()));
        }

        /** Blancos que siguen los canales de la computadora del arma (ranura) del grupo. */
        List<BattleAcquisition> rowsOf(BattleStack shooter, int slot) {
            return st.acquisitions().stream()
                    .filter(a -> a.getAttackerStack() == shooter && a.getSlot() == slot).toList();
        }

        /** Suelta el blanco: la fila se borra y su barra se pierde. */
        void drop(BattleAcquisition a) {
            String k = lockKey(a.getAttackerStack().getId(), a.getSlot(), a.getTargetStack().getId());
            acquisition.remove(k);
            released.put(k, a);
            st.acquisitions().remove(a);
            st.droppedAcquisitions().add(a);
        }

        /**
         * Empieza a seguir el blanco con el canal, desde cero. Si esa misma fila se soltó este turno se reutiliza (con
         * la barra a cero), para no borrar e insertar la misma fila.
         */
        BattleAcquisition track(BattleStack shooter, int slot, BattleStack target, TrackingChannel channel) {
            String k = lockKey(shooter.getId(), slot, target.getId());
            BattleAcquisition a = acquisition.get(k);
            if (a == null) {
                a = released.remove(k);
                if (a != null) {
                    st.droppedAcquisitions().remove(a);
                } else {
                    a = new BattleAcquisition();
                    a.setAttackerStack(shooter);
                    a.setSlot(slot);
                    a.setTargetStack(target);
                }
                acquisition.put(k, a);
                st.acquisitions().add(a);
            }
            a.setChannel(channel);
            a.setProgress(0);
            return a;
        }
    }
}
