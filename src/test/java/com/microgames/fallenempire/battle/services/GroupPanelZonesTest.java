package com.microgames.fallenempire.battle.services;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.microgames.fallenempire.battle.dto.BattleView;

/** Zona destino en la ficha de la orden de la tarjeta grande: qué zonas se ofrecen y cuál sale marcada. */
class GroupPanelZonesTest {

    private static final List<BattleView.TargetOption> TARGETS = List.of(
            new BattleView.TargetOption(7L, "CL-2 (4 naves)", "ALLY"),
            new BattleView.TargetOption(2L, "Frente · su zona, sin viaje", "AHEAD-9"),
            new BattleView.TargetOption(3L, "Avanzada · 2 UT de viaje", "AHEAD-9"),
            new BattleView.TargetOption(4L, "Medio · 3 UT de viaje", "AIM-5", true),
            new BattleView.TargetOption(1L, "Retaguardia · 2 UT", "ZONE"));

    @Test
    void cadaOrdenRecibeSoloSusZonas() {
        assertEquals(List.of(2L, 3L), ids(GroupPanelBuilder.zonesFor(option("AHEAD-9"), TARGETS)));
        assertEquals(List.of(4L), ids(GroupPanelBuilder.zonesFor(option("AIM-5"), TARGETS)));
        assertEquals(List.of(1L), ids(GroupPanelBuilder.zonesFor(option("ZONE"), TARGETS)));
    }

    @Test
    void lasOrdenesSinZonaNoOfrecenNinguna() {
        assertTrue(GroupPanelBuilder.zonesFor(option(null), TARGETS).isEmpty());
        assertTrue(GroupPanelBuilder.zonesFor(option("ALLY"), TARGETS).isEmpty());
    }

    @Test
    void saleMarcadaLaPreferidaOLaPrimera() {
        assertEquals(3L, panel("AHEAD-9").defaultZone());
        assertEquals(4L, panel("AIM-5").defaultZone());
        assertNull(new BattleView.PanelOrder("i", option(null)).defaultZone());
    }

    private static BattleView.PanelOrder panel(String kind) {
        List<BattleView.TargetOption> zones = GroupPanelBuilder.zonesFor(option(kind), TARGETS);
        if (kind.startsWith("AHEAD")) {   // sin preferida sale la primera: se invierte el orden para comprobarlo
            zones = List.of(zones.get(1), zones.get(0));
        }
        return new BattleView.PanelOrder("i", option(kind), zones);
    }

    private static List<Long> ids(List<BattleView.TargetOption> zones) {
        return zones.stream().map(BattleView.TargetOption::id).toList();
    }

    private static BattleView.OrderOption option(String kind) {
        return new BattleView.OrderOption(9L, "Orden", true, null, null, kind, List.of(100), false, List.of(),
                List.of(), "Misiones", List.of());
    }
}
