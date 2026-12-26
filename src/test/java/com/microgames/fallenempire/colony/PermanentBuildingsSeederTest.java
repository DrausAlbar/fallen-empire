package com.microgames.fallenempire.colony;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.microgames.fallenempire.colony.catalog.ConstructionKind;
import com.microgames.fallenempire.colony.rules.BuildRules;
import com.microgames.fallenempire.colony.rules.ColonyLayout;

/** El astillero, permanente como el gobierno local: toda colonia nace con él, las de antes lo reciben y no se demuele. */
class PermanentBuildingsSeederTest {

    private final ColonyFixture f = new ColonyFixture(2);
    private final Colony home = f.homeColony(1);
    private final String shipyard = f.types.rows().stream().filter(t -> t.getKind() == ConstructionKind.SHIPYARD)
            .findFirst().orElseThrow().getCode();

    private List<ColonyBuilding> shipyards() {
        return f.buildings.rows().stream().filter(b -> b.getColony() == home && b.getTypeCode().equals(shipyard)).toList();
    }

    private void ensure() {
        PermanentBuildingsSeeder.ensure(f.colonies.repository(ColonyRepository.class),
                f.constructions.repository(ColonyConstructionRepository.class), f.start);
    }

    @Test
    void theHomeColonyIsBornWithAShipyardThatStays() {
        f.starter.founded(f.game, f.empires.rows().get(0), 0);
        assertEquals(1, shipyards().size());
        ColonyBuilding yard = shipyards().get(0);
        assertEquals(ColonyLayout.ORBITAL_POSITION, yard.getPosition());
        assertEquals(1, yard.getLevel());
        assertEquals(List.of(BuildRules.NOT_DEMOLISHABLE), f.orders.demolish(f.game, home.getOwner(), yard, 0));
        assertTrue(f.economy.status(home, f.economy.catalog()).energy().coverage() >= 1, "sin déficit de energía");
    }

    @Test
    void anOldColonyGetsItOnlyOnce() {
        ensure();
        ensure();
        assertEquals(1, shipyards().size());
    }

    @Test
    void aColonyWithWorksInOrbitWaits() {
        ColonyConstructionRepository works = f.constructions.repository(ColonyConstructionRepository.class);
        ColonyConstruction work = works.save(new ColonyConstruction(home, ColonyLayout.ORBITAL_POSITION, 1, "CON01", 1, 0,
                ""));
        ensure();
        assertEquals(0, shipyards().size());
        works.delete(work);
        ensure();
        assertEquals(1, shipyards().size());
    }
}
