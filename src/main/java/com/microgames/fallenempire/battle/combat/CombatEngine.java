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
import com.microgames.fallenempire.battle.entities.MissionPhase;
import com.microgames.fallenempire.battle.entities.ModifierStat;
import com.microgames.fallenempire.battle.entities.OrderType;
import com.microgames.fallenempire.battle.entities.ShipClass;
import com.microgames.fallenempire.battle.entities.SensorType;
import com.microgames.fallenempire.battle.entities.ShipClassWeapon;
import com.microgames.fallenempire.battle.entities.SideRole;
import com.microgames.fallenempire.battle.entities.StackStatus;
import com.microgames.fallenempire.battle.entities.Weapon;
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
 * Qué NO hace todavía: regenerar casco en Retaguardia, bufos de mando de la clase Capital, estrategias,
 * ni retiradas por moral (StackStatus.RETREATING). Los grupos en tránsito o retirándose no disparan ni detectan.
 * Los grupos en misión encubierta (reconocimiento) no inician ataques: si el enemigo les fija la posición devuelven
 * el fuego y el informe los marca como misión fracasada (el servicio los repliega tras el combate).
 */
@Component
public class CombatEngine {

    public TurnReport resolve(CombatState st, CombatCatalog cat, RandomGenerator rng) {
        StatResolver stats = new StatResolver(st.modifiers(), st.turn());
        Links links = new Links(st);

        updateVisibility(st, cat, stats, links);
        Set<Long> compromised = compromisedCovertStacks(st, links);
        updateAcquisition(st, cat, stats, links, compromised);

        Map<Long, Double> hullBefore = hullBySide(st);
        List<Volley> volleys = fire(st, cat, stats, links, compromised, rng);
        List<double[]> dealt = new ArrayList<>();   // por andanada: daño al escudo, al casco y casco a través del escudo
        List<TurnReport.StackLoss> losses = applyDamage(st, volleys, rng, dealt);
        Map<Long, Double> hullAfter = hullBySide(st);

        postTurn(st, cat, stats, hullBefore, hullAfter);
        List<TurnReport.RepairReport> repairs = repair(st, cat);
        Outcome outcome = checkEnd(st, cat);

        List<TurnReport.VolleyReport> volleyReports = new ArrayList<>();
        for (int i = 0; i < volleys.size(); i++) {
            Volley v = volleys.get(i);
            double[] d = dealt.get(i);
            volleyReports.add(new TurnReport.VolleyReport(v.shooter().getId(), v.target().getId(),
                    v.weapon().getCode(), v.shots(), v.intercepted(), v.hits(), v.rawDamage(), d[0], d[1], d[2]));
        }
        List<Long> destroyedIds = new ArrayList<>();
        for (BattleStack d : st.destroyedStacks()) {
            destroyedIds.add(d.getId());
        }
        List<TurnReport.SideStatus> statuses = new ArrayList<>();
        for (BattleSide side : List.of(st.attacker(), st.defender())) {
            statuses.add(new TurnReport.SideStatus(side.getSideRole(), side.getMorale(), side.getSupplies(),
                    side.getCommandPoints(), shipsOf(st, side)));
        }
        // Las misiones encubiertas detectadas fracasan; los grupos destruidos ya no cuentan.
        // Fracasan: el reconocimiento al ser detectado; el bombardeo, al ser atacado (le disparan, no basta con verlo).
        Set<Long> attacked = new HashSet<>();
        for (Volley v : volleys) {
            attacked.add(v.target().getId());
        }
        List<Long> failed = new ArrayList<>();
        for (BattleStack s : st.allStacks()) {
            boolean strike = s.getMissionOrder() != null && s.getMissionOrder().isCovertStrike();
            if (compromised.contains(s.getId()) && (!strike || attacked.contains(s.getId()))) {
                failed.add(s.getId());
            }
        }
        return new TurnReport(st.turn(), volleyReports, losses, destroyedIds, failed, repairs, statuses,
                outcome.reason(), outcome.winner());
    }

    // ---------- Misiones encubiertas ----------

    /**
     * Grupo con una orden encubierta (reconocimiento, bombardeo) en una fase encubierta: la ida, la vuelta y el
     * destino, salvo en las órdenes que atacan en destino (covertStrike).
     */
    static boolean onCovertMission(BattleStack s) {
        OrderType order = s.getMissionOrder();
        if (order == null || !order.isCovert() || s.getMissionPhase() == null) {
            return false;
        }
        return switch (s.getMissionPhase()) {
            case OUTBOUND -> true;
            // El bombardeo, tras atacar, vuelve a la vista: deprisa y en tránsito, pero ya no puede fracasar.
            case RETURNING, ON_STATION -> !order.isCovertStrike();
            default -> false;
        };
    }

    /** Encubiertos a los que el enemigo ya les ha fijado la posición (nivel 1 o más): devuelven el fuego y fracasan. */
    private Set<Long> compromisedCovertStacks(CombatState st, Links links) {
        Set<Long> result = new HashSet<>();
        for (BattleStack s : st.allStacks()) {
            if (onCovertMission(s) && links.level(st.enemyOf(s.getSide()), s) >= 1) {
                result.add(s.getId());
            }
        }
        return result;
    }

    /** Factor de sigilo de la misión en curso: multiplica la información que gana el enemigo sobre el grupo. */
    private static double detectionFactor(BattleStack s) {
        OrderType order = s.getMissionOrder();
        if (order == null) {
            return 1.0;
        }
        double factor = Math.max(0, order.getDetectionFactor());
        // En el reconocimiento, cuantas más naves, más se le ve.
        return isRecon(order) ? factor * InfoFormulas.reconDetectionScale(s.getShipCount()) : factor;
    }

    private static boolean isRecon(OrderType order) {
        return order.getReconZoneInfo() > 0 || order.getReconNextZoneInfo() > 0;
    }

    // ---------- 1. Visibilidad ----------

    /**
     * Información de cada bando sobre cada grupo enemigo (ver InfoFormulas):
     * tope = el que permite el mejor de sus grupos activos (potencia y tipo de sensores, detectabilidad y distancia);
     * reconocimiento = sube el tope a 100 y suma lo de los grupos en destino con esa orden (su zona y la siguiente).
     */
    private void updateVisibility(CombatState st, CombatCatalog cat, StatResolver stats, Links links) {
        for (BattleSide observer : st.sides()) {
            List<BattleStack> observers = new ArrayList<>();
            for (BattleStack s : st.stacksOf(observer)) {
                if (!isInactive(s)) {
                    observers.add(s);
                }
            }
            for (BattleStack target : st.stacksOf(st.enemyOf(observer))) {
                int targetZone = st.zoneOf(target);
                double classSignature = target.getShipClass().getSignature();
                double signatureMultiplier = classSignature > 0 ? effectiveSignature(stats, target) / classSignature : 0;
                double cap = InfoFormulas.INFO_FLOOR;
                double recon = 0;
                boolean scouted = false;
                double reconCap = 0;
                int closest = Integer.MAX_VALUE;
                double closeDetection = 1.0;
                for (BattleStack o : observers) {
                    int distance = Math.abs(st.zoneOf(o) - targetZone);
                    closest = Math.min(closest, distance);
                    if (distance == 0) {
                        closeDetection = Math.max(closeDetection, stats.apply(ModifierStat.CLOSE_DETECTION, o, 1.0));
                    }
                    double sensors = stats.apply(ModifierStat.SENSORS, o, o.getShipClass().getSensors())
                            * scanFactor(stats, o, distance);
                    cap = Math.max(cap, InfoFormulas.passiveCap(sensors, sensorFalloff(o.getShipClass()),
                            classSignature, signatureMultiplier, distance));
                    if (scouts(st, o, targetZone)) {
                        scouted = true;
                        recon += reconGain(st, o, targetZone, classSignature);
                        reconCap = Math.max(reconCap,
                                InfoFormulas.INFO_MAX * InfoFormulas.reconEfficiency(o.getShipCount()));
                    }
                }
                double stealth = detectionFactor(target);
                cap *= cat.detectionModifier(targetZone) * stealth;
                if (scouted) {
                    cap = Math.max(cap, reconCap);   // el reconocimiento sube el tope según cuántos cazas lo hacen
                }
                recon *= stealth;

                // Empieza en el suelo y se acerca poco a poco a su tope; retroceder hace perder según el tamaño.
                BattleVisibility row = links.visibility(observer, target);
                double info = row.getInfo() <= 0 ? InfoFormulas.INFO_FLOOR : row.getInfo();
                if (row.getInfo() > 0 && row.getLastZone() != null) {
                    SideRole role = target.getSide().getSideRole();
                    int retreated = BattleRules.depth(role, row.getLastZone()) - BattleRules.depth(role, targetZone);
                    info = InfoFormulas.afterRetreat(info, target.getShipClass().getSize(), retreated);
                }
                double rate = InfoFormulas.approachRate(closest);
                if (cap < info) {
                    // Bajando: INFO_LOSS del grupo observado (maniobras evasivas) hace que se pierda antes.
                    rate = Math.min(1.0, rate * stats.apply(ModifierStat.INFO_LOSS, target, 1.0));
                } else if (closest == 0) {
                    // Subiendo en la misma zona: CLOSE_DETECTION del observador (superioridad aérea) la gana antes.
                    rate = Math.min(1.0, rate * closeDetection);
                }
                info = InfoFormulas.nextInfo(info, cap, recon, rate);
                row.setInfo(info);
                row.setLastZone(targetZone);
                row.setVisibilityLevel(InfoFormulas.level(info));
            }
        }
    }

    /** Escaneo de alta potencia: la potencia de los sensores según la distancia (su zona, 1 y 2 zonas; más lejos, igual). */
    private static double scanFactor(StatResolver stats, BattleStack observer, int distance) {
        return switch (distance) {
            case 0 -> stats.apply(ModifierStat.SENSORS_SAME_ZONE, observer, 1.0);
            case 1 -> stats.apply(ModifierStat.SENSORS_NEXT_ZONE, observer, 1.0);
            case 2 -> stats.apply(ModifierStat.SENSORS_FAR_ZONE, observer, 1.0);
            default -> 1.0;
        };
    }

    /** Caída por zona de los sensores de la clase; sin tipo asignado, como los de largo alcance. */
    private static double sensorFalloff(ShipClass c) {
        SensorType type = c.getSensorType() != null ? c.getSensorType() : SensorType.LONG_RANGE;
        return type.getFalloff();
    }

    /** El grupo está en destino con una orden que da información y el objetivo está en su zona o en la siguiente. */
    private static boolean scouts(CombatState st, BattleStack observer, int targetZone) {
        OrderType order = observer.getMissionOrder();
        if (observer.getMissionPhase() != MissionPhase.ON_STATION || order == null
                || (order.getReconZoneInfo() <= 0 && order.getReconNextZoneInfo() <= 0)) {
            return false;
        }
        return reconZonesAhead(st, observer, targetZone) >= 0;
    }

    /**
     * Zonas por delante del grupo de reconocimiento a las que llega su barrido: la suya (0), la siguiente (1) y la
     * de después (2); -1 si el objetivo queda fuera.
     */
    private static int reconZonesAhead(CombatState st, BattleStack observer, int targetZone) {
        int zone = st.zoneOf(observer);
        SideRole role = observer.getSide().getSideRole();
        for (int ahead = 0; ahead <= 2; ahead++) {
            if (targetZone == BattleRules.destinationZone(role, zone, ahead)) {
                return ahead;
            }
        }
        return -1;
    }

    /**
     * Reconocimiento: en destino suma cada turno lo de su zona y, según la detectabilidad, lo de la siguiente y la
     * mitad de eso en la de después (RECON_FAR_ZONE_FACTOR).
     */
    private static double reconGain(CombatState st, BattleStack observer, int targetZone, double classSignature) {
        OrderType order = observer.getMissionOrder();
        double efficiency = InfoFormulas.reconEfficiency(observer.getShipCount());
        int ahead = reconZonesAhead(st, observer, targetZone);
        if (ahead == 0) {
            return Math.max(0, order.getReconZoneInfo()) * efficiency;
        }
        double next = InfoFormulas.reconNextZoneGain(order.getReconNextZoneInfo(), classSignature) * efficiency;
        return ahead == 1 ? next : next * InfoFormulas.RECON_FAR_ZONE_FACTOR;
    }

    // ---------- 2. Adquisición de objetivo ----------

    private void updateAcquisition(CombatState st, CombatCatalog cat, StatResolver stats, Links links,
                                   Set<Long> compromised) {
        for (BattleStack shooter : st.allStacks()) {
            // De viaje no se fija blanco, salvo el encubierto detectado, que va a devolver el fuego. En misión encubierta
            // tampoco: no puede atacar, así que no gana fijaciones mientras no lo detecten.
            if ((isInactive(shooter) || onCovertMission(shooter)) && !compromised.contains(shooter.getId())) {
                continue;
            }
            List<ShipClassWeapon> loadout = cat.loadout(shooter.getShipClass().getId());
            for (BattleStack target : st.stacksOf(st.enemyOf(shooter.getSide()))) {
                int level = links.level(shooter.getSide(), target);
                BattleAcquisition row = links.acquisitionOrNull(shooter, target);
                // Solo el contacto, o ningún arma llega: pierde la fijación.
                if (level == 0 || !anyWeaponReaches(st, shooter, target, loadout, cat, level)) {
                    if (row != null) {
                        row.setProgress(0);
                    }
                    continue;
                }
                if (row == null) {
                    row = links.newAcquisition(shooter, target);
                }
                double rate = stats.apply(ModifierStat.ACQUISITION, shooter, shooter.getShipClass().getAcquisition())
                        * stats.apply(ModifierStat.EXPOSURE, target, 1.0)
                        * CombatFormulas.infoFactor(links.info(shooter.getSide(), target));
                if (isStrikeTarget(shooter, target)) {
                    rate *= CombatFormulas.STRIKE_ACQUISITION_MULTIPLIER;
                }
                row.setProgress(Math.min(1.0, row.getProgress() + Math.max(0, rate)));
            }
        }
    }

    /** El grupo está en una incursión y este es su objetivo. */
    private static boolean isStrikeTarget(BattleStack shooter, BattleStack target) {
        return shooter.getMissionTargetId() != null && shooter.getMissionTargetId().equals(target.getId());
    }

    private static int distance(CombatState st, CombatCatalog cat, BattleStack shooter, BattleStack target) {
        int shooterZone = st.zoneOf(shooter);
        int targetZone = st.zoneOf(target);
        return CombatFormulas.effectiveDistance(shooterZone, targetZone, cat.reachPenalty(shooterZone),
                cat.reachPenalty(targetZone));
    }

    private boolean anyWeaponReaches(CombatState st, BattleStack shooter, BattleStack target,
                                     List<ShipClassWeapon> loadout, CombatCatalog cat, int visibilityLevel) {
        int distance = distance(st, cat, shooter, target);
        for (ShipClassWeapon slot : loadout) {
            Weapon w = slot.getWeapon();
            if (w.getMinVisibility() <= visibilityLevel && cat.reaches(w, distance)) {
                return true;
            }
        }
        return false;
    }

    // ---------- 3. Disparo (se calcula todo con el estado de inicio de turno) ----------

    private List<Volley> fire(CombatState st, CombatCatalog cat, StatResolver stats, Links links,
                              Set<Long> compromised, RandomGenerator rng) {
        List<Volley> volleys = new ArrayList<>();
        Map<Long, Double> interceptLeft = new HashMap<>();   // misiles que aún puede atacar cada grupo este turno
        Map<Long, Long> interceptsMade = new HashMap<>();    // intentos de intercepción: cada uno ocupa un arma antiaérea
        Map<Long, Double> assigned = new HashMap<>();   // fracción de la vida de cada blanco ya asignada este turno

        // Las armas listas eligen blanco de una en una: primero las que tienen menos blancos posibles (un autocañón
        // que solo alcanza su zona), luego las más flexibles, que se adaptan a lo que dejan las otras.
        List<FireTask> tasks = new ArrayList<>();
        for (BattleStack shooter : st.allStacks()) {
            // De viaje no se dispara, salvo el encubierto detectado: devuelve el fuego aunque vaya de camino.
            if (isInactive(shooter) && !compromised.contains(shooter.getId())) {
                continue;
            }
            // En misión encubierta no se inicia el ataque: solo devuelve el fuego si ha sido detectado.
            if (onCovertMission(shooter) && !compromised.contains(shooter.getId())) {
                continue;
            }
            // Artillería: no dispara hasta el turno de su andanada (con todas las armas listas).
            if (shooter.getBarrageTurn() != null && shooter.getBarrageTurn() > st.turn()) {
                continue;
            }
            for (ShipClassWeapon slot : cat.loadout(shooter.getShipClass().getId())) {
                int readyAt = slot.getSlot() == 1 ? shooter.getSlot1ReadyAtTurn() : shooter.getSlot2ReadyAtTurn();
                if (readyAt > st.turn()) {
                    continue;
                }
                int options = 0;
                for (BattleStack t : st.stacksOf(st.enemyOf(shooter.getSide()))) {
                    if (canAttack(st, cat, stats, links, shooter, slot.getWeapon(), t)) {
                        options++;
                    }
                }
                if (options > 0) {
                    tasks.add(new FireTask(shooter, slot, options));
                }
            }
        }
        // Los misiles van primero: los antiaéreos que intentan interceptarlos ya no disparan con esas armas.
        tasks.sort(Comparator.comparing((FireTask task) -> !task.slot().getWeapon().isInterceptable())
                .thenComparingInt(FireTask::options)
                .thenComparing(task -> task.shooter().getId())
                .thenComparingInt(task -> task.slot().getSlot()));

        for (FireTask task : tasks) {
            BattleStack shooter = task.shooter();
            ShipClassWeapon slot = task.slot();
            BattleSide side = shooter.getSide();
            int slotNo = slot.getSlot();
            Weapon w = slot.getWeapon();
            BattleStack target = pickTarget(st, cat, stats, links, shooter, slot, assigned);
            if (target == null) {
                continue;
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
                    continue;   // todas sus armas antiaéreas están interceptando
                }
            }
            double supplyCost = w.getSupplyPerShot() * shots;
            if (supplyCost > 0) {
                if (side.getSupplies() < supplyCost) {
                    continue;   // sin suministros para esta andanada
                }
                side.setSupplies(side.getSupplies() - supplyCost);
            }

            // Defensa contra misiles: primero los antiaéreos que cubren al blanco (los más avanzados primero), luego
            // la defensa propia del blanco. Las dos rinden más cuanto más lejos se lanzó el misil.
            List<BattleStack> escorts = w.isInterceptable() ? escortsOf(st, cat, target) : List.of();
            double selfDefense = w.isInterceptable()
                    ? Math.min(1.0, stats.apply(ModifierStat.INTERCEPTION, target,
                            target.getShipClass().getMissileDefense())
                            * CombatFormulas.missileDefenseFactor(distance))
                    : 0;
            int shooterZone = st.zoneOf(shooter);

            double chance = hitChance(cat, stats, links, shooter, w, target, distance);
            double damagePerHit = baseDamage(cat, stats, shooter, w, target)
                    * CombatFormulas.variance(rng.nextDouble());
            double armorFactor = armorFactor(stats, shooter, w, target);
            double penetration = stats.apply(ModifierStat.PENETRATION, shooter, w.getPenetration());

            // Cada disparo tira su dado. Un tercio de las naves hace fuego focalizado (sus impactos forman el
            // paquete de esa nave); el resto, disperso. Un misil puede caer antes ante los antiaéreos o la defensa
            // propia del blanco.
            // Las armas ocupadas interceptando son las últimas (las del fuego disperso).
            int focusShips = CombatFormulas.focusShips(shooter.getShipCount());
            int[] focusHits = new int[focusShips];
            int spreadHits = 0;
            long intercepted = 0;
            long fired = 0;
            for (int ship = 0; ship < shooter.getShipCount(); ship++) {
                for (int m = 0; m < slot.getMounts(); m++) {
                    if (fired++ >= shots) {
                        break;
                    }
                    if (w.isInterceptable() && missileStopped(st, cat, stats, escorts, interceptLeft, interceptsMade,
                            shooterZone, selfDefense, rng)) {
                        intercepted++;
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

            volleys.add(new Volley(shooter, target, w, shots, intercepted, hits, damagePerHit, armorFactor,
                    penetration, focusHits, spreadHits));
            assigned.merge(target.getId(), hits * damagePerHit / rawLife(target, armorFactor), Double::sum);

            if (slotNo == 1) {
                shooter.setSlot1ReadyAtTurn(st.turn() + w.getCooldownTurns() + 1);
                shooter.setSlot1TargetId(target.getId());
                shooter.setSlot1FiredTurn(st.turn());
            } else {
                shooter.setSlot2ReadyAtTurn(st.turn() + w.getCooldownTurns() + 1);
                shooter.setSlot2TargetId(target.getId());
                shooter.setSlot2FiredTurn(st.turn());
            }
        }
        reveal(volleys, links, stats);
        return volleys;
    }

    /**
     * Disparar delata al grupo: cada andanada suma al bando enemigo la delación del arma (revealGain) sin pasar de su
     * tope (revealCap; si ya sabía más, no cambia). Se aplica al terminar todos los disparos, así ambos bandos
     * disparan con lo que sabían al empezar el turno.
     */
    private static void reveal(List<Volley> volleys, Links links, StatResolver stats) {
        for (Volley v : volleys) {
            Weapon w = v.weapon();
            // REVEAL del que dispara (órdenes de artillería y atraer el fuego): multiplica la ganancia y, si es mayor
            // que 1, también el tope, sin pasar de 100.
            double factor = stats.apply(ModifierStat.REVEAL, v.shooter(), 1.0);
            if (!w.isInterceptable()) {
                factor *= stats.apply(ModifierStat.CANNON_REVEAL, v.shooter(), 1.0);   // fuego de apoyo
            }
            double gain = w.getRevealGain() * factor;
            double cap = Math.min(InfoFormulas.INFO_MAX, w.getRevealCap() * Math.max(1.0, factor));
            if (gain <= 0) {
                continue;
            }
            BattleVisibility row = links.visibility(v.target().getSide(), v.shooter());
            double info = row.getInfo() <= 0 ? InfoFormulas.INFO_FLOOR : row.getInfo();
            if (info < cap) {
                info = Math.min(cap, info + gain);
                row.setInfo(info);
                row.setVisibilityLevel(InfoFormulas.level(info));
            }
        }
    }

    /**
     * Blanco del arma entre los que puede atacar (visibilidad mínima, fijación >= su umbral, dentro de alcance):
     * - en una misión con objetivo (incursión), su objetivo si es atacable; si lo ha perdido (destruido, fuera de
     *   alcance o sin fijar), el mejor blanco de la zona objetivo de la misión y, solo si allí no hay ninguno, el
     *   mejor de cualquier zona;
     * - si no, el de mayor daño útil: el daño esperado de la andanada (disparos x impacto x daño), pero sin pasar de
     *   la vida que le queda al blanco por asignar este turno (su vida más OVERKILL_MARGIN, menos lo que ya le han
     *   asignado otras armas del bando), y por el blindaje. Así las armas ligeras eligen blancos pequeños, las pesadas
     *   grandes, y varios grupos no gastan su fuego en el mismo grupo pequeño. Si todos los blancos ya están
     *   cubiertos, el arma dispara igualmente al de más daño esperado. Empate: el más cercano y luego el de menor id.
     */
    private BattleStack pickTarget(CombatState st, CombatCatalog cat, StatResolver stats, Links links,
                                   BattleStack shooter, ShipClassWeapon slot, Map<Long, Double> assigned) {
        Weapon w = slot.getWeapon();
        long shots = (long) slot.getMounts() * shooter.getShipCount();
        BattleStack best = null;
        double bestScore = -1;
        int bestDistance = Integer.MAX_VALUE;
        BattleStack bestInMissionZone = null;
        double bestInMissionZoneScore = -1;
        int bestInMissionZoneDistance = Integer.MAX_VALUE;
        Integer missionZone = shooter.getMissionTargetId() != null ? shooter.getDestinationZone() : null;
        // Defensa rápida: solo entre los blancos más cercanos que puede atacar.
        int nearest = Integer.MAX_VALUE;
        if (stats.apply(ModifierStat.NEAREST_TARGET, shooter, 1.0) > 1.0) {
            for (BattleStack t : st.stacksOf(st.enemyOf(shooter.getSide()))) {
                if (canAttack(st, cat, stats, links, shooter, w, t)) {
                    nearest = Math.min(nearest, distance(st, cat, shooter, t));
                }
            }
        }
        for (BattleStack t : st.stacksOf(st.enemyOf(shooter.getSide()))) {
            if (!canAttack(st, cat, stats, links, shooter, w, t)) {
                continue;
            }
            int distance = distance(st, cat, shooter, t);
            if (distance > nearest) {
                continue;
            }
            if (isStrikeTarget(shooter, t)) {
                return t;
            }
            double armorFactor = armorFactor(stats, shooter, w, t);
            double expected = shots * hitChance(cat, stats, links, shooter, w, t, distance)
                    * baseDamage(cat, stats, shooter, w, t);
            double left = Math.max(0, 1 + CombatFormulas.OVERKILL_MARGIN - assigned.getOrDefault(t.getId(), 0.0));
            double useful = Math.min(expected, left * rawLife(t, armorFactor));
            // la pequeña parte del daño total desempata entre blancos ya cubiertos
            double score = (useful + 1e-6 * expected) * armorFactor;
            if (w.getPreferredSize() != null && w.getPreferredSize() == t.getShipClass().getSize()) {
                score *= CombatFormulas.PREFERRED_TARGET_WEIGHT;   // prioridad de objetivo del arma
            }
            boolean better = score > bestScore + 1e-12
                    || (Math.abs(score - bestScore) <= 1e-12 && distance < bestDistance);
            if (better) {
                best = t;
                bestScore = score;
                bestDistance = distance;
            }
            if (missionZone != null && st.zoneOf(t) == missionZone) {
                boolean betterInZone = score > bestInMissionZoneScore + 1e-12
                        || (Math.abs(score - bestInMissionZoneScore) <= 1e-12 && distance < bestInMissionZoneDistance);
                if (betterInZone) {
                    bestInMissionZone = t;
                    bestInMissionZoneScore = score;
                    bestInMissionZoneDistance = distance;
                }
            }
        }
        return bestInMissionZone != null ? bestInMissionZone : best;
    }

    /** El arma puede atacar al grupo: lo ve lo suficiente, lo tiene fijado por encima de su umbral y llega. */
    /** Distancia sin límite para REACH: multiplicada por 0 deja las armas solo para su propia zona. */
    private static final double NO_REACH_LIMIT = 99;

    private static boolean canAttack(CombatState st, CombatCatalog cat, StatResolver stats, Links links,
                                     BattleStack shooter, Weapon w, BattleStack t) {
        if (links.level(shooter.getSide(), t) < w.getMinVisibility()) {
            return false;
        }
        double lock = Math.max(1e-6, Math.min(1.0, w.getLockThreshold()));
        BattleAcquisition row = links.acquisitionOrNull(shooter, t);
        if (row == null || row.getProgress() < lock - 1e-9) {
            return false;
        }
        int distance = distance(st, cat, shooter, t);
        if (distance > stats.apply(ModifierStat.REACH, shooter, NO_REACH_LIMIT) + 1e-9) {
            return false;   // superioridad aérea: sus armas solo disparan a su propia zona
        }
        return cat.reaches(w, distance);
    }

    /**
     * Vida del grupo en daño bruto de un arma: el escudo lo absorbe tal cual y el casco, tras el blindaje
     * (aproximado: no tiene en cuenta lo que la penetración hace pasar del escudo al casco).
     */
    private static double rawLife(BattleStack t, double armorFactor) {
        return Math.max(1e-6, t.getShieldPool() + t.getHullPool() / Math.max(1e-6, armorFactor));
    }

    private static double hitChance(CombatCatalog cat, StatResolver stats, Links links, BattleStack shooter, Weapon w,
                                    BattleStack target, int distance) {
        // Un misil que no han detenido el antiaéreo ni la defensa propia del blanco impacta (casi) seguro.
        if (w.isInterceptable()) {
            return CombatFormulas.MISSILE_HIT_CHANCE;
        }
        return CombatFormulas.hitChance(
                stats.apply(ModifierStat.ACCURACY, shooter, w.getAccuracy()),
                rangeFactor(cat, stats, shooter, w, distance),
                CombatFormulas.sizeFactor(effectiveSignature(stats, target), w.getResolution()),
                CombatFormulas.trackingFactor(stats.apply(ModifierStat.TRACKING, shooter, w.getTrackingSpeed()),
                        effectiveEvasion(stats, target), distance),
                CombatFormulas.infoFactor(links.info(shooter.getSide(), target)));
    }

    /**
     * Eficacia del arma a esa distancia. NEIGHBOR_RANGE (fuego de apoyo) la multiplica a 1 zona en los cañones, sin
     * pasar de su eficacia en la misma zona: no da alcance a un arma que no llega.
     */
    private static double rangeFactor(CombatCatalog cat, StatResolver stats, BattleStack shooter, Weapon w,
                                      int distance) {
        double base = cat.rangeFactor(w, distance);
        if (distance != 1 || base <= 0 || w.isInterceptable()) {
            return base;
        }
        double boosted = base * stats.apply(ModifierStat.NEIGHBOR_RANGE, shooter, 1.0);
        return Math.min(Math.max(base, cat.rangeFactor(w, 0)), boosted);
    }

    /** Daño por impacto antes de la variación: daño del arma (con modificadores) x eficacia de clase contra clase. */
    private static double baseDamage(CombatCatalog cat, StatResolver stats, BattleStack shooter, Weapon w,
                                     BattleStack target) {
        return stats.apply(ModifierStat.DAMAGE, shooter, w.getDamage())
                * cat.multiplier(shooter.getShipClass().getId(), target.getShipClass().getId());
    }

    private static double armorFactor(StatResolver stats, BattleStack shooter, Weapon w, BattleStack target) {
        return CombatFormulas.armorFactor(stats.apply(ModifierStat.PENETRATION, shooter, w.getPenetration()),
                target.getShipClass().getArmor());
    }

    /** Zonas por delante de la suya (hacia el enemigo) que cubre un antiaéreo, además de la propia. */
    static final int INTERCEPT_ZONES_AHEAD = 1;

    /**
     * Grupos con antiaéreo que cubren al blanco: los de su bando en la zona del blanco o en la anterior (cada antiaéreo
     * cubre su zona y la siguiente hacia el enemigo, no las de atrás), también en tránsito. Ordenados del más avanzado
     * al más retrasado, que es el orden en que atacan al misil.
     */
    static List<BattleStack> escortsOf(CombatState st, CombatCatalog cat, BattleStack target) {
        SideRole role = target.getSide().getSideRole();
        int targetDepth = BattleRules.depth(role, st.zoneOf(target));
        List<BattleStack> escorts = new ArrayList<>();
        for (BattleStack x : st.stacksOf(target.getSide())) {
            int ahead = targetDepth - BattleRules.depth(role, st.zoneOf(x));
            if (ahead >= 0 && ahead <= INTERCEPT_ZONES_AHEAD && baseInterceptCapacity(cat, x) > 0) {
                escorts.add(x);
            }
        }
        escorts.sort(Comparator.comparingInt((BattleStack x) -> -BattleRules.depth(role, st.zoneOf(x)))
                .thenComparing(BattleStack::getId));
        return escorts;
    }

    /** Misiles por turno que puede atacar un grupo con su antiaéreo, sin modificadores. */
    private static double baseInterceptCapacity(CombatCatalog cat, BattleStack x) {
        double total = 0;
        for (ShipClassWeapon slot : cat.loadout(x.getShipClass().getId())) {
            total += slot.getWeapon().getInterceptCapacity() * (double) slot.getMounts() * x.getShipCount();
        }
        return total;
    }

    /**
     * Un misil cae antes de llegar: cada grupo de escolta con capacidad libre lo ataca por turno (gasta 1 de su
     * capacidad, ocupa un arma antiaérea que ya no dispara ese turno y lo derriba con INTERCEPT_MAX_CHANCE según la
     * distancia desde la que se lanzó hasta su zona); si pasa, el blanco aún puede esquivarlo o derribarlo con su
     * defensa propia.
     */
    private boolean missileStopped(CombatState st, CombatCatalog cat, StatResolver stats, List<BattleStack> escorts,
                                   Map<Long, Double> interceptLeft, Map<Long, Long> interceptsMade, int shooterZone,
                                   double selfDefense, RandomGenerator rng) {
        for (BattleStack escort : escorts) {
            double left = interceptLeft.computeIfAbsent(escort.getId(),
                    k -> baseInterceptCapacity(cat, escort) * stats.apply(ModifierStat.INTERCEPTION, escort, 1.0));
            if (left < 1 - 1e-9) {
                continue;
            }
            interceptLeft.put(escort.getId(), left - 1);
            interceptsMade.merge(escort.getId(), 1L, Long::sum);
            double chance = CombatFormulas.INTERCEPT_MAX_CHANCE
                    * CombatFormulas.missileDefenseFactor(Math.abs(shooterZone - st.zoneOf(escort)));
            if (rng.nextDouble() < chance) {
                return true;
            }
        }
        return selfDefense > 0 && rng.nextDouble() < selfDefense;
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
            double[] d = new double[3];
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
         * Suma en dealt lo causado: [0] escudo, [1] casco y [2] la parte del casco que pasó a través del escudo
         * (penetración, con la nave aún con escudo).
         */
        void hit(int ship, double damage, double penetration, double armorFactor, double[] dealt) {
            if (hull[ship] <= 1e-9) {
                return;
            }
            boolean shielded = shield[ship] > 1e-9;
            double bleed = shielded
                    ? CombatFormulas.shieldBleed(penetration, hardness, maxShield > 0 ? shield[ship] / maxShield : 1.0)
                    : 1.0;
            double absorbed = Math.min(shield[ship], damage * (1 - bleed));
            shield[ship] -= absorbed;
            double toHull = Math.min(hull[ship], (damage - absorbed) * armorFactor);
            hull[ship] -= toHull;
            dealt[0] += absorbed;
            dealt[1] += toHull;
            if (shielded) {
                dealt[2] += toHull;
            }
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

    private void postTurn(CombatState st, CombatCatalog cat, StatResolver stats,
                          Map<Long, Double> hullBefore, Map<Long, Double> hullAfter) {
        for (BattleSide side : st.sides()) {
            double suppliesGain = 0;

            for (BattleStack s : st.stacksOf(side)) {
                ShipClass c = s.getShipClass();
                if (c.getShield() > 0 && c.getShieldRegen() > 0) {
                    double regen = stats.apply(ModifierStat.SHIELD_REGEN, s, c.getShieldRegen()) * s.getShipCount();
                    s.setShieldPool(Math.min((double) s.getShipCount() * c.getShield(),
                            s.getShieldPool() + Math.max(0, regen)));
                }
                // Las naves de carga en Reserva aportan suministros.
                if (!isInactive(s) && cat.reachPenalty(s.getZoneIndex()) > 0) {
                    suppliesGain += (double) c.getSupplyPerTurn() * s.getShipCount();
                }
            }

            side.setSupplies(side.getSupplies() + suppliesGain);

            double before = hullBefore.getOrDefault(side.getId(), 0.0);
            double after = hullAfter.getOrDefault(side.getId(), 0.0);
            if (before > 0) {
                double lostFraction = CombatFormulas.clamp((before - after) / before, 0, 1);
                side.setMorale(Math.max(0, side.getMorale() - CombatFormulas.MORALE_LOSS_FACTOR * lostFraction));
            }

            if (st.turn() > 0 && st.strategyEveryTurns() > 0 && st.turn() % st.strategyEveryTurns() == 0) {
                side.setCommandPoints(side.getCommandPoints() + CombatFormulas.COMMAND_POINTS_PER_ROUND);
            }
        }
    }

    // ---------- 5b. Reparaciones de las bahías de servicio (tras la regeneración de escudos) ----------

    /**
     * Cada grupo en posición con bahías de servicio reparte su capacidad (por montura y nave: Weapon.repairHull y
     * repairShield) entre los grupos propios en posición de su zona, él incluido: primero al de menor porcentaje de
     * casco y lo que sobre al siguiente; el escudo igual, por su porcentaje de escudo. No revive naves: el casco
     * llega como mucho al máximo de las naves que quedan.
     */
    private List<TurnReport.RepairReport> repair(CombatState st, CombatCatalog cat) {
        List<TurnReport.RepairReport> reports = new ArrayList<>();
        for (BattleStack support : st.allStacks()) {
            if (support.getStatus() != StackStatus.IN_POSITION || support.getShipCount() <= 0) {
                continue;
            }
            double hull = 0;
            double shield = 0;
            for (ShipClassWeapon slot : cat.loadout(support.getShipClass().getId())) {
                hull += slot.getWeapon().getRepairHull() * slot.getMounts() * support.getShipCount();
                shield += slot.getWeapon().getRepairShield() * slot.getMounts() * support.getShipCount();
            }
            if (hull <= 0 && shield <= 0) {
                continue;
            }
            int zone = st.zoneOf(support);
            List<BattleStack> allies = new ArrayList<>();
            for (BattleStack a : st.stacksOf(support.getSide())) {
                if (a.getStatus() == StackStatus.IN_POSITION && a.getShipCount() > 0 && st.zoneOf(a) == zone) {
                    allies.add(a);
                }
            }
            Map<Long, double[]> given = new LinkedHashMap<>();
            spreadRepair(allies, hull, true, given);
            spreadRepair(allies, shield, false, given);
            given.forEach((id, v) -> reports.add(new TurnReport.RepairReport(support.getId(), id, v[0], v[1])));
        }
        return reports;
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
            given.computeIfAbsent(a.getId(), k -> new double[2])[hull ? 0 : 1] += add;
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
            return st.turn() >= BattleRules.MAX_TURNS ? turnLimitOutcome(st) : new Outcome(null, null);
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

    /** Por qué un bando pierde (prioridad: aniquilación, moral, suministros); null si sigue en pie. */
    private BattleEndReason lossReason(CombatState st, CombatCatalog cat, BattleSide side) {
        List<BattleStack> own = st.stacksOf(side);
        if (shipsOf(st, side) == 0) {
            return BattleEndReason.ANNIHILATION;
        }
        if (side.getMorale() <= 0) {
            return BattleEndReason.MORALE;
        }
        if (side.getSupplies() <= 0 && usesSupplies(own, cat)) {
            return BattleEndReason.SUPPLIES;
        }
        return null;
    }

    /** Solo cuenta como "sin suministros" si el bando tiene armas que los consumen. */
    private boolean usesSupplies(List<BattleStack> own, CombatCatalog cat) {
        for (BattleStack s : own) {
            for (ShipClassWeapon slot : cat.loadout(s.getShipClass().getId())) {
                if (slot.getWeapon().getSupplyPerShot() > 0) {
                    return true;
                }
            }
        }
        return false;
    }

    // ---------- Ayudas ----------

    private static boolean isInactive(BattleStack s) {
        return s.getStatus() == StackStatus.IN_TRANSIT || s.getStatus() == StackStatus.RETREATING;
    }

    private static double effectiveSignature(StatResolver stats, BattleStack s) {
        double value = stats.apply(ModifierStat.SIGNATURE, s, s.getShipClass().getSignature());
        return s.getStatus() == StackStatus.IN_TRANSIT ? value * CombatFormulas.TRANSIT_SIGNATURE_MULTIPLIER : value;
    }

    private static double effectiveEvasion(StatResolver stats, BattleStack s) {
        double value = stats.apply(ModifierStat.EVASION, s, s.getShipClass().getEvasion());
        return s.getStatus() == StackStatus.IN_TRANSIT ? value * CombatFormulas.TRANSIT_EVASION_MULTIPLIER : value;
    }

    private static int shipsOf(CombatState st, BattleSide side) {
        int ships = 0;
        for (BattleStack s : st.stacksOf(side)) {
            ships += s.getShipCount();
        }
        return ships;
    }

    private static Map<Long, Double> hullBySide(CombatState st) {
        Map<Long, Double> result = new HashMap<>();
        for (BattleSide side : st.sides()) {
            double total = 0;
            for (BattleStack s : st.stacksOf(side)) {
                total += s.getHullPool();
            }
            result.put(side.getId(), total);
        }
        return result;
    }

    /**
     * Andanada de un arma de un grupo: impactos reales (cada disparo tira su dado), con el daño por impacto ya
     * multiplicado y con su variación. focusHits = impactos de cada nave que hace fuego focalizado (su paquete);
     * spreadHits = impactos del fuego disperso, cada uno contra una nave al azar.
     */
    private record Volley(BattleStack shooter, BattleStack target, Weapon weapon, long shots, long intercepted,
                          int hits, double damagePerHit, double armorFactor, double penetration,
                          int[] focusHits, int spreadHits) {

        double rawDamage() {
            return hits * damagePerHit;
        }
    }

    /** Un arma lista de un grupo y cuántos blancos puede atacar (para el orden de elección). */
    private record FireTask(BattleStack shooter, ShipClassWeapon slot, int options) {
    }

    private record Outcome(BattleEndReason reason, SideRole winner) {
    }

    /** Búsqueda de filas de visibilidad y adquisición; crea las que faltan y las añade al estado. */
    private static final class Links {
        private final CombatState st;
        private final Map<String, BattleVisibility> visibility = new HashMap<>();
        private final Map<String, BattleAcquisition> acquisition = new HashMap<>();

        Links(CombatState st) {
            this.st = st;
            for (BattleVisibility v : st.visibilities()) {
                visibility.put(key(v.getObserverSide().getId(), v.getTargetStack().getId()), v);
            }
            for (BattleAcquisition a : st.acquisitions()) {
                acquisition.put(key(a.getAttackerStack().getId(), a.getTargetStack().getId()), a);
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
                v.setVisibilityLevel(0);
                st.visibilities().add(v);
                return v;
            });
        }

        int level(BattleSide observer, BattleStack target) {
            BattleVisibility v = visibility.get(key(observer.getId(), target.getId()));
            return v == null ? 0 : v.getVisibilityLevel();
        }

        double info(BattleSide observer, BattleStack target) {
            BattleVisibility v = visibility.get(key(observer.getId(), target.getId()));
            return v == null ? 0 : v.getInfo();
        }

        BattleAcquisition acquisitionOrNull(BattleStack shooter, BattleStack target) {
            return acquisition.get(key(shooter.getId(), target.getId()));
        }

        BattleAcquisition newAcquisition(BattleStack shooter, BattleStack target) {
            BattleAcquisition a = new BattleAcquisition();
            a.setAttackerStack(shooter);
            a.setTargetStack(target);
            a.setProgress(0);
            acquisition.put(key(shooter.getId(), target.getId()), a);
            st.acquisitions().add(a);
            return a;
        }
    }
}
