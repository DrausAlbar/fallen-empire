package com.microgames.fallenempire.admin;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.microgames.fallenempire.factions.catalog.Faction;
import com.microgames.fallenempire.factions.catalog.FactionRepository;
import com.microgames.fallenempire.factions.catalog.seed.FactionCatalogBaseline;
import com.microgames.fallenempire.testsupport.MemoryTable;

/** Mapa → Facciones: guardar valida nombre, color, niveles y margen. */
class AdminFactionServiceTest {

    private final MemoryTable<Faction> table = new MemoryTable<>("fe_faction", 1);
    private final FactionRepository repo = table.repository(FactionRepository.class);
    private final AdminFactionService service = new AdminFactionService(repo, null);

    AdminFactionServiceTest() {
        FactionCatalogBaseline.seed(repo);
    }

    private static Map<String, String> form(String name, String color, String spread, String... tiers) {
        Map<String, String> m = new HashMap<>(Map.of("name", name, "idea", "Idea", "color", color, "spread", spread));
        for (String t : tiers) {
            m.put("tier_" + t, "on");
        }
        return m;
    }

    @Test
    void savesAValidFaction() {
        assertEquals(List.of(), service.save("FAC02", form("Los Leales", "#abcdef", "10,5", "T1", "T3")));
        Faction f = repo.findByCode("FAC02").orElseThrow();
        assertEquals("Los Leales", f.getName());
        assertEquals("#ABCDEF", f.getColor());
        assertEquals(10.5, f.getSpreadPercent(), 1e-9);
        assertEquals(List.of("T1", "T3"), f.tiers());
    }

    @Test
    void rejectsBadValues() {
        List<String> errors = service.save("FAC02", form("El Imperio Caído", "azul", "95"));
        assertEquals(3, errors.size(), errors.toString());
        assertTrue(service.save("FAC99", form("X", "#000000", "1")).get(0).contains("no existe"));
        assertEquals("Los Legitimistas", repo.findByCode("FAC02").orElseThrow().getName());
    }
}