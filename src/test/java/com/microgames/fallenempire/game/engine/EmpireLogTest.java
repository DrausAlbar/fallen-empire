package com.microgames.fallenempire.game.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Field;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.microgames.fallenempire.game.entities.Game;
import com.microgames.fallenempire.game.entities.GamePlayer;
import com.microgames.fallenempire.game.repository.GamePlayerRepository;
import com.microgames.fallenempire.testsupport.MemoryTable;

/** Registro del imperio: cada jugador lee los suyos, del más reciente al más antiguo, y quedan vistos. */
class EmpireLogTest {

    private final MemoryTable<EmpireLogEntry> entries = new MemoryTable<>("fe_empire_log", 1);
    private final MemoryTable<GamePlayer> players = new MemoryTable<>("fe_game_player", 1);
    private final EmpireLog log = new EmpireLog(entries.repository(EmpireLogRepository.class),
            players.repository(GamePlayerRepository.class));
    private final Game game = new Game();

    EmpireLogTest() throws Exception {
        Field id = Game.class.getDeclaredField("id");
        id.setAccessible(true);
        id.set(game, 5L);
    }

    private GamePlayer player(long userId) {
        GamePlayer p = new GamePlayer();
        p.setGame(game);
        p.setUserId(userId);
        return players.repository(GamePlayerRepository.class).save(p);
    }

    @Test
    void eachPlayerReadsTheirOwnNewestFirstAndTheyBecomeSeen() {
        GamePlayer me = player(100);
        GamePlayer other = player(200);
        log.add(game, me, 0, LogKind.REPORT, "Nace tu Dominio", "En el sector Vela.");
        log.add(game, other, 10, LogKind.REPORT, "Otro", "");
        log.add(game, me, 7200, LogKind.ALERT, "Ataque", "Flotas hostiles en Kesra.");
        assertEquals(2, log.unseen(5L, 100));

        List<EmpireLog.Line> lines = log.readAll(5L, 100).orElseThrow();
        assertEquals(List.of("Ataque", "Nace tu Dominio"), lines.stream().map(EmpireLog.Line::title).toList());
        assertEquals("Ciclo 1 · Jornada 3", lines.get(0).date());
        assertEquals("alert", lines.get(0).kind());
        assertTrue(lines.get(0).fresh());
        assertEquals(0, log.unseen(5L, 100));
        assertFalse(log.readAll(5L, 100).orElseThrow().get(0).fresh());
        assertEquals(1, log.unseen(5L, 200));
        assertTrue(log.readAll(5L, 300).isEmpty(), "quien no juega no tiene registro");
    }

    @Test
    void longTextsAreCut() {
        EmpireLogEntry e = log.add(game, player(100), 0, LogKind.NOTICE, "x".repeat(200), "y".repeat(900));
        assertEquals(EmpireLogEntry.MAX_TITLE, e.getTitle().length());
        assertEquals(EmpireLogEntry.MAX_TEXT, e.getText().length());
    }
}