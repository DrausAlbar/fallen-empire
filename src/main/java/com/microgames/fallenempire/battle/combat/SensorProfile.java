package com.microgames.fallenempire.battle.combat;

import java.util.List;

import com.microgames.fallenempire.battle.entities.Equipment;
import com.microgames.fallenempire.battle.entities.SensorPower;
import com.microgames.fallenempire.battle.entities.SensorSweep;
import com.microgames.fallenempire.battle.entities.ShipClass;

/**
 * Valores de serie de un sensor (los de una pieza de equipamiento o los que su clase copia de ella) y el único sitio
 * donde se monta lo que ve de un blanco (IntelFormulas.Observation). Lo usan el motor (IntelPhase.intelTarget), la
 * tarjeta del grupo y la herramienta, para que todos calculen igual: si cambian los valores del sensor o cómo se
 * observa, solo se toca aquí.
 *
 * Radar: cono (firma que necesita a distancia 0), frecuencia (techo de detalle y alcance) y potencia (100 = referencia).
 * Pasivo: sensibilidad electrónica y térmica (emisión mínima que oye a distancia 0).
 */
public record SensorProfile(double cone, double frequency, double power, double electronicSensitivity,
                            double thermalSensitivity) {

    /** El sensor que la clase copia de su equipamiento (ShipComponents.apply). */
    public static SensorProfile of(ShipClass c) {
        return new SensorProfile(c.getSensorAmplitude(), c.getSensorFrequency(), c.getSensorPower(),
                c.getSensorElectronicSensitivity(), c.getSensorThermalSensitivity());
    }

    /** El de una pieza de equipamiento. */
    public static SensorProfile of(Equipment e) {
        return new SensorProfile(e.getSensorAmplitude(), e.getSensorFrequency(), e.getSensorPower(),
                e.getSensorElectronicSensitivity(), e.getSensorThermalSensitivity());
    }

    /** Potencia efectiva de serie (ajuste Media), para las tablas de la tarjeta y la herramienta. */
    public double normalPower() {
        return IntelFormulas.powerFactor(power, SensorPower.NORMAL.factor());
    }

    /** Cono con el barrido (sin la potencia). */
    public double cone(SensorSweep sweep) {
        return cone * SensorSweep.orDefault(sweep).coneFactor();
    }

    /** Techo de detalle de su frecuencia (IntelFormulas.ceiling). */
    public double ceiling() {
        return IntelFormulas.ceiling(frequency);
    }

    /** Velocidad de escaneo con señal 1, con el barrido y un factor de modificadores (IntelFormulas.radarSpeed). */
    public double speed(SensorSweep sweep, double speedFactor) {
        return IntelFormulas.radarSpeed(cone(sweep), SensorSweep.orDefault(sweep).speedFactor() * speedFactor);
    }

    /**
     * Lo que ve de un blanco. powerFactor: potencia efectiva (SensorPowerFormula.effective o normalPower); speedFactor:
     * modificadores de la velocidad de escaneo (SENSORS y por zonas); rangeFactor: SENSOR_RANGE.
     */
    public IntelFormulas.Observation observe(double powerFactor, SensorSweep sweep, double speedFactor,
                                             double distance, double rangeFactor, double targetSignature, int ships,
                                             double missionPoints, double sensorMode) {
        SensorSweep s = SensorSweep.orDefault(sweep);
        return IntelFormulas.observe(distance, cone(s), powerFactor, frequency, rangeFactor, targetSignature,
                s.speedFactor() * speedFactor, ships, missionPoints, sensorMode);
    }

    /** Lo que oye el pasivo de la emisión electrónica del blanco (IntelFormulas.hearElectronic). */
    public IntelFormulas.Observation hearElectronic(double distance, double rangeFactor, double emission, int ships,
                                                    double missionPoints) {
        return IntelFormulas.hearElectronic(distance, electronicSensitivity, rangeFactor, emission, ships, missionPoints);
    }

    /** Lo que oye el pasivo de la emisión térmica del blanco (IntelFormulas.hearThermal). */
    public IntelFormulas.Observation hearThermal(double distance, double rangeFactor, double emission, int ships,
                                                 double missionPoints) {
        return IntelFormulas.hearThermal(distance, thermalSensitivity, rangeFactor, emission, ships, missionPoints);
    }

    /**
     * Objetivo de inteligencia que daría él solo, con su potencia de serie y el barrido dado, sin modificadores,
     * misiones, zona ni modo (las tablas de sensores de la tarjeta y la herramienta).
     */
    public double soloTarget(double distance, double targetSignature, int ships, SensorSweep sweep) {
        IntelFormulas.Observation o = observe(normalPower(), sweep, 1.0, distance, 1.0, targetSignature, ships, 0, 1.0);
        return IntelFormulas.target(List.of(o)).target();
    }

    /** Objetivo que daría su sensor pasivo él solo con una emisión térmica (thermal) o electrónica, sin modificadores. */
    public double soloHeard(double distance, double emission, int ships, boolean thermal) {
        IntelFormulas.Observation o = thermal ? hearThermal(distance, 1.0, emission, ships, 0)
                : hearElectronic(distance, 1.0, emission, ships, 0);
        return IntelFormulas.target(List.of(o)).target();
    }

    /** Lo mismo en barrido Amplio. */
    public double soloTarget(double distance, double targetSignature, int ships) {
        return soloTarget(distance, targetSignature, ships, SensorSweep.WIDE);
    }
}
