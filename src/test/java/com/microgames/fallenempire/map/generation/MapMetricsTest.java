package com.microgames.fallenempire.map.generation;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.microgames.fallenempire.map.catalog.seed.PlaceCatalogFixture;
import com.microgames.fallenempire.map.generation.MapMetrics.StartFairness;

class MapMetricsTest {

    private final GeneratedGalaxy map = GalaxyGenerator.generate(PlaceCatalogFixture.seeded().catalog(), "GAL01", 4,
            11L, new GalaxyGenerator.Names(List.of("A"), List.of("B")));

    @Test
    void elTerritorioEsDeQuienEstaMasCercaYLosEmpatesNoCuentan() {
        int[] a = {0, 1, 2, 3};
        int[] b = {3, 2, 1, MapMetrics.UNREACHABLE};
        int[] c = {3, 1, 2, 3};
        assertArrayEquals(new int[] {0, -1, 1, -1}, MapMetrics.territoryOwners(List.of(a, b, c), 4));
    }

    @Test
    void cadaInicioTieneSusMedidas() {
        List<StartFairness> starts = MapMetrics.fairness(map, 3);
        assertEquals(4, starts.size());
        int territory = 0;
        for (StartFairness s : starts) {
            assertTrue(s.territory() > 0, "al menos su propio sistema natal");
            assertTrue(s.toHome() > 0 && s.toCore() > 0 && s.toFaction() > 0);
            assertTrue(s.territoryYield() > 0);
            territory += s.territory();
        }
        assertTrue(territory <= map.systems().size());
    }

    @Test
    void losRecursosCuadranConLasFuentesDelMapa() {
        long sources = map.bodies().stream().flatMap(b -> b.districts().stream()).mapToLong(d -> d.sources().size())
                .sum();
        assertEquals(sources, MapMetrics.resources(map).values().stream().mapToInt(MapMetrics.ResourceShare::sources)
                .sum());
        int[] bySystem = MapMetrics.yieldBySystem(map);
        int bySector = 0;
        for (int s = 0; s < map.sectors().size(); s++) {
            bySector += MapMetrics.sectorYield(map, s).values().stream().mapToInt(Integer::intValue).sum();
        }
        assertEquals(java.util.Arrays.stream(bySystem).sum(), bySector);
    }
}