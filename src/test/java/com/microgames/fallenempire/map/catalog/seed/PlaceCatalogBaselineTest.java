package com.microgames.fallenempire.map.catalog.seed;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;

import org.junit.jupiter.api.Test;

import com.microgames.fallenempire.map.catalog.PlaceCatalog;
import com.microgames.fallenempire.map.catalog.PlaceCatalogCheck;
import com.microgames.fallenempire.map.catalog.PlaceKind;
import com.microgames.fallenempire.map.catalog.PlaceOdds;
import com.microgames.fallenempire.map.catalog.WeightTable;

/** El borrador del catálogo de lugares (docs/plan-colonias.md 2.3): completo, coherente y con la cascada esperada. */
class PlaceCatalogBaselineTest {

    private final PlaceCatalogFixture f = PlaceCatalogFixture.seeded();
    private final PlaceCatalog c = f.catalog();

    @Test
    void cargaElBorradorEntero() {
        assertEquals(1, c.galaxies().size());
        assertEquals(8, c.sectors().size());
        assertEquals(8, c.stars().size());
        assertEquals(9, c.planets().size());
        assertEquals(5, c.sizes().size());
        assertEquals(4, c.districts().size());
        assertEquals(14, c.traits().size());
        assertEquals(5, c.richness().size());
        assertEquals(5, c.families().size());
        assertEquals(14, c.extractable().size());
    }

    @Test
    void sinAvisos() {
        assertEquals(java.util.List.of(), PlaceCatalogCheck.problems(c));
    }

    @Test
    void soloCargaSiEstaVacio() {
        int weights = f.weights.rows().size();
        f.seedAgain();
        assertEquals(weights, f.weights.rows().size());
        assertEquals(9, f.planets.rows().size());
    }

    @Test
    void lasPartesSumanUno() {
        for (WeightTable t : WeightTable.values()) {
            if (t.getMode() != WeightTable.Mode.WEIGHT) {
                continue;
            }
            for (String row : c.rows(t)) {
                Map<String, Double> s = PlaceOdds.shares(c, t, row);
                if (!s.isEmpty()) {
                    assertEquals(1.0, sum(s), 1e-9, t + " " + row);
                }
            }
        }
        for (String sector : c.codes(PlaceKind.SECTOR)) {
            assertEquals(1.0, sum(PlaceOdds.planetsInSector(c, sector)), 1e-9, sector);
        }
    }

    @Test
    void cascadaConSentido() {
        // las enanas rojas abundan en la periferia; el brazo espiral tiene más continentales que la periferia
        assertTrue(PlaceOdds.shares(c, WeightTable.SECTOR_STARS, "SEC05").get("EST01") > 0.4);
        assertTrue(PlaceOdds.planetsInSector(c, "SEC01").get("PLA01")
                > PlaceOdds.planetsInSector(c, "SEC05").get("PLA01"));
        // un continental tiene más distritos que un rocoso y casi todos sus distritos son habitables o fértiles
        assertTrue(PlaceOdds.averageDistricts(c, "PLA01") > PlaceOdds.averageDistricts(c, "PLA06"));
        Map<String, Double> kinds = PlaceOdds.districtKinds(c, "PLA01");
        assertEquals(0.70, kinds.get("DIS01"), 1e-9, "habitable: su %");
        assertTrue(kinds.get("DIS04") < 0.10, "yermo: solo si no sale nada más");
        // los gigantes gaseosos dan sobre todo gases
        Map<String, Double> sources = PlaceOdds.sourcesByFamily(c, "PLA07");
        assertTrue(sources.get("FAM03") > sources.get("FAM01"));
        assertEquals(0.0, sources.get("FAM05"), 1e-9, "sin distritos fértiles");
    }

    @Test
    void unaLunaEnUnoDeCadaDiezPlanetas() {
        for (var p : c.planets()) {
            boolean withMoon = !p.isMoon() && !p.getCode().equals("PLA08");
            assertEquals(withMoon ? 0.10 : 0.0, PlaceOdds.averageMoons(p), 1e-9, p.getCode());
        }
    }

    @Test
    void elPasoEnsurePasaLasLunasDelPrimerBorradorSinPisarLasEditadas() {
        var oldDraft = f.planets.rows().stream().filter(p -> p.getCode().equals("PLA07")).findFirst().orElseThrow();
        oldDraft.setMoonChancePercent(0);
        oldDraft.setMinMoons(1);
        oldDraft.setMaxMoons(4);
        var edited = f.planets.rows().stream().filter(p -> p.getCode().equals("PLA01")).findFirst().orElseThrow();
        edited.setMoonChancePercent(0);
        edited.setMinMoons(0);
        edited.setMaxMoons(3);
        f.seedAgain();
        assertEquals(PlaceCatalogBaseline.MOON_CHANCE, oldDraft.getMoonChancePercent());
        assertEquals(1, oldDraft.getMinMoons());
        assertEquals(1, oldDraft.getMaxMoons());
        assertEquals(0, edited.getMoonChancePercent());
        assertEquals(3, edited.getMaxMoons());
    }

    private static double sum(Map<String, Double> m) {
        return m.values().stream().mapToDouble(Double::doubleValue).sum();
    }
}
