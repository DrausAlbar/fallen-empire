package com.microgames.fallenempire.map.catalog.seed;

import com.microgames.fallenempire.map.catalog.DistrictZoneRepository;
import com.microgames.fallenempire.map.catalog.DistrictZone;
import com.microgames.fallenempire.map.catalog.Urbanizability;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;

import org.junit.jupiter.api.Test;

import com.microgames.fallenempire.map.catalog.DistrictKind;
import com.microgames.fallenempire.map.catalog.DistrictKindRepository;
import com.microgames.fallenempire.map.catalog.PlaceCatalog;
import com.microgames.fallenempire.map.catalog.PlaceCatalogCheck;
import com.microgames.fallenempire.map.catalog.PlaceKind;
import com.microgames.fallenempire.map.catalog.PlaceOdds;
import com.microgames.fallenempire.map.catalog.PlaceWeight;
import com.microgames.fallenempire.map.catalog.PlaceWeightRepository;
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
        assertEquals(5, c.orbits().size());
        assertEquals(14, c.districts().size());
        assertEquals(15, c.zones().size());
        assertEquals(9, c.zones(true).size(), "climas");
        assertEquals(14, c.traits().size());
        assertEquals(5, c.richness().size());
        assertEquals(4, c.families().size());
        assertEquals(11, c.extractable().size());
    }

    @Test
    void lasRuinasSeQuitanDeUnCatalogoCargadoSiNadieLasUsa() {
        var zones = f.zones.repository(DistrictZoneRepository.class);
        DistrictZone ruins = new DistrictZone(RuinsRemoval.CODE, "Ruinas");
        ruins.setNotes(RuinsRemoval.NOTES);
        zones.save(ruins);
        PlaceWeight chance = f.weights.repository(PlaceWeightRepository.class)
                .save(new PlaceWeight(WeightTable.PLANET_ZONES, "PLA01", RuinsRemoval.CODE, 10));
        f.seedAgain();
        assertTrue(f.catalog().zone(RuinsRemoval.CODE).isPresent(), "el personal les dio probabilidad: se quedan");
        chance.setValue(0);
        f.seedAgain();
        assertTrue(f.catalog().zone(RuinsRemoval.CODE).isEmpty());
        assertTrue(f.weights.rows().stream().noneMatch(w -> w.getColumnCode().equals(RuinsRemoval.CODE)));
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
        // un continental tiene más distritos que un rocoso, más llanuras y menos montañas
        assertTrue(PlaceOdds.averageDistricts(c, "PLA01") > PlaceOdds.averageDistricts(c, "PLA06"));
        Map<String, Double> kinds = PlaceOdds.districtKinds(c, "PLA01");
        Map<String, Double> rocky = PlaceOdds.districtKinds(c, "PLA06");
        assertTrue(kinds.get("TER01") > rocky.getOrDefault("TER01", 0.0));
        assertTrue(kinds.getOrDefault("TER03", 0.0) < rocky.get("TER03"));
        assertEquals(java.util.Set.of("TER06", "TER07"), PlaceOdds.districtKinds(c, "PLA07").keySet(),
                "un gaseoso solo tiene capas de nubes y anillos");
        assertEquals(Map.of("TER06", 1.0), PlaceOdds.districtKinds(c, "PLA08"), "un cinturón, asteroides");
        // la gente vive en los continentales; en un gaseoso, solo en el orbital
        assertTrue(PlaceOdds.urbanizability(c, "PLA01").get(Urbanizability.HIGH) > 0.3);
        assertEquals(1.0, PlaceOdds.urbanizability(c, "PLA07").get(Urbanizability.NONE), 1e-9);
        assertTrue(PlaceOdds.urbanizability(c, "PLA06").keySet().stream().noneMatch(u -> u.atLeast(Urbanizability.MEDIUM)),
                "un rocoso no es habitable: nunca pasa de baja");
        // habitables: casi todos los continentales, pocos volcánicos y ninguno sin superficie
        assertTrue(PlaceOdds.habitableChance(c, "PLA01") > PlaceOdds.habitableChance(c, "PLA03"));
        assertTrue(PlaceOdds.habitableChance(c, "PLA03") > PlaceOdds.habitableChance(c, "PLA05"));
        for (String never : java.util.List.of("PLA06", "PLA07", "PLA08", "PLA09")) {
            assertEquals(0.0, PlaceOdds.habitableChance(c, never), 1e-9, never);
        }
        assertEquals(0.25, PlaceOdds.habitableInSector(c, "SEC01"), 0.05, "uno de cada cuatro");
        // la selva es del clima tropical y las dunas, sobre todo, del planeta desértico
        assertTrue(PlaceOdds.climates(c, "PLA02").getOrDefault("ZON15", 0.0) > 0);
        assertTrue(PlaceOdds.districtKinds(c, "PLA03").get("TER11") > kinds.getOrDefault("TER11", 0.0));
        // los gigantes gaseosos dan sobre todo gases
        Map<String, Double> sources = PlaceOdds.sourcesByFamily(c, "PLA07");
        assertTrue(sources.get("FAM03") > sources.get("FAM01"));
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

    @Test
    void elPasoDeDistritosPasaElBorradorAnteriorUnaSolaVezSinPisarLoEditado() {
        // el borrador anterior: tipo Fértil, pesos de distrito por tipo en %, 3/5/8/11/14 distritos, sin franjas
        DistrictKind fertile = new DistrictKind("DIS02", "Fértil");
        java.util.List.copyOf(f.districts.rows()).forEach(f.districts.repository(DistrictKindRepository.class)::delete);
        f.districts.repository(DistrictKindRepository.class).save(new DistrictKind("DIS01", "Habitable"));
        f.districts.repository(DistrictKindRepository.class).save(fertile);
        f.weights.rows().stream().filter(w -> w.getTable() == WeightTable.PLANET_DISTRICTS).toList()
                .forEach(w -> f.weights.repository(PlaceWeightRepository.class).delete(w));
        PlaceWeightRepository weights = f.weights.repository(PlaceWeightRepository.class);
        weights.save(new PlaceWeight(WeightTable.PLANET_DISTRICTS, "PLA01", "DIS01", 70));
        weights.save(new PlaceWeight(WeightTable.PLANET_DISTRICTS, "PLA01", "DIS02", 55));
        int[] old = {3, 5, 8, 11, 14};
        for (int i = 0; i < old.length; i++) {
            f.sizes.rows().get(i).setDistricts(old[i]);
        }
        f.sizes.rows().get(2).setDistricts(9); // editado en la herramienta: no se pisa
        f.stars.rows().forEach(s -> {
            s.setHabitableFrom(0);
            s.setHabitableTo(0);
        });
        f.galaxies.rows().get(0).setHomeDistricts("");

        f.seedAgain();

        assertTrue(f.districts.rows().stream().noneMatch(d -> d.getCode().equals("DIS02")), "Fértil se borra");
        assertTrue(f.weights.rows().stream().noneMatch(w -> w.getColumnCode().equals("DIS02")
                || w.getColumnCode().equals("DIS01")), "los pesos antiguos se van");
        assertTrue(f.catalog().weight(WeightTable.CLIMATE_TERRAINS, "ZON01", "TER01") > 0, "pesos nuevos");
        assertEquals(0, f.catalog().weight(WeightTable.PLANET_DISTRICTS, "PLA01", "TER01"), 1e-9,
                "solo los planetas sin superficie tienen terrenos propios");
        assertEquals(java.util.List.of(2, 3, 9, 7, 9), f.sizes.rows().stream().map(s -> s.getDistricts()).toList());
        assertEquals(3, f.stars.rows().get(2).getHabitableTo(), "la amarilla, franja 2–3");
        assertEquals(PlaceCatalogBaseline.HOME_DISTRICTS, f.galaxies.rows().get(0).getHomeDistricts());
        assertEquals(java.util.List.of(), PlaceCatalogCheck.problems(f.catalog()));

        f.galaxies.rows().get(0).setHomeDistricts("TER01/ZON01/");
        f.seedAgain();
        assertEquals("TER01/ZON01/", f.galaxies.rows().get(0).getHomeDistricts(), "no vuelve a pasar");
    }

    /** Un catálogo del modelo anterior (Habitable, Minero y Yermo) con algo editado por el personal. */
    private void oldModel() {
        var kinds = f.districts.repository(DistrictKindRepository.class);
        java.util.List.copyOf(f.districts.rows()).forEach(kinds::delete);
        for (String[] k : new String[][] {{"DIS01", "Habitable"}, {"DIS03", "Minero"}, {"DIS04", "Yermo"}}) {
            kinds.save(new DistrictKind(k[0], k[1]));
        }
        var zones = f.zones.repository(DistrictZoneRepository.class);
        zones.save(new DistrictZone("ZON10", "Microgravedad"));
        java.util.List.copyOf(f.zones.rows()).stream().filter(z -> z.getCode().compareTo("ZON12") >= 0)
                .forEach(zones::delete);
        zone("ZON02").setName("Árida");
        zone("ZON03").setName("Tundra"); // cambiado en la herramienta
        PlaceWeightRepository weights = f.weights.repository(PlaceWeightRepository.class);
        f.weights.rows().stream().filter(w -> w.getTable() == WeightTable.PLANET_DISTRICTS).toList()
                .forEach(weights::delete);
        weights.save(new PlaceWeight(WeightTable.PLANET_DISTRICTS, "PLA01", "DIS03", 70));
        weights.save(new PlaceWeight(WeightTable.SECTOR_RICHNESS, "SEC01", "FAM05", 120));
        f.galaxies.rows().get(0).setHomeDistricts("DIS01/DTA3/ZON01//");
    }

    @Test
    void elPasoATerrenosCambiaElModeloAnteriorEnteroUnaSolaVez() {
        oldModel();
        f.seedAgain();
        PlaceCatalog now = f.catalog();
        assertEquals(java.util.List.of(), PlaceCatalogCheck.problems(now));
        assertEquals(14, now.districts().size());
        assertTrue(now.districts().stream().allMatch(d -> d.getCode().startsWith("TER")));
        assertEquals(15, now.zones().size());
        assertTrue(now.zone("ZON10").isEmpty(), "la microgravedad son ahora los asteroides");
        assertEquals("Árido", zone("ZON02").getName());
        assertEquals("Tundra", zone("ZON03").getName(), "el nombre del personal se queda");
        assertEquals(Urbanizability.MEDIUM, zone("ZON03").getUrbanizability());
        assertTrue(f.weights.rows().stream().noneMatch(w -> w.getColumnCode().startsWith("DIS")
                || w.getColumnCode().equals("FAM05")));
        assertEquals(PlaceCatalogBaseline.HOME_DISTRICTS, f.galaxies.rows().get(0).getHomeDistricts());
        int weights = f.weights.rows().size();
        zone("ZON03").setUrbanizability(Urbanizability.LOW);
        f.seedAgain();
        assertEquals(weights, f.weights.rows().size());
        assertEquals(Urbanizability.LOW, zone("ZON03").getUrbanizability(), "no vuelve a pasar");
    }

    /** El catálogo cargado antes de los climas habitables o no: siete terrenos, un yacimiento y sin terreno por clima. */
    private void beforeClimates() {
        var kinds = f.districts.repository(DistrictKindRepository.class);
        java.util.List.copyOf(f.districts.rows()).stream().filter(d -> d.getCode().compareTo("TER08") >= 0)
                .forEach(kinds::delete);
        f.districts.rows().forEach(d -> {
            d.setMinDeposits(0);
            d.setMaxDeposits(0);
        });
        var zones = f.zones.repository(DistrictZoneRepository.class);
        java.util.List.copyOf(f.zones.rows()).stream()
                .filter(z -> PlaceClimateRedesign.NEW_CLIMATES.contains(z.getCode())).forEach(zones::delete);
        f.zones.rows().forEach(z -> z.setHabitable(false));
        zone("ZON04").setExcludes(PlaceClimateRedesign.OLD_COAST_EXCLUDES);
        zone("ZON12").setExcludes("ZON03"); // cambiado en la herramienta
        f.planets.rows().forEach(p -> p.setHabitableChancePercent(0));
        f.orbits.rows().forEach(o -> o.setHabitableFactorPercent(100));
        f.traits.rows().stream().filter(t -> t.getCode().equals(PlaceClimateRedesign.RADIOACTIVE))
                .forEach(t -> t.setModifierPercent(PlaceClimateRedesign.OLD_RADIOACTIVE_POINTS));
        PlaceWeightRepository weights = f.weights.repository(PlaceWeightRepository.class);
        java.util.List.copyOf(f.weights.rows()).stream()
                .filter(w -> java.util.Set.of(WeightTable.CLIMATE_TERRAINS, WeightTable.PLANET_TERRAINS,
                        WeightTable.TERRAIN_FAMILIES).contains(w.getTable())
                        || PlaceClimateRedesign.NEW_CLIMATES.contains(w.getColumnCode())).forEach(weights::delete);
        weights.save(new PlaceWeight(WeightTable.PLANET_RESOURCES, "PLA07", "RES011", 5));
        f.galaxies.rows().get(0).setHomeDistricts("TER01/ZON01,ZON12//;TER04/ZON01,ZON04/RES000/");
    }

    private java.util.List<String> cells() {
        return f.weights.rows().stream().map(w -> w.getTable() + " " + w.getRowCode() + " " + w.getColumnCode() + " "
                + w.getValue()).sorted().toList();
    }

    @Test
    void elPasoAClimasHabitablesONoDejaElCatalogoComoUnoNuevoSinPisarLoEditado() {
        java.util.List<String> fresh = cells();
        String coast = zone("ZON04").getExcludes();
        beforeClimates();
        f.seedAgain();
        PlaceCatalog now = f.catalog();
        assertEquals(java.util.List.of(), PlaceCatalogCheck.problems(now));
        assertEquals(fresh, cells());
        assertEquals(14, now.districts().size());
        assertEquals(2, now.district("TER03").orElseThrow().getMinDeposits());
        assertTrue(zone("ZON01").isHabitable());
        assertFalse(zone("ZON13").isHabitable());
        assertEquals(coast, zone("ZON04").getExcludes());
        assertEquals("ZON03", zone("ZON12").getExcludes(), "lo del personal se queda");
        assertEquals(PlaceCatalogBaseline.HOME_DISTRICTS, f.galaxies.rows().get(0).getHomeDistricts());
        f.planets.rows().get(0).setHabitableChancePercent(10);
        f.seedAgain();
        assertEquals(10, f.planets.rows().get(0).getHabitableChancePercent(), "no vuelve a pasar");
    }

    @Test
    void losAsteroidesPierdenLosGasesYLosGaseososElOxigenoUnaSolaVez() {
        java.util.List<String> fresh = cells();
        PlaceWeightRepository weights = f.weights.repository(PlaceWeightRepository.class);
        f.weights.rows().stream().filter(w -> w.getTable() == WeightTable.TERRAIN_FAMILIES
                && w.getRowCode().equals("TER06") && w.getColumnCode().equals("FAM04")).forEach(w -> w.setValue(15));
        weights.save(new PlaceWeight(WeightTable.TERRAIN_FAMILIES, "TER06", "FAM03", 5));
        PlaceWeight oxygen = new PlaceWeight(WeightTable.PLANET_RESOURCES, "PLA07", "RES011", 5);
        weights.save(oxygen);
        f.seedAgain();
        assertEquals(fresh, cells());
        weights.save(new PlaceWeight(WeightTable.PLANET_RESOURCES, "PLA07", "RES011", 5));
        f.seedAgain();
        assertEquals(fresh.size() + 1, cells().size(), "lo que añade después el personal se queda");
    }

    @Test
    void elAbrasadorSeQuedaSinAguaUnaSolaVez() {
        assertEquals("FAM04", zone("ZON13").getBlockedFamily(), "también en un catálogo nuevo");
        zone("ZON13").setBlockedFamily("");
        zone("ZON13").setNotes("Solo hábitats.");
        f.seedAgain();
        assertEquals("FAM04", zone("ZON13").getBlockedFamily());
        assertEquals(ScorchingWithoutWater.NOTES, zone("ZON13").getNotes());
        zone("ZON13").setBlockedFamily("");
        f.seedAgain();
        assertEquals("", zone("ZON13").getBlockedFamily(), "lo que quita el personal no vuelve");
    }

    private DistrictZone zone(String code) {
        return f.zones.rows().stream().filter(z -> z.getCode().equals(code)).findFirst().orElseThrow();
    }

    private static double sum(Map<String, Double> m) {
        return m.values().stream().mapToDouble(Double::doubleValue).sum();
    }
}
