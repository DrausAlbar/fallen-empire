package com.microgames.fallenempire.warfare;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

import org.junit.jupiter.api.Test;

import com.microgames.fallenempire.colony.Colony;
import com.microgames.fallenempire.colony.ColonyFixture;
import com.microgames.fallenempire.fleet.MapFleet;
import com.microgames.fallenempire.fleet.MapFleetRepository;
import com.microgames.fallenempire.game.engine.PulseContext;
import com.microgames.fallenempire.game.repository.GamePlayerRepository;
import com.microgames.fallenempire.testsupport.MemoryTable;
import com.microgames.fallenempire.warfare.rules.EncounterRules;

/** Encuentros: se abren con flotas hostiles paradas en el mismo sistema, se cierran al irse y avisan. */
class EncounterStepTest {

    private final ColonyFixture f = new ColonyFixture(2);
    private final MemoryTable<MapFleet> fleets = new MemoryTable<>("fe_map_fleet", 1);
    private final MemoryTable<Encounter> encounterTable = new MemoryTable<>("fe_encounter", 1);
    private final EncounterStep step = new EncounterStep(fleets.repository(MapFleetRepository.class),
            encounterTable.repository(EncounterRepository.class), f.log, f.players.repository(GamePlayerRepository.class));
    private final Colony a = f.homeColony(100);
    private final Colony b = f.homeColony(200);

    private PulseContext pulse(long at) {
        return new PulseContext(f.game, at / 600, at, new Random(1));
    }

    private MapFleet fleet(Colony owner, Colony where) {
        return fleets.repository(MapFleetRepository.class)
                .save(new MapFleet(f.game, owner.getOwner(), where.getPlanet().getSystem(), "F"));
    }

    @Test
    void hostileFleetsInTheSameSystemOpenAnEncounterUntilOneLeaves() {
        fleet(a, a);
        MapFleet intruder = fleet(b, a);
        fleet(b, b);
        step.run(pulse(600));
        assertEquals(1, encounterTable.rows().size());
        Encounter e = encounterTable.rows().get(0);
        assertTrue(e.open());
        assertEquals(Set.of(a.getOwner().getId(), b.getOwner().getId()), e.ownerIds());
        long alerts = f.logs.rows().stream().filter(l -> l.getTitle().startsWith("Flotas hostiles")).count();
        assertEquals(2, alerts, "un aviso a cada imperio");

        step.run(pulse(1200));
        assertEquals(1, encounterTable.rows().size(), "el mismo encuentro sigue abierto");

        fleets.repository(MapFleetRepository.class).delete(intruder);
        step.run(pulse(1800));
        assertFalse(e.open());
        assertEquals(2, f.logs.rows().stream().filter(l -> l.getTitle().startsWith("Fin del encuentro")).count());
    }

    @Test
    void ownFleetsTogetherAreNoEncounter() {
        fleet(a, a);
        fleet(a, a);
        step.run(pulse(600));
        assertTrue(encounterTable.rows().isEmpty());
    }

    @Test
    void theRulesFindHostileSystemsInOrder() {
        Map<Long, Set<Long>> found = EncounterRules.encounters(List.of(new EncounterRules.Presence(5, 1),
                new EncounterRules.Presence(5, 2), new EncounterRules.Presence(3, 1), new EncounterRules.Presence(3, 1),
                new EncounterRules.Presence(2, 4), new EncounterRules.Presence(2, 3)));
        assertEquals(List.of(2L, 5L), List.copyOf(found.keySet()));
        assertEquals("3,4", EncounterRules.format(found.get(2L)));
    }
}