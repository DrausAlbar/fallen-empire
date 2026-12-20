package com.microgames.fallenempire.battle.services;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.microgames.fallenempire.battle.dto.BattleView;
import com.microgames.fallenempire.battle.entities.SideRole;
import com.microgames.fallenempire.battle.maneuvers.ZoneGeometry;

/** Regla de distancias del mapa: posiciones desde la reserva propia y distancias entre centros vecinos. */
class ZoneRulersTest {

    /** Anchos asimétricos para que se note el giro del defensor: zonas de 100, 200 y 300. */
    private static final ZoneGeometry GEOMETRY = ZoneGeometry.fromWidths(new int[] { 100, 200, 300 }, 1.0);

    @Test
    void elAtacanteMideDesdeElPrincipioDelEje() {
        BattleView.ZoneRuler r = ZoneRulers.of(GEOMETRY, 1, SideRole.ATTACKER);
        assertEquals(100, r.start());
        assertEquals(200, r.center());
        assertEquals(300, r.end());
        assertEquals(200, r.width());
        assertEquals(150, r.toRear());    // centro 50 → 200
        assertEquals(250, r.toFront());   // centro 200 → 450
        assertFalse(r.last());
    }

    @Test
    void lasPuntasNoTienenVecinaPorUnLado() {
        assertNull(ZoneRulers.of(GEOMETRY, 0, SideRole.ATTACKER).toRear());
        BattleView.ZoneRuler end = ZoneRulers.of(GEOMETRY, 2, SideRole.ATTACKER);
        assertNull(end.toFront());
        assertTrue(end.last());
    }

    @Test
    void elDefensorLoVeDesdeLaOtraPunta() {
        // su reserva es la zona 2 (de 300 a 600 en el eje): para él va de 0 a 300
        BattleView.ZoneRuler r = ZoneRulers.of(GEOMETRY, 2, SideRole.DEFENDER);
        assertEquals(0, r.start());
        assertEquals(150, r.center());
        assertEquals(300, r.end());
        assertNull(r.toRear());                 // detrás de su reserva no hay nada
        assertEquals(250, r.toFront());
        assertTrue(ZoneRulers.of(GEOMETRY, 0, SideRole.DEFENDER).last());
    }

    @Test
    void lasMarcasVanCada50YLasLargasCada250() {
        List<BattleView.RulerTick> ticks = ZoneRulers.ticks(200, 400);
        assertEquals(3, ticks.size());           // 250, 300, 350
        assertEquals(25.0, ticks.get(0).pct(), 1e-9);
        assertTrue(ticks.get(0).major());        // 250
        assertFalse(ticks.get(1).major());
    }
}
