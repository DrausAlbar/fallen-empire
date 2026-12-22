package com.microgames.fallenempire.map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.microgames.fallenempire.game.entities.GameType;
import com.microgames.fallenempire.game.entities.VictoryType;
import com.microgames.fallenempire.map.catalog.PlaceCatalog;
import com.microgames.fallenempire.map.catalog.seed.PlaceCatalogFixture;
import com.microgames.fallenempire.game.rules.ColonyRules;

class GalaxyServiceTest {

    private final PlaceCatalog catalog = PlaceCatalogFixture.seeded().catalog();

    @Test
    void soloTienenMapaLosTiposConPlantilla() {
        GameType battles = new GameType("BATTLE_TEST", "Partida normal", false, 2, 2, 1.0, VictoryType.BATTLE_WINS);
        assertFalse(GalaxyService.hasMap(battles));
        GameType colonies = new GameType("COLONIES", "Colonias", false, 2, 6, 1.0, VictoryType.SECTOR_POINTS);
        colonies.setColony(ColonyRules.standard("GAL01"));
        assertTrue(GalaxyService.hasMap(colonies));
    }

    @Test
    void avisaSiFaltaLaPlantillaOSiLasPlazasNoCaben() {
        assertEquals(List.of(), GalaxyService.problems(catalog, "GAL01", 2));
        assertEquals(List.of(), GalaxyService.problems(catalog, "GAL01", 6));
        assertEquals(1, GalaxyService.problems(catalog, "GAL01", 7).size());
        assertEquals(1, GalaxyService.problems(catalog, "GAL01", 1).size());
        assertTrue(GalaxyService.problems(catalog, "GAL99", 4).get(0).contains("GAL99"));
    }
}