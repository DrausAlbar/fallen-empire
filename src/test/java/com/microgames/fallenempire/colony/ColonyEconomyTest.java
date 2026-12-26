package com.microgames.fallenempire.colony;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import java.util.Random;

import org.junit.jupiter.api.Test;

import com.microgames.fallenempire.colony.catalog.ConstructionKind;
import com.microgames.fallenempire.colony.catalog.ConstructionModifier;
import com.microgames.fallenempire.colony.catalog.ConstructionModifierRepository;
import com.microgames.fallenempire.colony.catalog.ConstructionTypeRepository;
import com.microgames.fallenempire.colony.catalog.ModifierEffect;
import com.microgames.fallenempire.map.PlanetDistrict;
import com.microgames.fallenempire.colony.catalog.ConstructionType;
import com.microgames.fallenempire.colony.rules.BuildRules;
import com.microgames.fallenempire.colony.rules.ColonyLayout;
import com.microgames.fallenempire.colony.rules.DistrictBonus;
import com.microgames.fallenempire.colony.rules.PopulationRules;
import com.microgames.fallenempire.colony.rules.ProductionRules;
import com.microgames.fallenempire.colony.rules.Shares;
import com.microgames.fallenempire.colony.rules.StabilityRules;
import com.microgames.fallenempire.colony.rules.Workforce;
import com.microgames.fallenempire.economy.catalog.NeedTier;
import com.microgames.fallenempire.game.engine.PulseContext;
import com.microgames.fallenempire.game.entities.GamePlayer;
import com.microgames.fallenempire.game.rules.ColonyRules;
import com.microgames.fallenempire.map.DistrictSource;

/** Población y producción en el pulso: colonia natal, extracción, lotes con ingredientes, necesidades e impuestos. */
class ColonyEconomyTest {

    private static final String HEMATITE = "RES002";
    private static final String MINE = "CON07";
    private static final String FARM = "CON10";

    private final ColonyFixture f = new ColonyFixture(2);
    private final Colony home = f.homeColony(100);
    private final Empire empire = f.empires.rows().get(0);

    ColonyEconomyTest() {
        f.starter.founded(f.game, empire, 0);
    }

    private PulseContext pulse() {
        return new PulseContext(f.game, 1, 600, new Random(1));
    }

    private ColonyBuilding build(int position, int slot, String type, int level) {
        return f.buildings.repository(ColonyBuildingRepository.class)
                .save(new ColonyBuilding(home, position, slot, type, level));
    }

    @Test
    void theHomeColonyStartsWithPeopleAndSupplies() {
        assertEquals(PopulationRules.START_POPULATION, home.getPopulation());
        assertEquals(200.0, f.warehouse.amount(home, "RES000"));
        assertEquals(200.0, f.warehouse.amount(home, "RES027"));
        assertEquals(PopulationRules.START_METAL, f.warehouse.amount(home, "RES063"));
        ColonyEconomy.Status s = f.economy.status(home, f.economy.catalog());
        ConstructionType government = government();
        assertEquals(government.getEnergy(), s.energy().produced(), "solo el centro de gobierno, sin depender del sol");
        assertEquals(15, s.workforce().groups());
        assertEquals(s.workforce().totalSpaces(), s.workforce().workers(), "hay grupos para los extractores");
        assertTrue(s.workforce().idle() > 0, "y quedan grupos sin trabajo");
        assertEquals(government.getCreditsPerLevel(), s.credits(), 1e-9);
    }

    @Test
    void theHomeColonyStartsWithItsGovernmentAndItsFarms() {
        List<ColonyBuilding> built = f.buildings.rows().stream().filter(b -> b.getColony() == home).toList();
        assertTrue(built.stream().anyMatch(b -> b.getPosition() == ColonyLayout.ORBITAL_POSITION
                && b.getTypeCode().equals(government().getCode()) && b.getLevel() == 1));
        List<Integer> withDeposit = f.sources.rows().stream()
                .filter(src -> src.getDistrict().getPlanet() == home.getPlanet())
                .map(src -> src.getDistrict().getPosition()).distinct().toList();
        assertFalse(withDeposit.isEmpty());
        List<ColonyBuilding> farms = built.stream().filter(b -> b.getTypeCode().equals(FARM)).toList();
        assertEquals(ColonyStart.HOME_FARMS, farms.size());
        assertTrue(farms.stream().noneMatch(b -> withDeposit.contains(b.getPosition())), "no necesitan yacimiento");
        assertTrue(f.economy.status(home, f.economy.catalog()).energy().coverage() >= 1,
                "la natal empieza sin déficit de energía");
    }

    @Test
    void aSecondGovernmentIsRefusedButItCanBeUpgraded() {
        ConstructionType government = government();
        long credits = empire.getCredits();
        empire.setCredits(1_000_000);
        f.supply(home);
        GamePlayer owner = home.getOwner();
        assertEquals(List.of(BuildRules.ONE_PER_COLONY), f.orders.order(f.game, owner, home,
                ColonyLayout.ORBITAL_POSITION, 3, government.getCode(), 0));
        assertEquals(List.of(), f.orders.order(f.game, owner, home, ColonyLayout.ORBITAL_POSITION, 1,
                government.getCode(), 0));
        empire.setCredits(credits);
    }

    private ConstructionType government() {
        return f.types.rows().stream().filter(t -> t.getKind() == ConstructionKind.LOCAL_GOVERNMENT).findFirst()
                .orElseThrow();
    }

    @Test
    void aMineExtractsItsSourceByRichness() {
        int ore = f.positionWithSource(home, HEMATITE);
        assertTrue(f.buildings.rows().stream().anyMatch(b -> b.getColony() == home && b.getPosition() == ore
                && b.getTypeCode().equals(MINE)), "la natal nace con su mina");
        DistrictSource source = f.sources.rows().stream().filter(s -> s.getDistrict().getPlanet() == home.getPlanet()
                && s.getDistrict().getPosition() == ore).findFirst().orElseThrow();
        f.production.run(pulse());
        double rate = ProductionRules.rate(1, 1, StabilityRules.production(StabilityRules.START), 1);
        assertEquals(ProductionRules.extraction(10, source.getYieldPercent(), rate),
                f.warehouse.amount(home, HEMATITE), 1e-9);
    }

    @Test
    void theHomeStartsWithOneExtractorPerResourceOnItsDeposit() {
        List<ColonyBuilding> mine = f.buildings.rows().stream().filter(b -> b.getColony() == home
                && b.getPosition() != ColonyLayout.ORBITAL_POSITION).toList();
        List<ColonyBuilding> extractors = mine.stream().filter(b -> !b.getTypeCode().equals(FARM)).toList();
        List<String> resources = extractors.stream()
                .map(b -> f.sites.deposit(home, b.getPosition(), b.getSlot()).orElseThrow().getResourceCode()).toList();
        assertEquals(List.of("RES000", "RES002", "RES004", "RES005", "RES007"), resources.stream().sorted().toList());
        assertEquals(2, mine.size() - extractors.size(), "y dos granjas");
        assertTrue(mine.stream().filter(b -> b.getTypeCode().equals(FARM))
                .allMatch(b -> f.sites.deposit(home, b.getPosition(), b.getSlot()).isEmpty()), "sin tapar yacimientos");
    }

    private static final String OFFICE =
            com.microgames.fallenempire.colony.catalog.seed.ConstructionCatalogBaseline.DISTRICT_OFFICE_CODE;

    @Test
    void theDistrictOfficeRaisesTheProductionOfItsDistrictOnly() {
        int ore = f.positionWithSource(home, HEMATITE);
        f.types.rows().stream().filter(t -> t.getCode().equals(OFFICE)).forEach(t -> t.setEnergy(0)); // solo el bono
        var catalog = f.economy.catalog();
        var rates = f.output.extractionRates();
        Map<Long, Double> before = extracted(f.output.plan(home, catalog, rates));
        ColonyBuilding office = build(ore, 4, OFFICE, 1); // +10 % a nivel 1
        Map<Long, Double> after = extracted(f.output.plan(home, catalog, rates));
        assertEquals(Map.of(ore, new DistrictBonus(10, null)),
                DistrictBonuses.of(f.buildings.rows(), catalog.types()).byPosition());
        f.buildings.rows().stream().filter(b -> before.containsKey(b.getId())).forEach(b ->
                assertEquals(before.get(b.getId()) * (b.getPosition() == office.getPosition() ? 1.1 : 1),
                        after.get(b.getId()), 1e-9, b.getTypeCode() + " en " + b.getPosition()));
    }

    @Test
    void theSpecializationOfTheDistrictAddsToItsBuildings() {
        int ore = f.positionWithSource(home, HEMATITE);
        f.types.rows().stream().filter(t -> t.getCode().equals(OFFICE)).forEach(t -> t.setEnergy(0));
        var catalog = f.economy.catalog();
        var rates = f.output.extractionRates();
        ColonyBuilding office = build(ore, 4, OFFICE, 3);
        Map<Long, Double> general = extracted(f.output.plan(home, catalog, rates));
        office.setSpecialization("EXTRACTION");
        Map<Long, Double> mining = extracted(f.output.plan(home, catalog, rates));
        f.buildings.rows().stream().filter(b -> general.containsKey(b.getId())).forEach(b ->
                assertEquals(general.get(b.getId()) * (b.getPosition() == ore ? 1.3 / 1.2 : 1), mining.get(b.getId()), 1e-9));
        office.setSpecialization("FARMING");
        assertEquals(general, extracted(f.output.plan(home, catalog, rates)), "los extractores, solo lo general");
    }

    @Test
    void aResidentialDistrictHousesMoreAndAnEnergyOneGivesMorePower() {
        ColonyBuilding homes = build(1, 3, "CON01", 1);
        ColonyBuilding solar = build(1, 4, "CON06", 1);
        ColonyBuilding office = build(1, 5, OFFICE, 3);
        ColonyEconomy.Status before = f.economy.status(home, f.economy.catalog());
        office.setSpecialization("HOUSING");
        ColonyEconomy.Status residential = f.economy.status(home, f.economy.catalog());
        assertEquals(before.buildings().get(homes.getId()).housing() * 1.1,
                residential.buildings().get(homes.getId()).housing(), 1e-9);
        assertTrue(residential.capacity() > before.capacity());
        assertEquals(before.energy(), residential.energy());
        office.setSpecialization("ENERGY");
        home.setPopulation(100_000); // con trabajadores de sobra
        int solarPercent = home.getPlanet().getSystem().getSolarEnergyPercent();
        assertEquals(12 * 110 / 100 * solarPercent / 100,
                f.economy.status(home, f.economy.catalog()).buildings().get(solar.getId()).energy());
    }

    private static Map<Long, Double> extracted(List<ColonyOutput.Work> plan) {
        return plan.stream().filter(w -> !w.extracted().isEmpty()).collect(java.util.stream.Collectors.toMap(
                w -> w.building().getId(), w -> w.extracted().values().iterator().next()));
    }

    @Test
    void aFarmSharesItsWorkAmongCropsAndLivestockWithoutADeposit() {
        List<ColonyBuilding> farms = f.buildings.rows().stream().filter(b -> b.getTypeCode().equals(FARM)).toList();
        ColonyBuilding fertile = farms.get(0);
        farms.stream().skip(1).toList().forEach(f.buildings.repository(ColonyBuildingRepository.class)::delete);
        fertile.setAllocation("RES014=100");
        List<ColonyEconomy.Line> lines = f.economy.catalog().lines("BLD006");
        assertEquals(List.of("RES013", "RES014", "RES015"), lines.stream().map(ColonyEconomy.Line::code).toList());
        assertTrue(lines.stream().allMatch(l -> l.ingredients().isEmpty()));
        double vegetable = f.warehouse.amount(home, "RES013");
        f.production.run(pulse());
        // 10 por nivel y turno × estabilidad 0,8 × 1,2 del suelo fértil = 9,6: nueve lotes, y el resto sigue en marcha
        assertEquals(9, f.warehouse.amount(home, "RES014"), 1e-9);
        assertEquals(vegetable, f.warehouse.amount(home, "RES013"), 1e-9, "todo su trabajo va al ganado");
    }

    @Test
    void theZonesOfTheDistrictChangeWhatAMineExtractsAndItsCoproduct() {
        int ore = f.positionWithSource(home, HEMATITE);
        PlanetDistrict district = f.districts.rows().stream().filter(d -> d.getPlanet() == home.getPlanet()
                && d.getPosition() == ore).findFirst().orElseThrow();
        String zone = district.zoneCodes().get(0);
        f.modifiers.repository(ConstructionModifierRepository.class)
                .save(new ConstructionModifier(MINE, zone, ModifierEffect.PRODUCTION, 50));
        ConstructionTypeRepository types = f.types.repository(ConstructionTypeRepository.class);
        ConstructionType mine = types.findByCode(MINE).orElseThrow();
        mine.setExtractionCoproduct("RES010");
        mine.setExtractionCoproductRatio(0.5);
        types.save(mine);
        DistrictSource source = f.sources.rows().stream().filter(s -> s.getDistrict() == district).findFirst()
                .orElseThrow();
        ColonyBuildingRepository built = f.buildings.repository(ColonyBuildingRepository.class);
        f.buildings.rows().stream().filter(b -> b.getTypeCode().equals(MINE) && b.getPosition() != ore)
                .forEach(built::delete); // solo la mina de hematita
        double helium = f.warehouse.amount(home, "RES010");
        f.production.run(pulse());
        double rate = ProductionRules.rate(1, 1, StabilityRules.production(StabilityRules.START), 1) * 1.5;
        double ore1 = ProductionRules.extraction(10, source.getYieldPercent(), rate);
        assertEquals(ore1, f.warehouse.amount(home, HEMATITE), 1e-9, "+50 % por la zona");
        assertEquals(helium + ore1 * 0.5, f.warehouse.amount(home, "RES010"), 1e-9, "helio por cada unidad extraída");
    }

    @Test
    void zoneModifiersChangeHousingButNotTheOrbital() {
        PlanetDistrict habitable = f.districts.rows().stream().filter(d -> d.getPlanet() == home.getPlanet()
                && d.getKindCode().equals("TER01") && !d.zoneCodes().isEmpty()).findFirst().orElseThrow();
        build(habitable.getPosition(), 3, "CON01", 1);
        ColonyEconomy.Status before = f.economy.status(home, f.economy.catalog());
        ConstructionModifierRepository modifiers = f.modifiers.repository(ConstructionModifierRepository.class);
        modifiers.save(new ConstructionModifier("CON01", habitable.zoneCodes().get(0), ModifierEffect.HOUSING, -50));
        modifiers.save(new ConstructionModifier(government().getCode(), habitable.zoneCodes().get(0),
                ModifierEffect.ENERGY, 100));
        ColonyEconomy.Status after = f.economy.status(home, f.economy.catalog());
        assertTrue(after.capacity() < before.capacity(), "las viviendas alojan menos en esa zona");
        assertEquals(before.energy().produced(), after.energy().produced(), "el orbital no tiene zonas");
    }

    @Test
    void aBatchWaitsForItsIngredients() {
        // Sin los extractores de partida (sacarían ingredientes en el mismo pulso): solo el centro de gobierno.
        ColonyBuildingRepository repo = f.buildings.repository(ColonyBuildingRepository.class);
        f.buildings.rows().stream().filter(b -> b.getColony() == home && b.getPosition() != ColonyLayout.ORBITAL_POSITION)
                .toList().forEach(repo::delete);
        // La planta alimentaria (CON15) en un distrito habitable; su receta de alimentos procesados.
        int habitable = f.districts.rows().stream().filter(d -> d.getPlanet() == home.getPlanet()
                && d.getKindCode().equals("TER01")).findFirst().orElseThrow().getPosition();
        ColonyBuilding plant = build(habitable, 3, "CON15", 5);
        ColonyEconomy.Line line = f.economy.catalog().lines("BLD011").get(0);
        plant.setAllocation(line.code() + "=100");
        double before = f.warehouse.amount(home, line.productCode());
        f.production.run(pulse());
        boolean missing = line.ingredients().stream().anyMatch(i -> i.stored() && f.warehouse.amount(home, i.code()) < i.quantity());
        if (missing) {
            assertEquals(before, f.warehouse.amount(home, line.productCode()), 1e-9, "sin ingredientes no sale nada");
            assertEquals(1.0, Shares.parse(plant.getProgress()).get(line.code()), 1e-9, "el lote espera terminado");
        }
        line.ingredients().stream().filter(ColonyEconomy.Ingredient::stored)
                .forEach(i -> f.put(home, i.code(), i.quantity() * 3));
        f.production.run(pulse());
        assertTrue(f.warehouse.amount(home, line.productCode()) > before, "con ingredientes sale el lote");
    }

    @Test
    void aBatchAlsoGivesItsCoproducts() {
        // Refinería metalúrgica con toda su producción en el aluminio (REC002), que da además hematita.
        ColonyBuildingRepository repo = f.buildings.repository(ColonyBuildingRepository.class);
        f.buildings.rows().stream().filter(b -> b.getColony() == home && b.getPosition() != ColonyLayout.ORBITAL_POSITION)
                .toList().forEach(repo::delete);
        int habitable = f.districts.rows().stream().filter(d -> d.getPlanet() == home.getPlanet()
                && d.getKindCode().equals("TER01")).findFirst().orElseThrow().getPosition();
        ColonyBuilding refinery = build(habitable, 1, "CON11", 5);
        ColonyEconomy.Line aluminium = f.economy.catalog().lines("BLD007").stream()
                .filter(l -> l.code().equals("REC002")).findFirst().orElseThrow();
        assertEquals(1, aluminium.coproducts().size());
        ColonyEconomy.Ingredient ore = aluminium.coproducts().get(0);
        refinery.setAllocation("REC002=100");
        f.put(home, "RES003", 50);
        for (int i = 0; i < 20 && f.warehouse.amount(home, aluminium.productCode()) == 0; i++) {
            f.production.run(pulse());
        }
        double made = f.warehouse.amount(home, aluminium.productCode());
        assertTrue(made > 0, "sale aluminio");
        assertEquals(made / aluminium.outputQuantity() * ore.quantity(), f.warehouse.amount(home, ore.code()), 1e-9,
                "y con cada lote, su hematita");
    }

    @Test
    void aSpecializedRefineryMakesMoreOfItsRecipe() {
        ColonyBuildingRepository repo = f.buildings.repository(ColonyBuildingRepository.class);
        List.copyOf(f.buildings.rows()).forEach(repo::delete);
        home.setPopulation(100_000);
        build(ColonyLayout.ORBITAL_POSITION, 1, government().getCode(), 5);
        ColonyBuilding refinery = build(1, 1, "CON11", 4);
        refinery.setAllocation("REC001=100");
        f.put(home, "RES063", 1000);
        double metal = f.warehouse.amount(home, "RES063");
        f.put(home, "RES012", 1000);
        double start = f.warehouse.amount(home, "RES016");
        f.production.run(pulse());
        double normal = f.warehouse.amount(home, "RES016") - start;
        assertEquals(16, normal, 1e-9, "5 por nivel y pulso × nivel 4 × estabilidad 0,8");
        refinery.setSpecialization("REC001");
        refinery.setProgress("");
        f.production.run(pulse());
        assertEquals(22, f.warehouse.amount(home, "RES016") - start - normal, 1e-9, "+40 % a nivel 4: 22,4 lotes");
        assertEquals(metal - 38, f.warehouse.amount(home, "RES063"), 1e-9, "y gasta más metal");
    }

    @Test
    void upkeepCanLeaveTheEmpireInDebtWithAnAlert() {
        empire.setCredits(0);
        List.copyOf(f.buildings.rows()).forEach(f.buildings.repository(ColonyBuildingRepository.class)::delete);
        for (int slot = 1; slot <= 5; slot++) {
            build(1, slot, "CON19", 5);
        }
        f.population.run(pulse());
        assertTrue(empire.getCredits() < 0);
        assertEquals(1, f.logs.rows().stream().filter(l -> l.getTitle().equals("Créditos en negativo")).count());
        f.population.run(pulse());
        assertEquals(1, f.logs.rows().stream().filter(l -> l.getTitle().equals("Créditos en negativo")).count(),
                "solo al entrar en números rojos");
    }

    @Test
    void peopleEatGrowAndPayTaxes() {
        double pop = home.getPopulation();
        f.population.run(pulse());
        assertEquals(1.0, home.getBasicMet());
        assertEquals(0.0, home.getComfortMet(), "no hay bienes de confort");
        assertTrue(home.getPopulation() > pop);
        assertEquals(200 - PopulationRules.demand(pop, 0.4, NeedTier.BASIC), f.warehouse.amount(home, "RES000"), 1e-9);
        double upkeep = f.economy.status(home, f.economy.catalog()).upkeep();
        assertTrue(upkeep > 0 && upkeep < government().getCreditsPerLevel(), "los extractores de partida se pagan solos");
        double income = PopulationRules.taxes(pop, 0) + government().getCreditsPerLevel() - upkeep;
        assertEquals(ColonyRules.STANDARD_STARTING_CREDITS + (long) Math.floor(income), empire.getCredits());
        assertEquals(income - Math.floor(income), empire.getCreditFraction(), 1e-9, "la fracción espera al siguiente pulso");
    }

    @Test
    void theDesalinationPlantDrawsWaterWithoutADeposit() {
        ConstructionType type = f.types.rows().stream().filter(t -> t.getCode().equals("CON31")).findFirst()
                .orElseThrow();
        ColonyBuilding plant = build(1, 1, "CON31", 1);
        assertTrue(f.sites.deposit(home, 1, 1).isEmpty());
        assertEquals(List.of("RES000"), f.sites.extractedCodes(home, plant, type));
        assertEquals(100, f.sites.extraction(home, plant, type).orElseThrow().yieldPercent(), "como un yacimiento normal");
        assertTrue(f.output.plan(home, f.economy.catalog(), f.output.extractionRates()).stream()
                .filter(w -> w.building() == plant).findFirst().orElseThrow().extracted().get("RES000") > 0);
    }

    @Test
    void aBuildingWithoutWorkersDoesNotProduceNorGiveEnergy() {
        ColonyBuilding mine = f.buildings.rows().stream().filter(b -> b.getColony() == home
                && b.getTypeCode().equals(MINE)).findFirst().orElseThrow();
        ColonyBuilding plant = build(1, 1, "CON06", 2);
        ColonyEconomy.Status full = f.economy.status(home, f.economy.catalog());
        assertEquals(4, full.workforce().assignedTo(plant.getId()), "2 espacios por nivel");
        mine.setWantedWorkers(0);
        plant.setWantedWorkers(2);
        ColonyEconomy.Status half = f.economy.status(home, f.economy.catalog());
        int government = government().getEnergy();
        assertEquals((full.energy().produced() - government) / 2, half.energy().produced() - government,
                "media plantilla, media energía");
        assertTrue(f.output.plan(home, f.economy.catalog(), f.output.extractionRates()).stream()
                .noneMatch(w -> w.building() == mine), "sin trabajadores no extrae");
    }

    @Test
    void thePlayerFixesTheWorkersOfItsBuildings() {
        ColonyBuilding plant = build(1, 1, "CON06", 1);
        ColonyBuilding refinery = build(1, 2, "CON11", 5);
        WorkforceService service = new WorkforceService(f.players.repository(
                com.microgames.fallenempire.game.repository.GamePlayerRepository.class),
                f.buildings.repository(ColonyBuildingRepository.class), f.economy);
        long game = f.game.getId();
        home.setPopulation(327);
        assertEquals(List.of(), service.assign(game, 100, home.getId(), refinery.getId(), 3));
        assertEquals(3, f.economy.status(home, f.economy.catalog()).workforce().assignedTo(refinery.getId()));
        assertEquals(List.of(Workforce.NO_GROUPS_LEFT), service.assign(game, 100, home.getId(), plant.getId(), 1));
        assertEquals(1, service.assign(game, 100, home.getId(), refinery.getId(), 11).size(), "10 espacios");
        assertEquals(1, service.assign(game, 999, home.getId(), refinery.getId(), 1).size(), "no es suyo");
        assertEquals(List.of(), service.assign(game, 100, home.getId(), refinery.getId(), null));
        assertEquals(2, f.economy.status(home, f.economy.catalog()).workforce().assignedTo(plant.getId()),
                "en automático, la planta se llena antes");
    }

    @Test
    void thePlayerPutsGroupsOnEachRecipeUpToTheSpacesOfTheBuilding() {
        ColonyBuilding refinery = build(1, 2, "CON11", 2);
        WorkforceService service = new WorkforceService(f.players.repository(
                com.microgames.fallenempire.game.repository.GamePlayerRepository.class),
                f.buildings.repository(ColonyBuildingRepository.class), f.economy);
        long game = f.game.getId();
        home.setPopulation(5000);
        assertEquals(4, crews(refinery).values().stream().mapToInt(Integer::intValue).sum(), "solos, los llenan todos");
        assertEquals(List.of(), service.assignRecipes(game, 100, home.getId(), refinery.getId(),
                Map.of("REC001", 1, "REC003", 2)));
        assertEquals(1, crews(refinery).get("REC001"));
        assertEquals(2, crews(refinery).get("REC003"));
        assertEquals(3, refinery.getWantedWorkers());
        assertEquals(1, service.assignRecipes(game, 100, home.getId(), refinery.getId(),
                Map.of("REC001", 3, "REC003", 2)).size(), "4 espacios en total");
        assertEquals(1, service.assignRecipes(game, 100, home.getId(), refinery.getId(),
                Map.of("REC001", -1, "REC003", 2)).size());
        assertEquals(1, service.assignRecipes(game, 100, home.getId(), refinery.getId(), Map.of("REC999", 1)).size(),
                "no es de ese edificio");
        assertEquals(List.of(WorkforceService.NOT_YOURS), service.assignRecipes(game, 999, home.getId(),
                refinery.getId(), Map.of("REC001", 1)));
        assertEquals(3, refinery.getWantedWorkers(), "lo rechazado no cambia nada");
        assertEquals(List.of(), service.assign(game, 100, home.getId(), refinery.getId(), null));
        assertEquals("", refinery.getAllocation(), "en automático se olvida lo puesto a mano");
    }

    @Test
    void automaticFarmsGrowDifferentThings() {
        home.setPopulation(5000);
        var byRecipe = f.buildings.rows().stream().filter(b -> b.getTypeCode().equals(FARM)).map(this::crews).toList();
        assertEquals(2, byRecipe.size());
        assertFalse(byRecipe.get(0).equals(byRecipe.get(1)), "cada granja, lo que falta");
    }

    private Map<String, Integer> crews(ColonyBuilding b) {
        ColonyEconomy.Catalog catalog = f.economy.catalog();
        return f.crews.of(home, catalog, f.economy.status(home, catalog).workforce()).get(b.getId());
    }

    @Test
    void oldColoniesMoveToTheScaleOfGroupsOnlyOnce() throws ReflectiveOperationException {
        java.lang.reflect.Field scale = Colony.class.getDeclaredField("populationScale");
        scale.setAccessible(true);
        scale.set(home, 1);
        home.setPopulation(300);
        PopulationScaleSeeder.ensure(f.colonies.repository(ColonyRepository.class));
        PopulationScaleSeeder.ensure(f.colonies.repository(ColonyRepository.class));
        assertEquals(1500, home.getPopulation(), 1e-9);
    }

    @Test
    void withoutBasicsStabilityFallsAndThenPeopleLeaveButTheColonySurvives() {
        f.warehouse.takeUpTo(home, "RES000", 1e9);
        f.warehouse.takeUpTo(home, "RES027", 1e9);
        double pop = home.getPopulation();
        f.population.run(pulse());
        assertEquals(0.0, home.getBasicMet());
        assertEquals(StabilityRules.START - StabilityRules.FALL_PER_PULSE, home.getStability(), 1e-9);
        assertEquals(pop, home.getPopulation(), 1e-9, "un corte breve no echa a nadie");
        home.setStability(0);
        f.population.run(pulse());
        assertEquals(pop * (1 - StabilityRules.LEAVING_PER_PULSE), home.getPopulation(), 1e-9,
                "con la estabilidad por los suelos, se marchan");
        home.setPopulation(PopulationRules.MIN_POPULATION + 1);
        f.population.run(pulse());
        assertEquals(PopulationRules.MIN_POPULATION, home.getPopulation(), 1e-9, "nunca menos de 5 grupos");
    }

    @Test
    void comfortAndLuxuryRaiseStabilityAndWithItProduction() {
        for (ColonyEconomy.Need n : f.economy.catalog().needs()) {
            f.put(home, n.code(), 1000);
        }
        double before = f.economy.status(home, f.economy.catalog()).productionFactor();
        f.population.run(pulse());
        assertEquals(1.0, home.getComfortMet(), 1e-9);
        assertEquals(1.0, home.getLuxuryMet(), 1e-9);
        assertEquals(StabilityRules.START + StabilityRules.RISE_PER_PULSE, home.getStability(), 1e-9);
        assertTrue(f.economy.status(home, f.economy.catalog()).productionFactor() > before);
    }

    @Test
    void sharesAreNormalisedAndDefaultToEqualParts() {
        assertEquals(Map.of("A", 0.5, "B", 0.5), Shares.fractions("", List.of("A", "B")));
        assertEquals(Map.of("A", 0.75, "B", 0.25), Shares.fractions("A=60;B=20;X=99", List.of("A", "B")));
        assertEquals("A=0.25;B=1", Shares.format(new java.util.LinkedHashMap<>(Map.of("A", 0.25))) + ";B=1");
        assertEquals(0.5, ProductionRules.advance(0, 1, 1, 2));
    }
}
