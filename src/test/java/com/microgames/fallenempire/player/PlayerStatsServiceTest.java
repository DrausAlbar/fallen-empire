package com.microgames.fallenempire.player;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.lang.reflect.Proxy;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.Test;

class PlayerStatsServiceTest {

    /** Repositorio en memoria: solo findById y save, que es lo que usa el servicio. */
    private static PlayerStatsRepository memoryRepository() {
        Map<Long, PlayerStats> rows = new HashMap<>();
        return (PlayerStatsRepository) Proxy.newProxyInstance(PlayerStatsRepository.class.getClassLoader(),
                new Class<?>[] { PlayerStatsRepository.class }, (proxy, method, args) -> switch (method.getName()) {
                    case "findById" -> Optional.ofNullable(rows.get((Long) args[0]));
                    case "save" -> {
                        PlayerStats s = (PlayerStats) args[0];
                        rows.put(s.getId(), s);
                        yield s;
                    }
                    default -> throw new UnsupportedOperationException(method.getName());
                });
    }

    @Test
    void aBattleCountsAWinForTheWinnerAndALossForTheLoser() {
        PlayerStatsService service = new PlayerStatsService(memoryRepository());

        service.recordBattle(1L, 2L);
        service.recordBattle(1L, 2L);
        service.recordBattle(2L, 1L);

        assertEquals(new PlayerRecord(2, 1, 0, 0, 0), service.record(1L));
        assertEquals(new PlayerRecord(1, 2, 0, 0, 0), service.record(2L));
    }

    @Test
    void aDrawCountsForBothAndTheBotIsIgnored() {
        PlayerStatsService service = new PlayerStatsService(memoryRepository());

        service.recordBattleDraw(1L, 2L);
        service.recordBattle(1L, null);   // contra el bot: solo cuenta la del jugador
        service.recordBattle(null, 2L);

        assertEquals(new PlayerRecord(1, 0, 1, 0, 0), service.record(1L));
        assertEquals(new PlayerRecord(0, 1, 1, 0, 0), service.record(2L));
        assertEquals(PlayerRecord.EMPTY, service.record(null));
    }

    @Test
    void aFinishedGameCountsAWinForTheChampionAndALossForTheRest() {
        PlayerStatsService service = new PlayerStatsService(memoryRepository());

        service.recordGame(2L, List.of(1L, 2L));

        assertEquals(new PlayerRecord(0, 0, 0, 0, 1), service.record(1L));
        assertEquals(new PlayerRecord(0, 0, 0, 1, 0), service.record(2L));
        assertEquals(PlayerRecord.EMPTY, service.record(3L));
    }

    @Test
    void theShortTextsShowDrawsOnlyWhenThereAreAny() {
        assertEquals("12 V · 5 D", new PlayerRecord(12, 5, 0, 3, 1).battlesText());
        assertEquals("12 V · 5 D · 1 E", new PlayerRecord(12, 5, 1, 3, 1).battlesText());
        assertEquals("3 V · 1 D", new PlayerRecord(12, 5, 1, 3, 1).gamesText());
    }
}
