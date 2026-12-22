package com.microgames.fallenempire.colony.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;

import com.microgames.fallenempire.colony.catalog.ConstructionKind;
import com.microgames.fallenempire.colony.catalog.ConstructionType;

/** Reglas puras de las colonias: dónde va cada construcción, niveles, energía y almacén. */
class ColonyRulesPureTest {

    private static ConstructionType type(String code, String districts, boolean extraction, String building) {
        ConstructionType t = new ConstructionType(code, code, ConstructionKind.PRODUCTION);
        t.setDistricts(districts);
        t.setExtraction(extraction);
        t.setProductionBuilding(building);
        t.setMaxLevel(3);
        t.setCostCredits(100);
        t.setBuildSeconds(7200);
        return t;
    }

    private static final BuildRules.Site ORE = new BuildRules.Site(2, Set.of("DIS03"), "BLD003");
    private static final BuildRules.Site BARREN = new BuildRules.Site(3, Set.of("DIS04"), "");
    private static final BuildRules.Site ORBIT = new BuildRules.Site(0, Set.of(), "");

    @Test
    void districtKindsDecideWhatGoesWhere() {
        ConstructionType mine = type("MINE", "DIS03", true, "BLD003");
        ConstructionType quarry = type("QUARRY", "DIS03", true, "BLD004");
        ConstructionType plant = type("PLANT", "DIS04,DIS01,ORB", false, "BLD002");
        ConstructionType habitat = type("HAB", "*", false, "");
        assertNull(BuildRules.placeProblem(mine, ORE));
        assertEquals("Este edificio solo va en un distrito con una fuente que pueda sacar.",
                BuildRules.placeProblem(quarry, ORE));
        assertEquals("Esto no se construye en este tipo de distrito.", BuildRules.placeProblem(mine, BARREN));
        assertNull(BuildRules.placeProblem(plant, BARREN));
        assertNull(BuildRules.placeProblem(plant, ORBIT));
        assertEquals("Esto no se construye en el distrito orbital.", BuildRules.placeProblem(mine, ORBIT));
        assertNull(BuildRules.placeProblem(habitat, ORE));
        assertEquals("Esto no se construye en el distrito orbital.", BuildRules.placeProblem(habitat, ORBIT));
    }

    @Test
    void anOccupiedSlotOnlyUpgradesItsBuilding() {
        ConstructionType mine = type("MINE", "DIS03", true, "BLD003");
        assertEquals(1, BuildRules.targetLevel(mine, null));
        assertEquals(3, BuildRules.targetLevel(mine, new BuildRules.Occupant("MINE", 2)));
        assertEquals("Ya está al nivel máximo.", BuildRules.slotProblem(mine, new BuildRules.Occupant("MINE", 3)));
        assertEquals("Esa ranura está ocupada.", BuildRules.slotProblem(mine, new BuildRules.Occupant("OTHER", 1)));
        assertEquals(300, BuildRules.cost(mine, 3));
        assertEquals(14400, BuildRules.seconds(mine, 2));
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
    void theWarehouseKeepsWhatFits() {
        assertEquals(Warehouse.BASE_CAPACITY + 5000, Warehouse.capacity(5000));
        assertEquals(30, Warehouse.accepted(70, 100, 50));
        assertEquals(0, Warehouse.accepted(100, 100, 50));
        assertEquals(50, Warehouse.accepted(0, 100, 50));
    }

    @Test
    void layoutSlots() {
        assertEquals(ColonyLayout.ORBITAL_SLOTS, ColonyLayout.slots(0));
        assertEquals(ColonyLayout.DISTRICT_SLOTS, ColonyLayout.slots(4));
        assertEquals(false, ColonyLayout.validSlot(1, ColonyLayout.DISTRICT_SLOTS + 1));
        assertEquals(true, ColonyLayout.validSlot(0, ColonyLayout.ORBITAL_SLOTS));
    }
}