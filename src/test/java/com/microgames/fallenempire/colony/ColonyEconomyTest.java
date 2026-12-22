package com.microgames.fallenempire.colony;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import java.util.Random;

import org.junit.jupiter.api.Test;

import com.microgames.fallenempire.colony.rules.ColonyLayout;
import com.microgames.fallenempire.colony.rules.PopulationRules;
import com.microgames.fallenempire.colony.rules.ProductionRules;
import com.microgames.fallenempire.colony.rules.Shares;
import com.microgames.fallenempire.game.engine.PulseContext;
import com.microgames.fallenempire.game.rules.ColonyRules;
import com.microgames.fallenempire.map.DistrictSource;

/** Población y producción en el pulso: colonia natal, extracción, lotes con ingredientes, necesidades e impuestos. */
class ColonyEconomyTest {

    private static final String HEMATITE = "RES002";
    private static final String MINE = "CON07";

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
        ColonyEconomy.Status s = f.economy.status(home, f.economy.catalog());
        assertEquals(ColonyLayout.ORBITAL_ENERGY * home.getPlanet().getSystem().getSolarEnergyPercent() / 100,
                s.energy().produced());
        assertEquals(1.0, s.staffing(), "sin edificios no hay puestos");
    }

    @Test
    void aMineExtractsItsSourceByRichness() {
        int ore = f.positionWithSource(home, HEMATITE);
        build(ore, 1, MINE, 1);
        DistrictSource source = f.sources.rows().stream().filter(s -> s.getDistrict().getPlanet() == home.getPlanet()
                && s.getDistrict().getPosition() == ore).findFirst().orElseThrow();
        f.production.run(pulse());
        double rate = ProductionRules.rate(1, 1, PopulationRules.stability(0), 1);
        assertEquals(ProductionRules.extraction(10, source.getYieldPercent(), rate),
                f.warehouse.amount(home, HEMATITE), 1e-9);
    }

    @Test
    void aBatchWaitsForItsIngredients() {
        // La planta alimentaria (CON15) en un distrito habitable; su receta de alimentos procesados.
        int habitable = f.districts.rows().stream().filter(d -> d.getPlanet() == home.getPlanet()
                && d.kindCodes().contains("DIS01")).findFirst().orElseThrow().getPosition();
        ColonyBuilding plant = build(habitable, 1, "CON15", 5);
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
                .forEach(i -> f.warehouse.add(home, i.code(), i.quantity() * 3));
        f.production.run(pulse());
        assertTrue(f.warehouse.amount(home, line.productCode()) > before, "con ingredientes sale el lote");
    }

    @Test
    void peopleEatGrowAndPayTaxes() {
        double pop = home.getPopulation();
        f.population.run(pulse());
        assertEquals(1.0, home.getBasicMet());
        assertEquals(0.0, home.getComfortMet(), "no hay bienes de confort");
        assertTrue(home.getPopulation() > pop);
        assertEquals(200 - PopulationRules.demand(pop, 2), f.warehouse.amount(home, "RES000"), 1e-9);
        double taxes = PopulationRules.taxes(pop, 0);
        assertEquals(ColonyRules.STANDARD_STARTING_CREDITS + (long) Math.floor(taxes), empire.getCredits());
        assertEquals(taxes - Math.floor(taxes), empire.getCreditFraction(), 1e-9, "la fracción espera al siguiente pulso");
    }

    @Test
    void withoutBasicsThePopulationShrinks() {
        f.warehouse.takeUpTo(home, "RES000", 1e9);
        f.warehouse.takeUpTo(home, "RES027", 1e9);
        double pop = home.getPopulation();
        f.population.run(pulse());
        assertEquals(0.0, home.getBasicMet());
        assertTrue(home.getPopulation() < pop);
    }

    @Test
    void sharesAreNormalisedAndDefaultToEqualParts() {
        assertEquals(Map.of("A", 0.5, "B", 0.5), Shares.fractions("", List.of("A", "B")));
        assertEquals(Map.of("A", 0.75, "B", 0.25), Shares.fractions("A=60;B=20;X=99", List.of("A", "B")));
        assertEquals("A=0.25;B=1", Shares.format(new java.util.LinkedHashMap<>(Map.of("A", 0.25))) + ";B=1");
        assertEquals(0.5, ProductionRules.advance(0, 1, 1, 2));
    }
}
