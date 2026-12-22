package com.microgames.fallenempire.victory;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;
import java.util.List;
import java.util.Random;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import com.microgames.fallenempire.diplomacy.rules.Relations;
import com.microgames.fallenempire.colony.Colony;
import com.microgames.fallenempire.colony.ColonyFixture;
import com.microgames.fallenempire.colony.Empire;
import com.microgames.fallenempire.colony.EmpireRepository;
import com.microgames.fallenempire.game.engine.PulseContext;
import com.microgames.fallenempire.game.entities.GameStatus;
import com.microgames.fallenempire.game.entities.GameType;
import com.microgames.fallenempire.game.entities.VictoryType;
import com.microgames.fallenempire.game.rules.ImperialCalendar;
import com.microgames.fallenempire.map.GalaxyRepository;
import com.microgames.fallenempire.map.SectorRepository;
import com.microgames.fallenempire.player.PlayerAccount;
import com.microgames.fallenempire.player.PlayerAccountRepository;
import com.microgames.fallenempire.player.PlayerStats;
import com.microgames.fallenempire.player.PlayerStatsRepository;
import com.microgames.fallenempire.player.PlayerStatsService;
import com.microgames.fallenempire.testsupport.MemoryTable;
import com.microgames.fallenempire.victory.rules.PointsRules;

/** Puntos de sector y victoria: cada sector dominado da puntos; la meta o el fin del tiempo terminan la partida. */
class VictoryStepTest {

    private final ColonyFixture f = new ColonyFixture(2);
    private final MemoryTable<PlayerAccount> accounts = new MemoryTable<>("fe_player", 1);
    private final SectorPointsStep points = new SectorPointsStep(f.galaxies.repository(GalaxyRepository.class),
            f.sectors.repository(SectorRepository.class), f.empires.repository(EmpireRepository.class));
    private final MemoryTable<PlayerStats> stats = new MemoryTable<>("fe_player_stats", 1);
    private final VictoryStep victory = new VictoryStep(f.empires.repository(EmpireRepository.class), f.log,
            accounts.repository(PlayerAccountRepository.class),
            new PlayerStatsService(stats.repository(PlayerStatsRepository.class)));
    private final Colony a = f.homeColony(100);
    private final Colony b = f.homeColony(200);

    VictoryStepTest() {
        f.game.setGameType(new GameType("COLONIES", "Colonias", false, 2, 6, 1.0, VictoryType.SECTOR_POINTS));
        f.game.setStatus(GameStatus.RUNNING);
    }

    private Empire empire(Colony c) {
        return f.empires.repository(EmpireRepository.class).findByPlayerId(c.getOwner().getId()).orElseThrow();
    }

    private PulseContext pulse(long at) {
        return new PulseContext(f.game, at / 600, at, new Random(1));
    }

    @Test
    void controlledSectorsGivePointsEachPulse() {
        a.getPlanet().getSystem().getSector().setControllerId(a.getOwner().getId());
        points.run(pulse(600));
        points.run(pulse(1200));
        assertEquals(2 * PointsRules.SECTOR_POINTS_PER_PULSE, empire(a).getPoints());
        assertEquals(0, empire(b).getPoints());
    }

    @Test
    void reachingTheGoalEndsTheGame() {
        ReflectionTestUtils.setField(f.game.getColony(), "pointsGoal", 10);
        empire(a).setPoints(9);
        victory.run(pulse(600));
        assertEquals(GameStatus.RUNNING, f.game.getStatus());
        empire(a).setPoints(10);
        victory.run(pulse(1200));
        assertEquals(GameStatus.FINISHED, f.game.getStatus());
        assertEquals(a.getOwner().getUserId(), f.game.getWinnerUserId());
        assertEquals(1, f.logs.rows().stream().filter(l -> l.getTitle().equals("Victoria")).count());
        assertTrue(f.logs.rows().stream().anyMatch(l -> l.getTitle().equals("Fin de la partida")
                && l.getText().contains("Clasificación: 1. Jugador 100 (10)")));
        assertEquals(1, stat(a).getGamesWon(), "el ganador suma una partida ganada a su historial");
        assertEquals(1, stat(b).getGamesLost());
    }

    @Test
    void anAllianceSumsItsPointsAndWinsTogether() {
        Relations allied = new Relations(List.of(), Map.of(a.getOwner().getId(), 9L, b.getOwner().getId(), 9L),
                Map.of());
        VictoryStep together = new VictoryStep(f.empires.repository(EmpireRepository.class), f.log,
                accounts.repository(PlayerAccountRepository.class),
                new PlayerStatsService(stats.repository(PlayerStatsRepository.class)), (game, now) -> allied);
        ReflectionTestUtils.setField(f.game.getColony(), "pointsGoal", 10);
        empire(a).setPoints(6);
        empire(b).setPoints(5);
        together.run(pulse(600));
        assertEquals(GameStatus.FINISHED, f.game.getStatus(), "6 + 5 llega a la meta");
        assertEquals(2, f.logs.rows().stream().filter(l -> l.getTitle().equals("Victoria de la alianza")).count());
        assertEquals(1, stat(a).getGamesWon());
        assertEquals(1, stat(b).getGamesWon());
    }

    private PlayerStats stat(Colony c) {
        return stats.rows().stream().filter(s -> s.getId().equals(c.getOwner().getUserId())).findFirst().orElseThrow();
    }

    @Test
    void whenTimeRunsOutATieIsShared() {
        empire(a).setPoints(5);
        empire(b).setPoints(5);
        long end = f.game.getColony().getDurationCycles() * ImperialCalendar.CYCLE_SECONDS;
        victory.run(pulse(end - 600));
        assertEquals(GameStatus.RUNNING, f.game.getStatus());
        victory.run(pulse(end));
        assertEquals(GameStatus.FINISHED, f.game.getStatus());
        assertNull(f.game.getWinnerUserId(), "victoria compartida: sin ganador único");
        assertEquals(2, f.logs.rows().stream().filter(l -> l.getTitle().equals("Victoria compartida")).count());
        assertEquals(1, stat(a).getGamesDrawn(), "empate compartido en el historial");
        assertEquals(1, stat(b).getGamesDrawn());
    }
}