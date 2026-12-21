package com.microgames.fallenempire.battle.services;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.microgames.fallenempire.battle.dto.OrderOption;
import com.microgames.fallenempire.battle.dto.PanelOrder;
import com.microgames.fallenempire.battle.dto.TargetOption;

/** Zona destino en la ficha de la orden de la tarjeta grande: qué zonas se ofrecen y cuál sale marcada. */
class GroupPanelZonesTest {

    private static final List<TargetOption> TARGETS = List.of(
            new TargetOption(7L, "CL-2 (4 naves)", "ALLY"),
            new TargetOption(2L, "Frente · su zona, sin viaje", "AHEAD-9"),
            new TargetOption(3L, "Avanzada · 2 UT de viaje", "AHEAD-9"),
            new TargetOption(4L, "Medio · 3 UT de viaje", "AIM-5", true),
            new TargetOption(1L, "Retaguardia · 2 UT", "ZONE"));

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
        assertNull(new PanelOrder("i", option(null)).defaultZone());
    }

    private static PanelOrder panel(String kind) {
        List<TargetOption> zones = GroupPanelBuilder.zonesFor(option(kind), TARGETS);
        if (kind.startsWith("AHEAD")) {   // sin preferida sale la primera: se invierte el orden para comprobarlo
            zones = List.of(zones.get(1), zones.get(0));
        }
        return new PanelOrder("i", option(kind), zones);
    }

    private static List<Long> ids(List<TargetOption> zones) {
        return zones.stream().map(TargetOption::id).toList();
    }

    private static OrderOption option(String kind) {
        return new OrderOption(9L, "Orden", true, null, null, kind, List.of(100), false, List.of(),
                List.of(), "Misiones", List.of());
    }
}
