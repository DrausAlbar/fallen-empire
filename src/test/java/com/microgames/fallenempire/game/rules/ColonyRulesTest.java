package com.microgames.fallenempire.game.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ColonyRulesTest {

    @Test
    void sinPlantillaNoHayMapaNiOpciones() {
        ColonyRules none = ColonyRules.none();
        assertFalse(none.hasMap());
        assertFalse(none.allowsOptions());
        assertTrue(ColonyRules.standard("GAL01").hasMap());
        assertTrue(ColonyRules.standard("GAL01").allowsOptions());
    }

    @Test
    void laCopiaNoCompartePeroCopiaTodo() {
        ColonyRules a = ColonyRules.standard("GAL01");
        a.setDurationCycles(20);
        ColonyRules b = a.copy();
        assertNotSame(a, b);
        assertEquals("GAL01", b.getGalaxyTemplateCode());
        assertEquals(20, b.getDurationCycles());
        assertEquals(ColonyRules.STANDARD_PULSE_SECONDS, b.getPulseSeconds());
        assertEquals(ProtectionMode.IMPERIAL, b.getProtection());
        b.setDurationCycles(5);
        assertEquals(20, a.getDurationCycles());
    }

    @Test
    void duracionDentroDeLosLimites() {
        assertTrue(ColonyRules.validDuration(ColonyRules.MIN_DURATION_CYCLES));
        assertTrue(ColonyRules.validDuration(ColonyRules.MAX_DURATION_CYCLES));
        assertFalse(ColonyRules.validDuration(ColonyRules.MIN_DURATION_CYCLES - 1));
        assertFalse(ColonyRules.validDuration(ColonyRules.MAX_DURATION_CYCLES + 1));
    }

    @Test
    void seDescribeEnUnaFrase() {
        String d = ColonyRules.standard("GAL01").describe("Galaxia pequeña");
        assertTrue(d.contains("Galaxia pequeña") && d.contains("14 ciclos") && d.contains("Protección imperial"), d);
    }
}