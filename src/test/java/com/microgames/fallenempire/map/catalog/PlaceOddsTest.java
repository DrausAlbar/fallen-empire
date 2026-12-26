package com.microgames.fallenempire.map.catalog;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

/** Cascada de probabilidades sobre un catálogo mínimo hecho a mano. */
class PlaceOddsTest {

    @Test
    void elTerrenoSaleDelClimaPorLoTipicoQueEsEnElPlaneta() {
        PlanetType p = new PlanetType("PLA01", "Prueba");
        p.setHabitableChancePercent(100);
        PlanetType gas = new PlanetType("PLA07", "Gaseoso");
        DistrictZone temperate = climate("ZON01", Urbanizability.HIGH, true);
        DistrictZone cold = climate("ZON03", Urbanizability.MEDIUM, true);
        DistrictZone airless = climate("ZON14", Urbanizability.LOW, false);
        PlaceCatalog c = PlaceCatalog.builder().planets(List.of(p, gas)).zones(List.of(temperate, cold, airless))
                .districts(List.of(terrain("TER01", 0), terrain("TER03", -1), terrain("TER07", 0)))
                .weights(List.of(new PlaceWeight(WeightTable.PLANET_CLIMATES, "PLA01", "ZON01", 75),
                        new PlaceWeight(WeightTable.PLANET_CLIMATES, "PLA01", "ZON03", 25),
                        new PlaceWeight(WeightTable.PLANET_CLIMATES, "PLA01", "ZON14", 900),
                        new PlaceWeight(WeightTable.CLIMATE_TERRAINS, "ZON01", "TER01", 50),
                        new PlaceWeight(WeightTable.CLIMATE_TERRAINS, "ZON01", "TER03", 50),
                        new PlaceWeight(WeightTable.CLIMATE_TERRAINS, "ZON03", "TER03", 10),
                        new PlaceWeight(WeightTable.PLANET_TERRAINS, "PLA01", "TER01", 300),
                        new PlaceWeight(WeightTable.PLANET_DISTRICTS, "PLA07", "TER07", 5))).build();
        assertEquals(0.75, DistrictRules.terrains(c, "PLA01", "ZON01").get("TER01"), 1e-9, "150 de 200");
        assertEquals(Map.of("TER03", 1.0), DistrictRules.terrains(c, "PLA01", "ZON03"));
        assertEquals(Map.of("TER07", 1.0), DistrictRules.terrains(c, "PLA07", "ZON01"), "sus terrenos propios");
        assertEquals(java.util.Set.of("ZON01", "ZON03"), DistrictRules.climates(c, "PLA01", true, "", "").keySet());
        assertEquals(Map.of("ZON14", 1.0), DistrictRules.climates(c, "PLA01", false, "", ""));
        Map<String, Double> k = PlaceOdds.districtKinds(c, "PLA01");
        assertEquals(0.75 * 0.75, k.get("TER01"), 1e-9);
        assertEquals(0.75 * 0.25 + 0.25, k.get("TER03"), 1e-9);
    }

    @Test
    void unPlanetaEsHabitableONoSegunSuTipoSuOrbitaYSusRasgos() {
        PlanetType p = new PlanetType("PLA02", "Oceánico");
        p.setHabitableChancePercent(90);
        OrbitBand near = orbit("ZOR2", -1);
        near.setHabitableFactorPercent(60);
        assertEquals(0.9, DistrictRules.habitableChance(p, null, List.of()), 1e-9);
        assertEquals(0.54, DistrictRules.habitableChance(p, near, List.of()), 1e-9);
        assertEquals(0.39, DistrictRules.habitableChance(p, near, List.of(-15)), 1e-9);
        assertEquals(1.0, DistrictRules.habitableChance(p, null, List.of(20)), 1e-9, "como mucho, seguro");
        assertEquals(0.0, DistrictRules.habitableChance(p, null, List.of(DistrictRules.NEVER_HABITABLE, 20)), 1e-9);
        assertEquals(0.0, DistrictRules.habitableChance(new PlanetType("PLA06", "Rocoso"), null, List.of(20)), 1e-9,
                "un tipo que nunca lo es, tampoco con rasgos");
    }

    @Test
    void laUrbanizabilidadSaleDelClimaElTerrenoYLasCaracteristicas() {
        DistrictZone temperate = climate("ZON01", Urbanizability.HIGH, true);
        DistrictZone airless = climate("ZON14", Urbanizability.LOW, false);
        DistrictZone irradiated = new DistrictZone("ZON07", "Irradiado");
        irradiated.setUrbanSteps(-1);
        DistrictKind plain = terrain("TER01", 0);
        DistrictKind mountain = terrain("TER03", -1);
        DistrictKind asteroids = terrain("TER06", -3);
        assertEquals(Urbanizability.HIGH, DistrictRules.urbanizability(plain, List.of(temperate)));
        assertEquals(Urbanizability.MEDIUM, DistrictRules.urbanizability(mountain, List.of(temperate)));
        assertEquals(Urbanizability.LOW, DistrictRules.urbanizability(mountain, List.of(temperate, irradiated)));
        assertEquals(Urbanizability.NONE, DistrictRules.urbanizability(asteroids, List.of(airless)));
        assertEquals(Urbanizability.LOW, DistrictRules.urbanizability(plain, List.of(airless)));
    }

    @Test
    void nuncaHayMasYacimientosQueCupos() {
        DistrictKind crater = terrain("TER14", 0);
        crater.setSlots(4);
        crater.setMinDeposits(2);
        crater.setMaxDeposits(5);
        assertEquals(2, DistrictRules.minDeposits(crater, 4));
        assertEquals(4, DistrictRules.maxDeposits(crater, 4));
        assertEquals(1, DistrictRules.minDeposits(crater, 1));
        assertEquals(1, DistrictRules.maxDeposits(crater, 1));
        assertEquals(3.0, DistrictRules.averageDeposits(crater), 1e-9);
    }

    @Test
    void losCuposSonLosDelTerrenoMasLosDeSusCaracteristicas() {
        DistrictKind mountain = terrain("TER03", -1);
        mountain.setSlots(3);
        DistrictZone unstable = new DistrictZone("ZON08", "Inestable");
        unstable.setSlotsDelta(-2);
        DistrictZone worse = new DistrictZone("ZON99", "Peor");
        worse.setSlotsDelta(-5);
        PlaceCatalog c = PlaceCatalog.builder().districts(List.of(mountain)).zones(List.of(unstable, worse)).build();
        assertEquals(3, DistrictRules.slots(c, "TER03", List.of()));
        assertEquals(1, DistrictRules.slots(c, "TER03", List.of("ZON08")));
        assertEquals(DistrictRules.MIN_SLOTS, DistrictRules.slots(c, "TER03", List.of("ZON99")));
        assertEquals(0, DistrictRules.slots(c, "TER99", List.of()), "terreno desconocido");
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
        PlaceCatalog c = PlaceCatalog.builder().sectors(List.of(s)).stars(List.of(big, small))
                .planets(List.of(x, y)).weights(List.of(
                        new PlaceWeight(WeightTable.SECTOR_STARS, "SEC01", "EST01", 1),
                        new PlaceWeight(WeightTable.SECTOR_STARS, "SEC01", "EST02", 1),
                        new PlaceWeight(WeightTable.STAR_PLANETS, "EST01", "PLA01", 1),
                        new PlaceWeight(WeightTable.STAR_PLANETS, "EST02", "PLA02", 1)))
                .build();
        assertEquals(4.0, PlaceOdds.planetsPerSystem(c, "SEC01"), 1e-9);
        Map<String, Double> planets = PlaceOdds.planetsInSector(c, "SEC01");
        assertEquals(0.75, planets.get("PLA01"), 1e-9);
        assertEquals(0.25, planets.get("PLA02"), 1e-9);
    }

    @Test
    void laZonaOrbitalMultiplicaLosPesosDeLaEstrella() {
        StarType star = new StarType("EST01", "Estrella");
        star.setMinPlanets(3);
        star.setMaxPlanets(3);
        star.setHabitableFrom(2);
        star.setHabitableTo(2);
        PlanetType hot = new PlanetType("PLA01", "Caliente");
        PlanetType cold = new PlanetType("PLA02", "Frío");
        OrbitBand inner = orbit("ZOR1", -1);
        OrbitBand mid = orbit("ZOR2", 0);
        OrbitBand outer = orbit("ZOR3", 1);
        PlaceCatalog c = PlaceCatalog.builder().stars(List.of(star)).planets(List.of(hot, cold))
                .orbits(List.of(outer, inner, mid)).weights(List.of(
                        new PlaceWeight(WeightTable.STAR_PLANETS, "EST01", "PLA01", 1),
                        new PlaceWeight(WeightTable.STAR_PLANETS, "EST01", "PLA02", 1),
                        new PlaceWeight(WeightTable.ORBIT_PLANETS, "ZOR1", "PLA02", 0),
                        new PlaceWeight(WeightTable.ORBIT_PLANETS, "ZOR3", "PLA01", 300)))
                .build();
        assertEquals(Map.of("PLA01", 1.0), PlaceOdds.planetsAt(c, "EST01", "ZOR1"), "el 0 prohíbe");
        assertEquals(0.5, PlaceOdds.planetsAt(c, "EST01", "ZOR2").get("PLA01"), 1e-9, "sin dato, ×1");
        assertEquals(0.75, PlaceOdds.planetsAt(c, "EST01", "ZOR3").get("PLA01"), 1e-9);
        // órbitas 1, 2 y 3: dentro, en la franja y fuera; de media (1 + 0.5 + 0.75) / 3 calientes
        assertEquals(2.25 / 3, PlaceOdds.planetsOfStar(c, star).get("PLA01"), 1e-9);
        assertEquals("ZOR1", OrbitZones.band(c, star, 1, 3).orElseThrow().getCode());
        assertEquals("ZOR3", OrbitZones.band(c, star, 3, 3).orElseThrow().getCode());
    }

    private static DistrictKind terrain(String code, int urbanSteps) {
        DistrictKind d = new DistrictKind(code, code);
        d.setUrbanSteps(urbanSteps);
        return d;
    }

    private static DistrictZone climate(String code, Urbanizability urbanizability, boolean habitable) {
        DistrictZone z = new DistrictZone(code, code);
        z.setClimate(true);
        z.setUrbanizability(urbanizability);
        z.setHabitable(habitable);
        return z;
    }

    private static OrbitBand orbit(String code, int offset) {
        OrbitBand b = new OrbitBand(code, code);
        b.setOffset(offset);
        return b;
    }
}
