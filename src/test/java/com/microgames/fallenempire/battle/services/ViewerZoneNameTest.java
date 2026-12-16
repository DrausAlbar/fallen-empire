package com.microgames.fallenempire.battle.services;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

import com.microgames.fallenempire.battle.entities.SideRole;

/** Cada jugador ve sus zonas por su nombre y las del enemigo marcadas como enemigas. */
class ViewerZoneNameTest {

    @Test
    void elAtacanteMarcaLasZonasDelDefensor() {
        assertEquals("Frente", BattleViewService.viewerZoneName("Frente (atacante)", 3, SideRole.ATTACKER));
        assertEquals("Tierra de nadie", BattleViewService.viewerZoneName("Tierra de nadie", 4, SideRole.ATTACKER));
        assertEquals("Frente enemigo", BattleViewService.viewerZoneName("Frente (defensor)", 5, SideRole.ATTACKER));
        assertEquals("Línea enemiga", BattleViewService.viewerZoneName("Línea (defensor)", 6, SideRole.ATTACKER));
        assertEquals("Retaguardia enemiga", BattleViewService.viewerZoneName("Retaguardia (defensor)", 7, SideRole.ATTACKER));
        assertEquals("Reserva enemiga", BattleViewService.viewerZoneName("Reserva (defensor)", 8, SideRole.ATTACKER));
    }

    @Test
    void elDefensorMarcaLasZonasDelAtacante() {
        assertEquals("Reserva enemiga", BattleViewService.viewerZoneName("Reserva (atacante)", 0, SideRole.DEFENDER));
        assertEquals("Frente enemigo", BattleViewService.viewerZoneName("Frente (atacante)", 3, SideRole.DEFENDER));
        assertEquals("Tierra de nadie", BattleViewService.viewerZoneName("Tierra de nadie", 4, SideRole.DEFENDER));
        assertEquals("Línea", BattleViewService.viewerZoneName("Línea (defensor)", 6, SideRole.DEFENDER));
    }
}
