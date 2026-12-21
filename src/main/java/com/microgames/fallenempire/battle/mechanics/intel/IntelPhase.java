package com.microgames.fallenempire.battle.mechanics.intel;

import java.util.ArrayList;
import java.util.List;

import com.microgames.fallenempire.battle.combat.CombatContext;
import com.microgames.fallenempire.battle.combat.CombatLinks;
import com.microgames.fallenempire.battle.combat.CombatState;
import com.microgames.fallenempire.battle.combat.IntelFormulas;
import com.microgames.fallenempire.battle.combat.IntelSignals;
import com.microgames.fallenempire.battle.combat.SensorProfile;
import com.microgames.fallenempire.battle.combat.StatResolver;
import com.microgames.fallenempire.battle.entities.BattleSide;
import com.microgames.fallenempire.battle.entities.BattleStack;
import com.microgames.fallenempire.battle.entities.BattleVisibility;
import com.microgames.fallenempire.battle.entities.IntelChannel;
import com.microgames.fallenempire.battle.entities.ModifierStat;
import com.microgames.fallenempire.battle.entities.SensorMode;
import com.microgames.fallenempire.battle.entities.StackStatus;
import com.microgames.fallenempire.battle.missions.common.MissionControls;
import com.microgames.fallenempire.battle.mechanics.sensors.SensorPowerFormula;
import com.microgames.fallenempire.battle.mechanics.signature.Signatures;

/**
 * Fase 1 del combate: la inteligencia de cada bando sobre cada grupo enemigo, por sus tres canales (radar, pasivo
 * electrónico y pasivo térmico) y el bulto de la zona. Lo que delatan los disparos lo aplica FirePulse al final.
 */
public final class IntelPhase {

    private IntelPhase() {
    }

    /**
     * Inteligencia de cada bando sobre cada grupo enemigo (IntelFormulas): con sus observadores activos se calcula el
     * objetivo y la velocidad, y la inteligencia se acerca al objetivo (sube a la velocidad del mejor observador o baja
     * al ritmo de pérdida, por el INFO_LOSS del grupo observado). La zona cuenta con los grupos del bando observado
     * (ZoneMass): bulto y enmascaramiento.
     */
    public static void run(CombatContext ctx) {
        CombatState st = ctx.st();
        StatResolver stats = ctx.stats();
        CombatLinks links = ctx.links();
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
    public static void recordSignals(BattleVisibility row, IntelSignals signals) {
        row.setRadarSignal(signals.radar());
        row.setElectronicSignal(signals.electronic());
        row.setThermalSignal(signals.thermal());
        row.setZoneSignal(signals.zone());
        row.setFireSignal(0);
    }

    /** El grupo que recolecta la inteligencia: el mejor observador, si su objetivo es mayor que 0; si no, null. */
    public static Long gatherer(List<BattleStack> observers, IntelFormulas.IntelTarget goal) {
        if (goal.target() <= 0 || goal.bestIndex() < 0 || goal.bestIndex() >= observers.size()) {
            return null;
        }
        return observers.get(goal.bestIndex()).getId();
    }

    /** Grupos del bando que observan: los activos (no en tránsito). */
    public static List<BattleStack> observers(CombatState st, BattleSide side) {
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
    public static IntelFormulas.IntelTarget intelTarget(CombatState st, StatResolver stats, List<BattleStack> observers,
                                                 BattleStack target, ZoneMass zones) {
        return intelReading(st, stats, observers, target, zones).goal();
    }

    /**
     * El objetivo de un bando sobre un grupo, el canal que lo da (el más alto; ZONE si gana el bulto) y la señal bruta
     * de cada canal (solo informa).
     */
    public record IntelReading(IntelFormulas.IntelTarget goal, IntelChannel channel, IntelSignals signals) {
    }

    public static IntelReading intelReading(CombatState st, StatResolver stats, List<BattleStack> observers,
                                     BattleStack target, ZoneMass zones) {
        double signature = Signatures.radarSignature(stats, target);
        double electronic = Signatures.electronicEmission(stats, target);
        double thermal = Signatures.thermalEmission(stats, target);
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
            double power = SensorPowerFormula.effective(o, mode, MissionControls.sensorPower(o));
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
    public static IntelChannel leadChannel(double radar, double electronic, double thermal) {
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

    /** En tránsito no observa. */
    private static boolean isInactive(BattleStack s) {
        return s.getStatus() == StackStatus.IN_TRANSIT;
    }
}
