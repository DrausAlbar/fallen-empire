package com.microgames.fallenempire.strategic;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import org.junit.jupiter.api.Test;

import com.microgames.fallenempire.game.engine.GameEvent;
import com.microgames.fallenempire.game.engine.GameEventHandler;
import com.microgames.fallenempire.game.engine.GameEventQueue;
import com.microgames.fallenempire.game.engine.GameEventRepository;
import com.microgames.fallenempire.game.engine.PulseContext;
import com.microgames.fallenempire.game.engine.PulseStage;
import com.microgames.fallenempire.game.engine.PulseStep;
import com.microgames.fallenempire.game.entities.Game;
import com.microgames.fallenempire.game.rules.ColonyRules;
import com.microgames.fallenempire.map.Galaxy;
import com.microgames.fallenempire.map.GalaxyRepository;
import com.microgames.fallenempire.strategic.rules.PulseRandom;
import com.microgames.fallenempire.strategic.rules.PulseSchedule;
import com.microgames.fallenempire.testsupport.MemoryTable;

/** Motor estratégico: eventos en orden, pulsos con su azar, intercalados por instante y con topes. */
class StrategicEngineTest {

    private static final long SEED = 42L;
    private static final int PULSE = ColonyRules.STANDARD_PULSE_SECONDS;

    private final MemoryTable<GameEvent> events = new MemoryTable<>("fe_game_event", 1);
    private final MemoryTable<StrategicClock> clocks = new MemoryTable<>("fe_strategic_clock", 1);
    private final MemoryTable<Galaxy> galaxies = new MemoryTable<>("fe_galaxy", 1);
    private final List<String> trace = new ArrayList<>();
    private final List<Integer> draws = new ArrayList<>();
    private final Game game = new Game();
    private final GameEventQueue queue = new GameEventQueue(events.repository(GameEventRepository.class));

    StrategicEngineTest() throws Exception {
        Field id = Game.class.getDeclaredField("id");
        id.setAccessible(true);
        id.set(game, 5L);
        game.setColony(ColonyRules.standard("GAL01"));
        galaxies.repository(GalaxyRepository.class).save(new Galaxy(game, SEED, 100, 100));
    }

    /** Apunta el instante; el tipo "CHAIN" programa otro evento para el mismo instante. */
    private final GameEventHandler marker = new GameEventHandler() {
        @Override
        public String type() {
            return "MARK";
        }

        @Override
        public void handle(Game g, GameEvent e) {
            trace.add("E" + e.getAtGameSeconds() + e.getData());
        }
    };

    private final GameEventHandler chain = new GameEventHandler() {
        @Override
        public String type() {
            return "CHAIN";
        }

        @Override
        public void handle(Game g, GameEvent e) {
            trace.add("C" + e.getAtGameSeconds());
            queue.schedule(g, e.getAtGameSeconds(), "MARK", null, "+", e.getAtGameSeconds());
        }
    };

    private PulseStep step(PulseStage stage, String code) {
        return new PulseStep() {
            @Override
            public PulseStage stage() {
                return stage;
            }

            @Override
            public String code() {
                return code;
            }

            @Override
            public void run(PulseContext ctx) {
                trace.add("P" + ctx.pulse() + code);
                draws.add(ctx.random().nextInt(1000));
            }
        };
    }

    private StrategicEngine engine(PulseStep... steps) {
        return new StrategicEngine(
                new EventDispatcher(events.repository(GameEventRepository.class), List.of(marker, chain)),
                new PulseRunner(clocks.repository(StrategicClockRepository.class),
                        galaxies.repository(GalaxyRepository.class), List.of(steps)));
    }

    private void event(long at, String type) {
        queue.schedule(game, at, type, null, "", 0);
    }

    @Test
    void pulsesComeEveryIntervalAndAreNotRepeated() {
        StrategicEngine engine = engine(step(PulseStage.PRODUCTION, "a"));
        assertEquals(3, engine.process(game, 3L * PULSE).pulses());
        assertEquals(0, engine.process(game, 3L * PULSE).pulses());
        assertEquals(3, clocks.rows().get(0).getPulsesDone());
        assertEquals(List.of("P1a", "P2a", "P3a"), trace);
    }

    @Test
    void eventsAndPulsesInterleaveByInstant() {
        event(PULSE + 50, "MARK");
        event(PULSE - 100, "MARK");
        event(2L * PULSE + 100, "MARK");
        event(PULSE, "MARK");
        StrategicEngine.Pass pass = engine(step(PulseStage.PRODUCTION, "a")).process(game, 2L * PULSE + 100);
        assertEquals(new StrategicEngine.Pass(4, 2), pass);
        assertEquals(List.of("E" + (PULSE - 100), "E" + PULSE, "P1a", "E" + (PULSE + 50), "P2a",
                "E" + (2 * PULSE + 100)), trace);
        assertTrue(events.rows().isEmpty(), "los ejecutados se borran");
    }

    @Test
    void eventsScheduledForTheSameInstantRunInTheSamePass() {
        event(100, "CHAIN");
        engine().process(game, 200);
        assertEquals(List.of("C100", "E100+"), trace);
    }

    @Test
    void aLateGameCatchesUpWithACapAndKeepsTheOrder() {
        event(5L * PULSE, "MARK");
        event(15L * PULSE, "MARK");
        StrategicEngine engine = engine(step(PulseStage.PRODUCTION, "a"));
        StrategicEngine.Pass first = engine.process(game, 20L * PULSE);
        assertEquals(PulseSchedule.MAX_PULSES_PER_TICK, first.pulses());
        assertEquals(1, first.events(), "el del pulso 15 espera a que lleguen sus pulsos anteriores");
        StrategicEngine.Pass second = engine.process(game, 20L * PULSE);
        assertEquals(20 - PulseSchedule.MAX_PULSES_PER_TICK, second.pulses());
        assertEquals(1, second.events());
    }

    @Test
    void stepsRunByStageThenCodeWithTheSharedPulseRandom() {
        engine(step(PulseStage.VICTORY, "z"), step(PulseStage.PRODUCTION, "b"), step(PulseStage.PRODUCTION, "a"))
                .process(game, PULSE);
        assertEquals(List.of("P1a", "P1b", "P1z"), trace);
        Random expected = PulseRandom.forPulse(SEED, 1);
        assertEquals(List.of(expected.nextInt(1000), expected.nextInt(1000), expected.nextInt(1000)), draws);
        assertEquals(SEED * 1_000_003L + 7, PulseRandom.seed(SEED, 7));
    }

    @Test
    void repeatedStepCodesOrHandlerTypesAreAnError() {
        assertThrows(IllegalStateException.class,
                () -> engine(step(PulseStage.PRODUCTION, "a"), step(PulseStage.VICTORY, "a")));
        assertThrows(IllegalStateException.class,
                () -> new EventDispatcher(events.repository(GameEventRepository.class), List.of(marker, marker)));
    }

    @Test
    void unknownEventsAreDroppedAndGamesWithoutMapAreSkipped() {
        event(10, "NOBODY");
        assertEquals(1, engine().process(game, 100).events());
        assertTrue(events.rows().isEmpty());

        Game battle = new Game();
        battle.setColony(ColonyRules.none());
        assertEquals(new StrategicEngine.Pass(0, 0), engine().process(battle, 100_000));
    }

    @Test
    void theScheduleCountsDuePulses() {
        assertEquals(0, PulseSchedule.due(0, PULSE, PULSE - 1));
        assertEquals(2, PulseSchedule.due(1, PULSE, 3L * PULSE));
        assertEquals(PulseSchedule.MAX_PULSES_PER_TICK, PulseSchedule.toRun(0, PULSE, 1000L * PULSE));
        assertEquals(0, PulseSchedule.due(0, 0, 1000));
    }
}