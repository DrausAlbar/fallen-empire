package com.microgames.fallenempire.map.catalog;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

/** Cascada de probabilidades sobre un catálogo mínimo hecho a mano. */
class PlaceOddsTest {

    @Test
    void exclusionGanaElPrimeroYReservaSiNoSaleNada() {
        DistrictKind a = district("DIS01", "", false);
        DistrictKind b = district("DIS02", "", false);
        DistrictKind waste = district("DIS03", "DIS01", true);
        PlanetType p = new PlanetType("PLA01", "Prueba");
        PlaceCatalog c = PlaceCatalog.of(List.of(), List.of(), List.of(), List.of(p), List.of(),
                List.of(a, b, waste), List.of(), List.of(), List.of(), List.of(), List.of(
                        new PlaceWeight(WeightTable.PLANET_DISTRICTS, "PLA01", "DIS01", 50),
                        new PlaceWeight(WeightTable.PLANET_DISTRICTS, "PLA01", "DIS02", 40),
                        new PlaceWeight(WeightTable.PLANET_DISTRICTS, "PLA01", "DIS03", 20)));
        Map<String, Double> k = PlaceOdds.districtKinds(c, "PLA01");
        assertEquals(0.50, k.get("DIS01"), 1e-9);
        assertEquals(0.40, k.get("DIS02"), 1e-9);
        // sale con su 20 % si no sale DIS01 (lo excluye), más lo que queda vacío: 0.2·0.5 + 0.5·0.6·0.8
        assertEquals(0.2 * 0.5 + 0.5 * 0.6 * 0.8, k.get("DIS03"), 1e-9);
    }

    @Test
    void planetasDeUnSectorPesanPorLaEstrella() {
        StarType big = new StarType("EST01", "Grande");
        big.setMinPlanets(6);
        big.setMaxPlanets(6);
        StarType small = new StarType("EST02", "Pequeña");
        small.setMinPlanets(2);
        small.setMaxPlanets(2);
        SectorType s = new SectorType("SEC01", "Sector");
        PlanetType x = new PlanetType("PLA01", "X");
        PlanetType y = new PlanetType("PLA02", "Y");
        PlaceCatalog c = PlaceCatalog.of(List.of(), List.of(s), List.of(big, small), List.of(x, y), List.of(),
                List.of(), List.of(), List.of(), List.of(), List.of(), List.of(
                        new PlaceWeight(WeightTable.SECTOR_STARS, "SEC01", "EST01", 1),
                        new PlaceWeight(WeightTable.SECTOR_STARS, "SEC01", "EST02", 1),
                        new PlaceWeight(WeightTable.STAR_PLANETS, "EST01", "PLA01", 1),
                        new PlaceWeight(WeightTable.STAR_PLANETS, "EST02", "PLA02", 1)));
        assertEquals(4.0, PlaceOdds.planetsPerSystem(c, "SEC01"), 1e-9);
        Map<String, Double> planets = PlaceOdds.planetsInSector(c, "SEC01");
        assertEquals(0.75, planets.get("PLA01"), 1e-9);
        assertEquals(0.25, planets.get("PLA02"), 1e-9);
    }

    private static DistrictKind district(String code, String excludes, boolean fallback) {
        DistrictKind d = new DistrictKind(code, code);
        d.setExcludes(excludes);
        d.setFallback(fallback);
        return d;
    }
}
