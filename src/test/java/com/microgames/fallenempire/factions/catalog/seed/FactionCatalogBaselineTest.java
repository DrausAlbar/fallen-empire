package com.microgames.fallenempire.factions.catalog.seed;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.microgames.fallenempire.factions.catalog.Faction;
import com.microgames.fallenempire.factions.catalog.FactionRepository;
import com.microgames.fallenempire.map.catalog.SectorRole;
import com.microgames.fallenempire.testsupport.MemoryTable;

/** Las cuatro facciones iniciales: el Imperio en el núcleo (T1–T4) y tres zonas (T1–T2), todas a ±13 %. */
class FactionCatalogBaselineTest {

    @Test
    void seedsTheFourFactionsOnce() {
        MemoryTable<Faction> table = new MemoryTable<>("fe_faction", 1);
        FactionRepository repo = table.repository(FactionRepository.class);
        FactionCatalogBaseline.seed(repo);
        FactionCatalogBaseline.seed(repo);
        List<Faction> all = repo.findAllByOrderByCode();
        assertEquals(4, all.size());
        Faction empire = all.get(0);
        assertEquals(SectorRole.IMPERIAL_CORE, empire.role());
        assertEquals(List.of("T1", "T2", "T3", "T4"), empire.tiers());
        for (int i = 1; i <= 3; i++) {
            assertEquals(SectorRole.FACTION_ZONE, all.get(i).role());
            assertEquals(i, all.get(i).getZone());
            assertEquals(List.of("T1", "T2"), all.get(i).tiers());
        }
        assertEquals(List.of("Los Legitimistas", "Los Constitucionalistas", "Los Autonomistas Económicos"),
                all.subList(1, 4).stream().map(Faction::getName).toList());
        all.forEach(f -> assertEquals(13, f.getSpreadPercent(), 1e-9));
    }
}