package com.microgames.fallenempire.battle.combat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;
import com.microgames.fallenempire.battle.mechanics.signature.EmissionFormulas;

/** Emisiones (térmica y electrónica), lo que oye el sensor pasivo y cómo se juntan los canales. */
class PassiveChannelTest {

    @Test
    void moreBasicThrustEmitsMoreThanItsShare() {
        assertEquals(100, EmissionFormulas.thermalFromThrust(300), 1e-9);
        assertEquals(100 * Math.pow(4, 1.5), EmissionFormulas.thermalFromThrust(1200), 1e-9);   // ×4 empuje, ×8 calor
        assertEquals(0, EmissionFormulas.thermalFromThrust(0), 1e-12);
        // 40 naves pequeñas emiten menos que una grande con 40 veces su empuje
        double small = EmissionFormulas.groupThermal(EmissionFormulas.thermalFromThrust(100), 1, 1, 40);
        double big = EmissionFormulas.groupThermal(EmissionFormulas.thermalFromThrust(4000), 1, 1, 1);
        assertTrue(small < big);
    }

    @Test
    void theThrottleScalesTheHeatWithAFloor() {
        assertEquals(1.0, EmissionFormulas.throttleFactor(75, 75), 1e-12);
        assertEquals(100 / 75.0, EmissionFormulas.throttleFactor(100, 75), 1e-12);
        assertEquals(EmissionFormulas.THROTTLE_THERMAL_FLOOR, EmissionFormulas.throttleFactor(1, 75), 1e-12);
    }

    @Test
    void thePassiveModeDoesNotEmitElectronically() {
        assertEquals(0, EmissionFormulas.groupElectronic(100, 0, 1.2, 1, 5), 1e-12);
        assertEquals(100 * 1.2 * IntelFormulas.groupFactor(5), EmissionFormulas.groupElectronic(100, 1, 1.2, 1, 5),
                1e-9);
    }

    @Test
    void theRequiredEmissionDoublesWithTheDistance() {
        assertEquals(100, IntelFormulas.requiredEmission(100, 0, 600, 1), 1e-9);
        assertEquals(200, IntelFormulas.requiredEmission(100, 600, 600, 1), 1e-9);
        assertEquals(0, IntelFormulas.requiredEmission(0, 600, 600, 1), 1e-12);   // sin oído
    }

    @Test
    void eachPassiveChannelHasItsCeilingAndAFixedSpeed() {
        IntelFormulas.Observation loudRadar = IntelFormulas.hearElectronic(0, 10, 1, 10_000, 5, 0);
        IntelFormulas.Observation hotEngines = IntelFormulas.hearThermal(0, 10, 1, 10_000, 5, 0);
        assertEquals(IntelFormulas.PASSIVE_SPEED, loudRadar.speed(), 1e-12);
        assertEquals(IntelFormulas.ELECTRONIC_CEILING, IntelFormulas.target(List.of(loudRadar)).target(), 1e-9);
        assertEquals(IntelFormulas.THERMAL_CEILING, IntelFormulas.target(List.of(hotEngines)).target(), 1e-9);
        // sin sensibilidad no oye nada
        assertEquals(0, IntelFormulas.target(List.of(IntelFormulas.hearThermal(0, 0, 1, 10_000, 5, 0))).target(),
                1e-12);
    }

    @Test
    void theStrongestChannelLeadsAndTheOthersOnlySupportUnderItsCeiling() {
        IntelFormulas.IntelTarget thermal = IntelFormulas.target(List.of(IntelFormulas.hearThermal(0, 100, 1, 150, 5, 0)));
        IntelFormulas.IntelTarget electronic = IntelFormulas.target(
                List.of(IntelFormulas.hearElectronic(0, 100, 1, 150, 5, 0)));
        IntelFormulas.IntelTarget both = IntelFormulas.combine(List.of(IntelFormulas.IntelTarget.NONE, electronic, thermal));
        double lead = Math.max(thermal.target(), electronic.target());
        assertTrue(both.target() >= lead, "el apoyo no resta");
        assertTrue(both.target() <= IntelFormulas.THERMAL_CEILING + 1e-9, "ni pasa el techo del canal que manda");
        assertEquals(IntelFormulas.IntelTarget.NONE, IntelFormulas.combine(List.of(IntelFormulas.IntelTarget.NONE)));
    }
}
