package com.microgames.fallenempire.diplomacy.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

/** Relaciones entre jugadores a partir de tratados en vigor y alianzas (paso 11). */
class RelationsTest {

    @Test
    void sinTratadosTodosSonNeutrales() {
        Relations r = Relations.none();
        assertFalse(r.hostile(1, 2));
        assertFalse(r.sharesVision(1, 2));
        assertTrue(r.mayStop(1, null));
        assertFalse(r.mayStop(1, 2L));
        assertTrue(r.mayStop(1, 1L));
    }

    @Test
    void todosContraTodosComoAntesDeLaDiplomacia() {
        Relations r = Relations.freeForAll();
        assertTrue(r.hostile(1, 2));
        assertFalse(r.hostile(1, 1));
    }

    @Test
    void laGuerraHaceHostilesYDejaParar() {
        Relations r = new Relations(List.of(new Relations.Link(1, 2, TreatyType.WAR)), Map.of(), Map.of());
        assertTrue(r.hostile(2, 1));
        assertTrue(r.mayStop(1, 2L));
        assertFalse(r.hostile(1, 3));
    }

    @Test
    void elDerechoDePasoYLaVisionCompartida() {
        Relations r = new Relations(List.of(new Relations.Link(1, 2, TreatyType.PASSAGE),
                new Relations.Link(1, 3, TreatyType.VISION)), Map.of(), Map.of());
        assertTrue(r.mayStop(1, 2L));
        assertFalse(r.mayStop(1, 3L));
        assertTrue(r.sharesVision(1, 3));
        assertTrue(r.sharesVision(3, 1));
        assertFalse(r.sharesVision(1, 2));
    }

    @Test
    void losAliadosNoSeCombatenYCompartenTodo() {
        Relations r = new Relations(List.of(new Relations.Link(1, 2, TreatyType.WAR)), Map.of(1L, 9L, 2L, 9L),
                Map.of());
        assertTrue(r.allied(1, 2));
        assertFalse(r.hostile(1, 2));
        assertTrue(r.sharesVision(1, 2));
        assertTrue(r.mayStop(1, 2L));
    }

    @Test
    void sinTratadosLibresElLiderFirmaPorTodos() {
        Relations r = new Relations(List.of(new Relations.Link(1, 3, TreatyType.WAR)), Map.of(1L, 9L, 2L, 9L),
                Map.of(2L, 1L));
        assertEquals(1, r.effective(2));
        assertTrue(r.hostile(2, 3));
        assertFalse(r.hostile(2, 1));
    }

    @Test
    void elProtectorado() {
        Relations r = new Relations(List.of(new Relations.Link(1, 2, TreatyType.VASSALAGE)), Map.of(), Map.of());
        assertEquals(1L, r.protectorOf(2));
        assertNull(r.protectorOf(1));
    }
}
