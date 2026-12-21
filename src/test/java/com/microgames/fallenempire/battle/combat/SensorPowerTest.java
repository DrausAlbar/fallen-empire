package com.microgames.fallenempire.battle.combat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.microgames.fallenempire.battle.entities.SensorMode;
import com.microgames.fallenempire.battle.entities.SensorPower;
import com.microgames.fallenempire.battle.entities.ShipClass;
import com.microgames.fallenempire.battle.mechanics.sensors.SensorPowerFormula;
import com.microgames.fallenempire.battle.mechanics.signature.EmissionFormulas;

/** Potencia de los sensores: cada pieza por separado (IntelFormulas) y cómo la junta el motor (CombatEngine). */
class SensorPowerTest {

    private static ShipClass sensor(double power, double emission) {
        ShipClass c = new ShipClass();
        c.setSensorPower(power);
        c.setSensorEmission(emission);
        c.setSensorFrequency(3);
        return c;
    }

    @Test
    void theEffectivePowerIsTheSensorPowerTimesTheSetting() {
        assertEquals(1.0, IntelFormulas.powerFactor(100, 1.0), 1e-12);
        assertEquals(1.2 * 1.25, IntelFormulas.powerFactor(120, SensorPower.HIGH.factor()), 1e-12);
        assertEquals(0.8 * 0.5, IntelFormulas.powerFactor(80, SensorPower.LOW.factor()), 1e-12);
        assertEquals(1.0, IntelFormulas.powerFactor(0, 1.0), 1e-12);    // sin fijar: la de referencia
        assertEquals(IntelFormulas.POWER_MIN, IntelFormulas.powerFactor(100, 0), 1e-12);
    }

    @Test
    void powerLowersTheRequiredSignatureAndCostsEmission() {
        assertEquals(1000, IntelFormulas.poweredCone(1400, 1.4), 1e-9);
        assertEquals(10 * 1.25, IntelFormulas.poweredEmission(10, 1.25), 1e-9);   // la potencia es el multiplicador
        assertEquals(10 * 0.5, IntelFormulas.poweredEmission(10, 0.5), 1e-9);
    }

    @Test
    void morePowerRaisesTheSignalBySquareRootUntilItsCap() {
        double normal = IntelFormulas.signal(1000, IntelFormulas.poweredCone(1000, 1.0));
        double high = IntelFormulas.signal(1000, IntelFormulas.poweredCone(1000, 1.4));
        assertEquals(Math.sqrt(1.4), high / normal, 1e-9);
        // contra un blanco que ya se ve con el tope, la potencia no añade nada
        assertEquals(IntelFormulas.SIGNAL_MAX, IntelFormulas.signal(4000, IntelFormulas.poweredCone(1000, 1.4)));
    }

    @Test
    void highPowerRaisesTheTargetAndTheScanSpeedOnlyThroughTheSignal() {
        IntelFormulas.Observation normal = IntelFormulas.observe(0, 4800, 1.0, 6, 1.0, 4800, 1, 1, 0, 1.0);
        IntelFormulas.Observation high = IntelFormulas.observe(0, 4800, 1.4, 6, 1.0, 4800, 1, 1, 0, 1.0);
        IntelFormulas.IntelTarget n = IntelFormulas.target(List.of(normal));
        IntelFormulas.IntelTarget h = IntelFormulas.target(List.of(high));
        assertEquals(60, n.target(), 1e-9);
        assertEquals(70 * Math.sqrt(1.4) - 10, h.target(), 1e-9);   // unos 72,8
        assertEquals(n.scanSpeed() * Math.sqrt(1.4), h.scanSpeed(), 1e-12);   // solo por la señal ×1,18
    }

    @Test
    void theSettingOnlyCountsWithActiveSensors() {
        assertSame(SensorPower.HIGH, SensorPower.effective(SensorMode.ACTIVE, SensorPower.HIGH));
        assertSame(SensorPower.NORMAL, SensorPower.effective(SensorMode.PASSIVE, SensorPower.HIGH));
        assertSame(SensorPower.NORMAL, SensorPower.effective(SensorMode.ACTIVE, null));
    }

    @Test
    void thePassiveModeIgnoresThePower() {
        ShipClass recon = sensor(120, 15);
        var passive = com.microgames.fallenempire.battle.services.GroupPanelBuilder.reading(recon, SensorMode.PASSIVE,
                SensorPower.HIGH, "PASSIVE", "", "", 0, 0);
        var activeNormal = com.microgames.fallenempire.battle.services.GroupPanelBuilder.reading(recon, SensorMode.ACTIVE,
                SensorPower.NORMAL, "ACTIVE", "", "", 0, 18);
        assertEquals(100, passive.power());
        assertEquals(0, passive.emission());
        assertEquals(120, activeNormal.power());
        assertEquals(18, activeNormal.emission());   // la emisión electrónica que se le pasa
    }

    @Test
    void theEngineAppliesTheSensorPowerAndTheSetting() {
        ShipClass recon = sensor(120, 15);
        assertEquals(1.2 * 1.25, SensorPowerFormula.effective(recon, SensorMode.ACTIVE, SensorPower.HIGH), 1e-12);
        assertEquals(1.0, SensorPowerFormula.effective(recon, SensorMode.PASSIVE, SensorPower.HIGH), 1e-12);   // en Pasivo no actúa
        assertEquals(15 * 1.2 * 1.25, EmissionFormulas.groupElectronic(15, SensorMode.ACTIVE.emission(),
                SensorPowerFormula.effective(recon, SensorMode.ACTIVE, SensorPower.HIGH), 1.0, 1), 1e-9);
        assertEquals(0, EmissionFormulas.groupElectronic(15, SensorMode.PASSIVE.emission(),
                SensorPowerFormula.effective(recon, SensorMode.PASSIVE, SensorPower.HIGH), 1.0, 1), 1e-12);   // no emite
    }
}
