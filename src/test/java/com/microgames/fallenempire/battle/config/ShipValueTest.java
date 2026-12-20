package com.microgames.fallenempire.battle.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** Valor de una clase: firma como referencia, corregida por la velocidad y la maniobrabilidad. */
class ShipValueTest {

    @Test
    void theCruiserIsTheReference() {
        assertEquals(1.15 * 4800, ShipValue.value(4800, 55, 1), 0.05);
    }

    @Test
    void speedAndManeuverabilityRaiseTheValue() {
        double base = ShipValue.value(1000, 55, 1);
        assertEquals(base * Math.pow(2, 0.25), ShipValue.value(1000, 110, 1), 0.1);   // el doble de rápida
        assertEquals(base * Math.pow(2, 0.1), ShipValue.value(1000, 55, 2), 0.1);     // el doble de ágil
        assertTrue(ShipValue.value(1000, 30, 0.5) < base);                            // lenta y torpe: menos
        assertTrue(ShipValue.value(1000, 0, 0) > 0);                                   // nunca 0
    }
}
