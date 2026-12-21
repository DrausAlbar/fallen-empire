package com.microgames.fallenempire.battle.mechanics.signature;

import com.microgames.fallenempire.battle.mechanics.propulsion.Afterburners;
import com.microgames.fallenempire.battle.mechanics.movement.Throttle;
import com.microgames.fallenempire.battle.combat.CombatFormulas;
import com.microgames.fallenempire.battle.combat.EmissionFormulas;
import com.microgames.fallenempire.battle.combat.IntelFormulas;
import com.microgames.fallenempire.battle.combat.StatResolver;
import com.microgames.fallenempire.battle.entities.BattleStack;
import com.microgames.fallenempire.battle.entities.ModifierStat;
import com.microgames.fallenempire.battle.entities.SensorMode;
import com.microgames.fallenempire.battle.entities.SensorPower;
import com.microgames.fallenempire.battle.entities.ShipClass;
import com.microgames.fallenempire.battle.entities.StackStatus;
import com.microgames.fallenempire.battle.missions.common.MissionControls;
import com.microgames.fallenempire.battle.mechanics.sensors.SensorPowerFormula;

/**
 * Firmas y emisiones de un grupo: lo que lo delata ante los sensores (radar: firma; pasivo: emisiones térmica y
 * electrónica), lo que manda en una zona (firma de serie) y la firma con la que se le apunta.
 */
public final class Signatures {

    private Signatures() {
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
        double motion = Afterburners.afterburnersOn(s) ? c.getAfterburnerThermal()
                : EmissionFormulas.throttleFactor(Throttle.throttle(s), Throttle.CRUISE_THROTTLE);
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
                SensorPowerFormula.effective(s, m, power),
                stats.apply(ModifierStat.ELECTRONIC_EMISSION, s, 1.0) * transitFactor(s), s.getShipCount());
    }

    /**
     * Firma física del grupo (su tamaño): la de la nave con sus modificadores y el tránsito, sin marcha, postquemadores
     * ni emisiones.
     */
    public static double physicalSignature(StatResolver stats, BattleStack s) {
        return stats.apply(ModifierStat.SIGNATURE, s, s.getShipClass().getSignature()) * transitFactor(s);
    }

    /**
     * Firma con la que se apunta al grupo (bonus de impacto frente a la firma mínima del arma): la física × el factor
     * del número de naves del impacto (CombatFormulas.impactGroupFactor). Un blanco grande se acierta mejor; uno que
     * acelera o emite, no.
     */
    public static double impactSignature(StatResolver stats, BattleStack s) {
        return physicalSignature(stats, s) * CombatFormulas.impactGroupFactor(s.getShipClass().getSize(), s.getShipCount());
    }

    /** En tránsito se le detecta peor por todos los canales (CombatFormulas.TRANSIT_SIGNATURE_MULTIPLIER). */
    private static double transitFactor(BattleStack s) {
        return s.getStatus() == StackStatus.IN_TRANSIT ? CombatFormulas.TRANSIT_SIGNATURE_MULTIPLIER : 1.0;
    }
}
