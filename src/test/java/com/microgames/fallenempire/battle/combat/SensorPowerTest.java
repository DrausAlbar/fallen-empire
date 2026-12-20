package com.microgames.fallenempire.battle.combat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.microgames.fallenempire.battle.entities.SensorMode;
import com.microgames.fallenempire.battle.entities.SensorPower;
import com.microgames.fallenempire.battle.entities.ShipClass;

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
    void powerRaisesFrequencyLowersTheRequiredSignatureAndCostsEmission() {
        assertEquals(4.2, IntelFormulas.poweredFrequency(3, 1.4), 1e-12);
        assertEquals(1000, IntelFormulas.poweredAmplitude(1400, 1.4), 1e-9);
        assertEquals(10 * 1.25, IntelFormulas.poweredEmission(10, 1.25), 1e-9);   // la potencia es el multiplicador
        assertEquals(10 * 0.5, IntelFormulas.poweredEmission(10, 0.5), 1e-9);
    }

    @Test
    void morePowerRaisesTheSignalBySquareRootUntilItsCap() {
        double normal = IntelFormulas.signal(1000, IntelFormulas.poweredAmplitude(1000, 1.0));
        double high = IntelFormulas.signal(1000, IntelFormulas.poweredAmplitude(1000, 1.4));
        assertEquals(Math.sqrt(1.4), high / normal, 1e-9);
        // contra un blanco que ya se ve con el tope, la potencia no añade nada
        assertEquals(IntelFormulas.SIGNAL_MAX, IntelFormulas.signal(4000, IntelFormulas.poweredAmplitude(1000, 1.4)));
    }

    @Test
    void highPowerRaisesTheTargetAndTheScanSpeed() {
        IntelFormulas.Observation normal = IntelFormulas.observe(900, 900, 4800, 1.0, 4800,
                IntelFormulas.poweredFrequency(3, 1.0), 1, 0, 1.0);
        IntelFormulas.Observation high = IntelFormulas.observe(900, 900, IntelFormulas.poweredAmplitude(4800, 1.4), 1.0,
                4800, IntelFormulas.poweredFrequency(3, 1.4), 1, 0, 1.0);
        IntelFormulas.IntelTarget n = IntelFormulas.target(List.of(normal), 0);
        IntelFormulas.IntelTarget h = IntelFormulas.target(List.of(high), 0);
        assertEquals(60, n.target(), 1e-9);
        assertEquals(70 * Math.sqrt(1.4) - 10, h.target(), 1e-9);   // unos 72,8
        assertTrue(h.scanSpeed() > n.scanSpeed() * 1.4);              // frecuencia ×1,4 y señal ×1,18
    }

    @Test
    void theSettingOnlyCountsWithActiveSensors() {
        assertSame(SensorPower.HIGH, SensorPower.effective(SensorMode.ACTIVE, SensorPower.HIGH));
        assertSame(SensorPower.NORMAL, SensorPower.effective(SensorMode.PASSIVE, SensorPower.HIGH));
        assertSame(SensorPower.NORMAL, SensorPower.effective(SensorMode.ACTIVE, null));
    }

    @Test
    void theModeNoLongerChangesTheFrequencyOnlyThePowerDoes() {
        ShipClass recon = sensor(120, 15);
        var passive = com.microgames.fallenempire.battle.services.GroupPanelBuilder.reading(recon, SensorMode.PASSIVE,
                SensorPower.HIGH, "PASSIVE", "", "", 0);
        var activeNormal = com.microgames.fallenempire.battle.services.GroupPanelBuilder.reading(recon, SensorMode.ACTIVE,
                SensorPower.NORMAL, "ACTIVE", "", "", 0);
        assertEquals("3", passive.frequency());          // frecuencia de serie: ni el modo ni la potencia
        assertEquals(100, passive.power());
        assertEquals("3,6", activeNormal.frequency());   // 3 × 1,2
        assertEquals(120, activeNormal.power());
    }

    @Test
    void theEngineAppliesTheSensorPowerAndTheSetting() {
        ShipClass recon = sensor(120, 15);
        assertEquals(1.2 * 1.25, CombatEngine.sensorPower(recon, SensorMode.ACTIVE, SensorPower.HIGH), 1e-12);
        assertEquals(1.0, CombatEngine.sensorPower(recon, SensorMode.PASSIVE, SensorPower.HIGH), 1e-12);   // en Pasivo no actúa
        assertEquals(15 * 1.2 * 1.25, CombatEngine.emissionPercent(recon, SensorMode.ACTIVE, SensorPower.HIGH),
                1e-9);
        assertEquals(0, CombatEngine.emissionPercent(recon, SensorMode.PASSIVE, SensorPower.HIGH), 1e-12);   // no emite
        assertEquals(10, CombatEngine.emissionPercent(sensor(100, 10), SensorMode.ACTIVE, SensorPower.NORMAL), 1e-12);
    }
}
