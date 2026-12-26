package com.microgames.fallenempire.colony;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.microgames.fallenempire.colony.catalog.seed.ConstructionCatalogBaseline;
import com.microgames.fallenempire.colony.rules.ColonyLayout;
import com.microgames.fallenempire.map.Planet;
import com.microgames.fallenempire.map.PlanetRepository;

/** Colonia lunar y base estelar: obras del distrito orbital que, al terminar, fundan la subcolonia o la base. */
class SettlementTest {

    private final ColonyFixture f = new ColonyFixture(2);
    private final Colony home = f.homeColony(100);
    private final Empire empire = f.empires.rows().get(0);

    SettlementTest() {
        f.supply(home);
    }

    private ConstructionDoneHandler handler() {
        return new ConstructionDoneHandler(f.constructions.repository(ColonyConstructionRepository.class), f.orders);
    }

    private List<String> order(Colony c, String code) {
        return f.orders.order(f.game, c.getOwner(), c, ColonyLayout.ORBITAL_POSITION, 1, code, 0);
    }

    private void finish() {
        handler().handle(f.game, f.events.rows().get(f.events.rows().size() - 1));
    }

    /** Una luna del planeta natal, libre. */
    private Planet moon() {
        Planet p = home.getPlanet();
        Planet moon = new Planet(p.getGalaxy(), p.getSystem(), p, p.getOrbit(), p.getName() + " I", "PLA09",
                "SIZ01");
        return f.planets.repository(PlanetRepository.class).save(moon);
    }

    @Test
    void aMoonColonyFoundsTheSubcolonyOfTheFreeMoon() {
        f.planets.rows().stream().filter(p -> p.getParent() != null
                && p.getParent().getId().equals(home.getPlanet().getId())).toList()
                .forEach(p -> f.planets.repository(PlanetRepository.class).delete(p));
        assertEquals(List.of(MoonColonyEffect.NO_MOON), order(home, ConstructionCatalogBaseline.MOON_COLONY_CODE));
        Planet moon = moon();
        assertEquals(List.of(), order(home, ConstructionCatalogBaseline.MOON_COLONY_CODE));
        finish();
        Colony sub = f.colonies.repository(ColonyRepository.class).findByPlanetId(moon.getId()).orElseThrow();
        assertEquals(home.getId(), sub.getParent().getId());
        assertEquals(home.getOwner().getId(), sub.getOwner().getId());
        assertTrue(sub.getPopulation() > 0);
        assertEquals(List.of(MoonColonyEffect.IS_MOON), order(sub, ConstructionCatalogBaseline.MOON_COLONY_CODE));
    }

    @Test
    void theSystemBaseIsBuiltOncePerSystem() {
        empire.setCredits(100_000);
        assertEquals(List.of(), order(home, ConstructionCatalogBaseline.SYSTEM_BASE_CODE));
        finish();
        SystemBase base = f.systemBases.rows().get(0);
        assertEquals(home.getPlanet().getSystem().getId(), base.getSystem().getId());
        assertEquals(home.getOwner().getId(), base.getOwner().getId());
        assertEquals(1, f.logs.rows().stream().filter(l -> l.getTitle().startsWith("Base estelar en")).count());
        List.copyOf(f.buildings.rows()).forEach(f.buildings::delete);
        assertEquals(List.of(SystemBaseEffect.TAKEN), order(home, ConstructionCatalogBaseline.SYSTEM_BASE_CODE));
    }
}