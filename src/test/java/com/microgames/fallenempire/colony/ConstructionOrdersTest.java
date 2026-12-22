package com.microgames.fallenempire.colony;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.microgames.fallenempire.colony.rules.ColonyLayout;
import com.microgames.fallenempire.game.engine.GameEvent;
import com.microgames.fallenempire.game.rules.ColonyRules;

/** Obras de una colonia: encargar, cola, fin por evento y cancelar. */
class ConstructionOrdersTest {

    private static final String HEMATITE = "RES002";
    private static final String MINE = "CON07";
    private static final String WAREHOUSE = "CON03";

    private final ColonyFixture f = new ColonyFixture(2);
    private final Colony home = f.homeColony(100);
    private final Empire empire = f.empires.rows().get(0);

    private ConstructionDoneHandler handler() {
        return new ConstructionDoneHandler(f.constructions.repository(ColonyConstructionRepository.class), f.orders);
    }

    @Test
    void anOrderIsPaidAndTheFirstOneStartsWithItsEvent() {
        int ore = f.positionWithSource(home, HEMATITE);
        assertEquals(List.of(), f.orders.order(f.game, home.getOwner(), home, ore, 1, MINE, 1000));
        assertEquals(ColonyRules.STANDARD_STARTING_CREDITS - 150, empire.getCredits());
        ColonyConstruction c = f.constructions.rows().get(0);
        assertTrue(c.running());
        assertEquals(1000 + 7200, c.getEndsAtGameSeconds());
        GameEvent e = f.events.rows().get(0);
        assertEquals(ConstructionOrders.DONE_EVENT, e.getType());
        assertEquals(c.getId(), e.getRefId());
        assertEquals(c.getEndsAtGameSeconds(), e.getAtGameSeconds());
    }

    @Test
    void theDistrictDecidesAndTheSlotMustBeFree() {
        int ore = f.positionWithSource(home, HEMATITE);
        assertEquals(List.of("Este edificio solo va en un distrito con una fuente que pueda sacar."),
                f.orders.order(f.game, home.getOwner(), home, ore, 1, "CON08", 0));
        assertEquals(List.of("Esto no se construye en el distrito orbital."),
                f.orders.order(f.game, home.getOwner(), home, ColonyLayout.ORBITAL_POSITION, 1, MINE, 0));
        assertEquals(List.of("Esa ranura no existe."), f.orders.order(f.game, home.getOwner(), home, ore,
                ColonyLayout.DISTRICT_SLOTS + 1, MINE, 0));
        assertEquals(List.of(), f.orders.order(f.game, home.getOwner(), home, ore, 1, MINE, 0));
        assertEquals(List.of("Ya hay una obra en esa ranura."),
                f.orders.order(f.game, home.getOwner(), home, ore, 1, MINE, 0));
        assertEquals(List.of("Esa construcción no existe."),
                f.orders.order(f.game, home.getOwner(), home, ore, 2, "NOPE", 0));
    }

    @Test
    void finishingRaisesTheBuildingAndStartsTheNext() {
        int ore = f.positionWithSource(home, HEMATITE);
        f.orders.order(f.game, home.getOwner(), home, ore, 1, MINE, 0);
        assertEquals(List.of(), f.orders.order(f.game, home.getOwner(), home, ColonyLayout.ORBITAL_POSITION, 1,
                WAREHOUSE, 0));
        ColonyConstruction first = f.constructions.rows().get(0);
        ColonyConstruction second = f.constructions.rows().get(1);
        assertFalse(second.running(), "la segunda espera");

        handler().handle(f.game, f.events.rows().get(0));
        ColonyBuilding mine = f.buildings.rows().get(0);
        assertEquals(MINE, mine.getTypeCode());
        assertEquals(1, mine.getLevel());
        assertEquals(ore, mine.getPosition());
        assertTrue(second.running());
        assertEquals(first.getEndsAtGameSeconds(), second.getStartedAtGameSeconds());
        assertEquals(1, f.constructions.rows().size());
        assertTrue(f.logs.rows().stream().anyMatch(l -> l.getTitle().startsWith("Obra terminada")));

        // subir de nivel la mina
        assertEquals(List.of(), f.orders.order(f.game, home.getOwner(), home, ore, 1, MINE, 9000));
        assertEquals(2, f.constructions.rows().get(1).getTargetLevel());
        assertEquals(300, f.constructions.rows().get(1).getCostCredits());
    }

    @Test
    void cancellingRefundsAndAStaleEventDoesNothing() {
        int ore = f.positionWithSource(home, HEMATITE);
        f.orders.order(f.game, home.getOwner(), home, ore, 1, MINE, 0);
        f.orders.order(f.game, home.getOwner(), home, 0, 1, WAREHOUSE, 0);
        long before = empire.getCredits();
        ColonyConstruction running = f.constructions.rows().get(0);
        GameEvent stale = f.events.rows().get(0);
        assertEquals(List.of(), f.orders.cancel(f.game, home.getOwner(), running, 500));
        assertEquals(before + 150, empire.getCredits());
        ColonyConstruction next = f.constructions.rows().get(0);
        assertTrue(next.running(), "empieza la siguiente");
        assertEquals(500, next.getStartedAtGameSeconds());

        handler().handle(f.game, stale);
        assertTrue(f.buildings.rows().isEmpty(), "el evento de la cancelada no hace nada");
    }

    @Test
    void creditsAndOwnershipAreChecked() {
        Colony other = f.homeColony(200);
        int ore = f.positionWithSource(home, HEMATITE);
        assertEquals(List.of("No es tu colonia."), f.orders.order(f.game, other.getOwner(), home, ore, 1, MINE, 0));
        empire.setCredits(10);
        assertEquals(List.of("No tienes créditos suficientes: cuesta 150."),
                f.orders.order(f.game, home.getOwner(), home, ore, 1, MINE, 0));
    }

    @Test
    void theQueueHasALimit() {
        empire.setCredits(1_000_000);
        for (int slot = 1; slot <= ColonyLayout.ORBITAL_SLOTS; slot++) {
            assertEquals(List.of(), f.orders.order(f.game, home.getOwner(), home, 0, slot, WAREHOUSE, 0));
        }
        int ore = f.positionWithSource(home, HEMATITE);
        assertEquals(List.of(), f.orders.order(f.game, home.getOwner(), home, ore, 1, MINE, 0));
        assertEquals(List.of("La cola de obras está llena (" + ColonyLayout.MAX_QUEUE + ")."),
                f.orders.order(f.game, home.getOwner(), home, ore, 2, MINE, 0));
    }

    @Test
    void theWarehouseGrowsWithItsBuildingsAndDropsWhatDoesNotFit() {
        assertEquals(10_000, f.warehouse.capacity(home));
        f.orders.order(f.game, home.getOwner(), home, 0, 1, WAREHOUSE, 0);
        handler().handle(f.game, f.events.rows().get(0));
        assertEquals(15_000, f.warehouse.capacity(home));
        assertEquals(14_000, f.warehouse.add(home, HEMATITE, 14_000));
        assertEquals(1_000, f.warehouse.add(home, "RES003", 5_000));
        assertTrue(f.warehouse.take(home, HEMATITE, 4_000));
        assertFalse(f.warehouse.take(home, HEMATITE, 20_000));
        assertEquals(11_000, f.warehouse.stored(home));
    }
}