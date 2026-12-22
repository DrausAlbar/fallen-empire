package com.microgames.fallenempire.fleet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.util.Random;

import org.junit.jupiter.api.Test;

import com.microgames.fallenempire.colony.Colony;
import com.microgames.fallenempire.colony.ColonyFixture;
import com.microgames.fallenempire.colony.Empire;
import com.microgames.fallenempire.colony.EmpireRepository;
import com.microgames.fallenempire.fleet.rules.FleetStance;
import com.microgames.fallenempire.fleet.rules.InactivityRules;
import com.microgames.fallenempire.game.engine.PulseContext;
import com.microgames.fallenempire.game.rules.ImperialCalendar;
import com.microgames.fallenempire.testsupport.MemoryTable;

/** Inactividad (paso 9.4): sin abrir la partida unos ciclos, el imperio pasa a defensiva; al volver, deja de estarlo. */
class InactivityStepTest {

    private static final long LIMIT = InactivityRules.INACTIVE_AFTER_CYCLES * ImperialCalendar.CYCLE_SECONDS;

    private final ColonyFixture f = new ColonyFixture(2);
    private final MemoryTable<MapFleet> fleets = new MemoryTable<>("fe_map_fleet", 1);
    private final InactivityStep step = new InactivityStep(f.empires.repository(EmpireRepository.class),
            fleets.repository(MapFleetRepository.class), f.log);
    private final Colony a = f.homeColony(100);

    private MapFleet fleet(String task) {
        MapFleet fl = new MapFleet(f.game, a.getOwner(), a.getPlanet().getSystem(), "Flota");
        fl.setStance(FleetStance.TO_THE_DEATH);
        fl.setTask(task);
        return fleets.repository(MapFleetRepository.class).save(fl);
    }

    private Empire empire() {
        return f.empires.repository(EmpireRepository.class).findByPlayerId(a.getOwner().getId()).orElseThrow();
    }

    private void pulse(long at) {
        step.run(new PulseContext(f.game, at / 600, at, new Random(1)));
    }

    @Test
    void anAbsentPlayerTurnsDefensive() {
        a.getOwner().setLastSeenAt(ColonyFixture.NOW);
        MapFleet idle = fleet(null);
        MapFleet hauling = fleet("logistica");
        pulse(LIMIT - 600);
        assertFalse(empire().isInactive());
        pulse(LIMIT);
        assertTrue(empire().isInactive());
        assertEquals(InactivityRules.DEFENSIVE, idle.getStance());
        assertEquals(FleetStance.TO_THE_DEATH, hauling.getStance(), "las flotas con tarea siguen con su postura");
        assertEquals(1, f.logs.rows().stream().filter(l -> l.getTitle().equals("Imperio inactivo")).count());
        pulse(LIMIT + 600);
        assertEquals(1, f.logs.rows().stream().filter(l -> l.getTitle().equals("Imperio inactivo")).count(),
                "el aviso sale una sola vez");
    }

    @Test
    void comingBackMakesItActiveAgain() {
        a.getOwner().setLastSeenAt(ColonyFixture.NOW);
        pulse(LIMIT);
        assertTrue(empire().isInactive());
        a.getOwner().setLastSeenAt(ColonyFixture.NOW.plusSeconds(LIMIT));
        pulse(LIMIT + 600);
        assertFalse(empire().isInactive());
        assertTrue(f.logs.rows().stream().anyMatch(l -> l.getTitle().equals("Has vuelto")));
    }

    @Test
    void aVisitBeforeTheLastClockChangeCountsBackwards() {
        assertEquals(0, InactivityRules.gameSecondsAt(1000, ColonyFixture.NOW, 2.0,
                ColonyFixture.NOW.minus(Duration.ofSeconds(600))));
        assertEquals(400, InactivityRules.gameSecondsAt(1000, ColonyFixture.NOW, 2.0,
                ColonyFixture.NOW.minus(Duration.ofSeconds(300))));
        assertEquals(1600, InactivityRules.gameSecondsAt(1000, ColonyFixture.NOW, 2.0,
                ColonyFixture.NOW.plus(Duration.ofSeconds(300))));
        assertEquals(0, InactivityRules.gameSecondsAt(1000, ColonyFixture.NOW, 2.0, null));
    }
}