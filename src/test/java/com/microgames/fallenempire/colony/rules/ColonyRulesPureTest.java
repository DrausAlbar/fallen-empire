package com.microgames.fallenempire.colony.rules;

import com.microgames.fallenempire.map.catalog.Urbanizability;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;

import com.microgames.fallenempire.colony.catalog.ConstructionKind;
import com.microgames.fallenempire.colony.catalog.ConstructionModifier;
import com.microgames.fallenempire.colony.catalog.ModifierEffect;
import com.microgames.fallenempire.colony.catalog.ConstructionType;

/** Reglas puras de las colonias: dónde va cada construcción, niveles, energía y almacén. */
class ColonyRulesPureTest {

    private static ConstructionType type(String code, String districts, boolean extraction, String building) {
        ConstructionType t = new ConstructionType(code, code, ConstructionKind.PRODUCTION);
        t.setDistricts(districts);
        t.setExtraction(extraction);
        t.setProductionBuilding(building);
        t.setMaxLevel(3);
        t.setCostCredits(1000);
        t.setBuildSeconds(7200);
        return t;
    }

    private static final BuildRules.Site ORE = new BuildRules.Site(2, "TER03", Set.of("ZON02"), "BLD003", 3);
    private static final BuildRules.Site BARREN = new BuildRules.Site(3, "TER01", Set.of(), "", 5);
    private static final BuildRules.Site ORBIT = new BuildRules.Site(0, "", Set.of(), "", 6);

    @Test
    void districtKindsDecideWhatGoesWhere() {
        ConstructionType mine = type("MINE", "TER03", true, "BLD003");
        ConstructionType quarry = type("QUARRY", "TER03", true, "BLD004");
        ConstructionType plant = type("PLANT", "TER01,TER02,ORB", false, "BLD002");
        ConstructionType habitat = type("HAB", "*", false, "");
        assertNull(BuildRules.placeProblem(mine, ORE));
        assertEquals(BuildRules.NO_DEPOSIT, BuildRules.placeProblem(quarry, ORE));
        assertEquals(BuildRules.NO_DEPOSIT, BuildRules.placeProblem(mine, ORE.withDeposit("")),
                "en el mismo distrito, una ranura sin yacimiento");
        assertNull(BuildRules.placeProblem(quarry, ORE.withDeposit("BLD004")));
        mine.setAmbientResource("RES000");
        assertEquals(BuildRules.ON_DEPOSIT, BuildRules.placeProblem(mine, ORE), "del entorno: nunca en un yacimiento");
        assertNull(BuildRules.placeProblem(mine, ORE.withDeposit("")));
        assertEquals("Esto no se construye en este terreno.", BuildRules.placeProblem(mine, BARREN));
        assertNull(BuildRules.placeProblem(plant, BARREN));
        assertNull(BuildRules.placeProblem(plant, ORBIT));
        assertEquals("Esto no se construye en el distrito orbital.", BuildRules.placeProblem(mine, ORBIT));
        assertNull(BuildRules.placeProblem(habitat, ORE));
        assertEquals("Esto no se construye en el distrito orbital.", BuildRules.placeProblem(habitat, ORBIT));
    }

    @Test
    void aBuildingThatAsksForZonesNeedsOneOfThemInANaturalDistrict() {
        ConstructionType habitat = type("HAB", "*,ORB", false, "");
        habitat.setRequiredZones("ZON01,ZON02,ZON03");
        assertNull(BuildRules.placeProblem(habitat, ORE), "árida: tierra firme");
        BuildRules.Site gas = new BuildRules.Site(1, "TER01", Set.of("ZON09"), "", 5);
        assertEquals(BuildRules.NO_ZONE, BuildRules.placeProblem(habitat, gas), "atmósfera densa: sin hábitat");
        assertEquals(BuildRules.NO_ZONE, BuildRules.placeProblem(habitat, BARREN), "sin zonas");
        assertNull(BuildRules.placeProblem(habitat, ORBIT), "en el orbital no cuentan las zonas");
    }

    @Test
    void aBuildingDoesNotGoWhereOneOfItsExcludedZonesIs() {
        ConstructionType well = type("WELL", "TER03", true, "BLD003");
        well.setExcludedZones("ZON03");
        assertNull(BuildRules.placeProblem(well, ORE), "árida: sí");
        BuildRules.Site ice = new BuildRules.Site(2, "TER03", Set.of("ZON03"), "BLD003", 3);
        assertEquals(BuildRules.EXCLUDED_ZONE, BuildRules.placeProblem(well, ice));
        ConstructionType deicer = type("DEICER", "TER03", true, "BLD003");
        deicer.setRequiredZones("ZON03");
        assertNull(BuildRules.placeProblem(deicer, ice), "la variante del hielo");
        assertEquals(BuildRules.NO_ZONE, BuildRules.placeProblem(deicer, ORE));
    }

    @Test
    void theTerrainAlsoCountsAsSomethingToAskForOrToAvoid() {
        ConstructionType geothermal = type("GEO", "*", false, "BLD002");
        geothermal.setRequiredZones("ZON05,TER05");
        BuildRules.Site volcanic = new BuildRules.Site(1, "TER05", Set.of("ZON13"), "", 3);
        assertNull(BuildRules.placeProblem(geothermal, volcanic));
        assertEquals(BuildRules.NO_ZONE, BuildRules.placeProblem(geothermal, ORE));
        geothermal.setRequiredZones("");
        geothermal.setExcludedZones("TER05");
        assertEquals(BuildRules.EXCLUDED_ZONE, BuildRules.placeProblem(geothermal, volcanic));
        assertEquals(Set.of("ZON13", "TER05"), volcanic.traits());
        assertTrue(ORBIT.traits().isEmpty());
    }

    @Test
    void urbanizabilityOnlyLimitsWhereThePeopleLiveAndRule() {
        BuildRules.Site none = urban(Urbanizability.NONE);
        BuildRules.Site low = urban(Urbanizability.LOW);
        BuildRules.Site medium = urban(Urbanizability.MEDIUM);
        BuildRules.Site high = urban(Urbanizability.HIGH);
        ConstructionType housing = new ConstructionType("HOU", "Viviendas", ConstructionKind.HOUSING);
        ConstructionType habitat = new ConstructionType("HAB", "Hábitat", ConstructionKind.HABITAT);
        ConstructionType embassy = new ConstructionType("EMB", "Diplomático", ConstructionKind.DIPLOMATIC);
        ConstructionType factory = type("FAC", "*", false, "BLD007");
        for (ConstructionType t : List.of(housing, habitat, embassy)) {
            t.setDistricts("*,ORB");
            assertNull(BuildRules.placeProblem(t, high));
            assertNull(BuildRules.placeProblem(t, ORBIT), "el orbital admite a todos");
        }
        assertNull(BuildRules.placeProblem(factory, none), "la industria no la mira");
        assertEquals("Necesita un distrito de urbanizabilidad media o más (este: baja).",
                BuildRules.placeProblem(housing, low));
        assertNull(BuildRules.placeProblem(housing, medium));
        assertNull(BuildRules.placeProblem(habitat, low));
        assertEquals("Necesita un distrito de urbanizabilidad baja o más (este: nula).",
                BuildRules.placeProblem(habitat, none));
        assertEquals("Necesita un distrito de urbanizabilidad alta (este: media).",
                BuildRules.placeProblem(embassy, medium));
    }

    @Test
    void aDistrictOfficeIsUniqueInItsDistrictAndThePermanentOnesCannotBeDemolished() {
        ConstructionType office = new ConstructionType("OFF", "Gobierno", ConstructionKind.DISTRICT_OFFICE);
        office.setDistricts("*");
        assertNull(BuildRules.placeProblem(office, urban(Urbanizability.NONE)));
        assertEquals("Esto no se construye en el distrito orbital.", BuildRules.placeProblem(office, ORBIT));
        Set<ConstructionKind> present = Set.of(ConstructionKind.DISTRICT_OFFICE);
        assertEquals(BuildRules.ONE_PER_DISTRICT, BuildRules.uniqueInDistrictProblem(office, null, present));
        assertNull(BuildRules.uniqueInDistrictProblem(office, null, Set.of()));
        assertNull(BuildRules.uniqueProblem(office, null, present), "en la colonia puede haber varios");
        assertEquals(Set.of(ConstructionKind.LOCAL_GOVERNMENT, ConstructionKind.SHIPYARD, ConstructionKind.MOON_COLONY,
                ConstructionKind.SYSTEM_BASE), java.util.Arrays.stream(ConstructionKind.values())
                .filter(k -> !k.demolishable()).collect(java.util.stream.Collectors.toSet()));
        assertEquals(0, BuildRules.demolishedLevel(1));
        assertEquals(3, BuildRules.demolishedLevel(4));
    }

    @Test
    void anOpenAirBuildingNeedsAHabitableClimate() {
        ConstructionType farm = type("FARM", "*", false, "BLD006");
        farm.setOpenAir(true);
        assertNull(BuildRules.placeProblem(farm, urban(Urbanizability.HIGH)));
        assertEquals(BuildRules.NO_OPEN_AIR, BuildRules.placeProblem(farm,
                new BuildRules.Site(1, "TER01", Set.of("ZON01"), "", 7, Urbanizability.LOW, false)));
    }

    @Test
    void aSubstituteOnlyGoesWhereTheOriginalDoesNot() {
        ConstructionType farm = type("FARM", "TER01", false, "BLD006");
        BuildRules.Site plain = urban(Urbanizability.HIGH);
        BuildRules.Site mountain = new BuildRules.Site(1, "TER03", Set.of("ZON01"), "", 3);
        assertEquals("En este distrito se construye en su lugar: FARM.", BuildRules.insteadProblem(farm, plain));
        assertNull(BuildRules.insteadProblem(farm, mountain));
        assertNull(BuildRules.insteadProblem(farm, ORBIT), "el orbital no cuenta");
        assertNull(BuildRules.insteadProblem(null, plain), "no sustituye a ninguno");
        farm.setExcludedZones("ZON01");
        assertNull(BuildRules.insteadProblem(farm, plain), "sigue a lo que cambie en el original");
    }

    private static BuildRules.Site urban(Urbanizability u) {
        return new BuildRules.Site(1, "TER01", Set.of("ZON01"), "", 7, u, true);
    }

    @Test
    void zoneModifiersOfADistrictAddUpAndNeverGoBelowZero() {
        ZoneModifiers m = ZoneModifiers.of(List.of(
                new ConstructionModifier("FARM", "ZON02", ModifierEffect.PRODUCTION, -30),
                new ConstructionModifier("FARM", "ZON06", ModifierEffect.PRODUCTION, -80),
                new ConstructionModifier("FARM", "ZON02", ModifierEffect.HOUSING, 10),
                new ConstructionModifier("PLANT", "ZON06", ModifierEffect.ENERGY, 50)));
        assertEquals(0.7, m.factor("FARM", ModifierEffect.PRODUCTION, List.of("ZON02", "ZON04")), 1e-9);
        assertEquals(0.0, m.factor("FARM", ModifierEffect.PRODUCTION, List.of("ZON02", "ZON06")), 1e-9,
                "−110 % se queda en cero");
        assertEquals(1.0, m.factor("FARM", ModifierEffect.PRODUCTION, List.of()), 1e-9, "sin zonas, sin cambio");
        assertEquals(1.0, m.factor("MINE", ModifierEffect.PRODUCTION, List.of("ZON02")), 1e-9);
        assertEquals(50, m.percent("PLANT", ModifierEffect.ENERGY, Set.of("ZON06")));
    }

    @Test
    void zonesChangeTheEnergyAPlantGeneratesButNotWhatOthersConsume() {
        EnergyBalance b = EnergyBalance.of(List.of(new EnergyBalance.Source(12, 1, true, 50),
                new EnergyBalance.Source(18, 1, false, 0), new EnergyBalance.Source(-2, 1, true, 50)), 50);
        assertEquals(9 + 18, b.produced(), "12 × 150 % × 50 % del sol + 18 de la geotérmica");
        assertEquals(2, b.consumed());
    }

    @Test
    void theLocalGovernmentIsOnePerColonyButItCanBeUpgraded() {
        ConstructionType gov = new ConstructionType("GOV", "Gobierno", ConstructionKind.LOCAL_GOVERNMENT);
        gov.setMaxLevel(3);
        Set<ConstructionKind> present = Set.of(ConstructionKind.LOCAL_GOVERNMENT);
        assertEquals(BuildRules.ONE_PER_COLONY, BuildRules.uniqueProblem(gov, null, present));
        assertNull(BuildRules.uniqueProblem(gov, new BuildRules.Occupant("GOV", 1), present), "subir de nivel");
        assertNull(BuildRules.uniqueProblem(gov, null, Set.of()), "una colonia sin gobierno puede construirlo");
        assertNull(BuildRules.uniqueProblem(type("MINE", "TER03", true, "BLD003"), null,
                Set.of(ConstructionKind.PRODUCTION)), "los demás se repiten");
        assertEquals(Set.of(ConstructionKind.LOCAL_GOVERNMENT),
                BuildRules.kindsOf(List.of("GOV", "NOPE"), java.util.Map.of("GOV", gov)));
    }

    @Test
    void theShipyardIsOnePerColonyButItCanBeUpgraded() {
        ConstructionType yard = new ConstructionType("YARD", "Astillero", ConstructionKind.SHIPYARD);
        Set<ConstructionKind> present = Set.of(ConstructionKind.SHIPYARD);
        assertEquals(BuildRules.ONE_PER_COLONY, BuildRules.uniqueProblem(yard, null, present));
        assertNull(BuildRules.uniqueProblem(yard, new BuildRules.Occupant("YARD", 1), present));
    }

    @Test
    void theGovernmentEnergyDoesNotDependOnTheSun() {
        EnergyBalance b = EnergyBalance.of(List.of(new EnergyBalance.Source(12, 1, false),
                new EnergyBalance.Source(12, 1)), 50);
        assertEquals(18, b.produced(), "12 del gobierno + 12 × 50 % de la planta");
    }

    @Test
    void anOccupiedSlotOnlyUpgradesItsBuilding() {
        ConstructionType mine = type("MINE", "TER03", true, "BLD003");
        assertEquals(1, BuildRules.targetLevel(mine, null));
        assertEquals(3, BuildRules.targetLevel(mine, new BuildRules.Occupant("MINE", 2)));
        assertEquals("Ya está al nivel máximo.", BuildRules.slotProblem(mine, new BuildRules.Occupant("MINE", 3)));
        assertEquals("Esa ranura está ocupada.", BuildRules.slotProblem(mine, new BuildRules.Occupant("OTHER", 1)));
        assertEquals(3200, BuildCosts.credits(mine, 3));
        assertEquals(10800, BuildCosts.seconds(mine, 2));
    }

    @Test
    void eachLevelCostsMoreAndAsksForMoreAdvancedGoods() {
        ConstructionType mine = type("MINE", "TER03", true, "BLD003");
        assertEquals(List.of(1000L, 1800L, 3200L, 5800L, 10500L, 18900L),
                java.util.stream.IntStream.rangeClosed(1, 6).mapToObj(n -> BuildCosts.credits(mine, n)).toList());
        assertEquals(java.util.Map.of(BuildCosts.METAL, 10), BuildCosts.goods(mine, 1));
        assertEquals(java.util.Map.of(BuildCosts.STEEL, 11, BuildCosts.METAL_PLATES, 7), BuildCosts.goods(mine, 2));
        assertEquals(BuildCosts.goodsMix(5), BuildCosts.goodsMix(9), "por encima del 5, las mismas mercancías");
        for (int n = 1; n <= 6; n++) {
            assertEquals(1, BuildCosts.goodsMix(n).stream().mapToDouble(BuildCosts.Share::fraction).sum(), 1e-9);
        }
    }

    @Test
    void upkeepIsAutomaticUnlessItsSheetSaysOtherwise() {
        ConstructionType mine = type("MINE", "TER03", true, "BLD003");
        assertEquals(2, BuildCosts.upkeepPerLevel(mine), 1e-9);
        mine.setUpkeep(0.0);
        assertEquals(0, BuildCosts.upkeepPerLevel(mine), 1e-9);
        ConstructionType gov = new ConstructionType("GOV", "Gobierno", ConstructionKind.LOCAL_GOVERNMENT);
        gov.setCostCredits(4000);
        assertEquals(0, BuildCosts.upkeepPerLevel(gov), 1e-9);
    }

    @Test
    void theGovernmentLimitsTheLevelOfTheRest() {
        ConstructionType mine = type("MINE", "TER03", true, "BLD003");
        ConstructionType gov = new ConstructionType("GOV", "Gobierno", ConstructionKind.LOCAL_GOVERNMENT);
        assertNull(BuildRules.governmentProblem(mine, 1, 0), "sin gobierno, el nivel 1");
        assertNull(BuildRules.governmentProblem(mine, 2, 2));
        assertTrue(BuildRules.governmentProblem(mine, 3, 2).contains("nivel 2"));
        assertNull(BuildRules.governmentProblem(gov, 5, 1), "a sí mismo no se limita");
    }

    @Test
    void theSpecializationOnlyHelpsItsRecipe() {
        assertEquals(1.3, SpecializationRules.factor("REC001", "REC001", 3), 1e-9);
        assertEquals(1.4, SpecializationRules.factor("REC001", "REC001", 4), 1e-9);
        assertEquals(1.5, SpecializationRules.factor("REC001", "REC001", 8), 1e-9);
        assertEquals(1, SpecializationRules.factor("REC001", "REC002", 5), 1e-9);
        assertEquals(1, SpecializationRules.factor("REC001", "REC001", 2), 1e-9);
        assertFalse(SpecializationRules.available(type("MINE", "TER03", true, "BLD003"), 3), "la extracción no");
        assertFalse(SpecializationRules.available(type("FAB", "TER01", false, "BLD014"), 1), "una sola receta no");
    }

    @Test
    void energyIsGeneratedWithTheSolarFactorAndConsumedByTheRest() {
        EnergyBalance b = EnergyBalance.of(List.of(new EnergyBalance.Source(12, 2), new EnergyBalance.Source(-2, 3),
                new EnergyBalance.Source(-4, 1)), 150);
        assertEquals(36, b.produced());
        assertEquals(10, b.consumed());
        assertEquals(26, b.net());
        assertEquals(1.0, b.coverage());
        assertEquals(0.5, EnergyBalance.of(List.of(new EnergyBalance.Source(10, 1),
                new EnergyBalance.Source(-20, 1)), 100).coverage());
    }

    @Test
    void siteSlots() {
        assertTrue(ORE.hasSlot(3));
        assertFalse(ORE.hasSlot(4));
        assertFalse(ORE.hasSlot(0));
        assertTrue(ORBIT.hasSlot(6));
        assertTrue(ORBIT.orbital());
    }
}