package com.microgames.fallenempire.battle.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

import com.microgames.fallenempire.battle.entities.SideRole;

/** Cada jugador ve sus zonas por su nombre y las del enemigo marcadas como enemigas. */
class ZoneNamesTest {

    @Test
    void elAtacanteMarcaLasZonasDelDefensor() {
        assertEquals("Frente", ZoneNames.forViewer("Frente (atacante)", 3, SideRole.ATTACKER));
        assertEquals("Tierra de nadie", ZoneNames.forViewer("Tierra de nadie", 4, SideRole.ATTACKER));
        assertEquals("Frente enemigo", ZoneNames.forViewer("Frente (defensor)", 5, SideRole.ATTACKER));
        assertEquals("Línea enemiga", ZoneNames.forViewer("Línea (defensor)", 6, SideRole.ATTACKER));
        assertEquals("Retaguardia enemiga", ZoneNames.forViewer("Retaguardia (defensor)", 7, SideRole.ATTACKER));
        assertEquals("Reserva enemiga", ZoneNames.forViewer("Reserva (defensor)", 8, SideRole.ATTACKER));
    }

    @Test
    void elDefensorMarcaLasZonasDelAtacante() {
        assertEquals("Reserva enemiga", ZoneNames.forViewer("Reserva (atacante)", 0, SideRole.DEFENDER));
        assertEquals("Frente enemigo", ZoneNames.forViewer("Frente (atacante)", 3, SideRole.DEFENDER));
        assertEquals("Tierra de nadie", ZoneNames.forViewer("Tierra de nadie", 4, SideRole.DEFENDER));
        assertEquals("Línea", ZoneNames.forViewer("Línea (defensor)", 6, SideRole.DEFENDER));
    }
}
