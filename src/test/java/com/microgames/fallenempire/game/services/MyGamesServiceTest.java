package com.microgames.fallenempire.game.services;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;

import com.microgames.fallenempire.battle.entities.BattleSide;
import com.microgames.fallenempire.game.dto.MyGame;
import com.microgames.fallenempire.game.entities.GameStatus;

class MyGamesServiceTest {

    private static BattleSide side(Long userId, boolean ready) {
        BattleSide s = new BattleSide();
        s.setUserId(userId);
        s.setReady(ready);
        return s;
    }

    private static MyGame game(long id, MyGame.ActiveBattle battle) {
        return new MyGame(id, "P" + id, "Tipo", GameStatus.RUNNING, 2, 2, LocalDateTime.now(), battle);
    }

    @Test
    void sinBandoNoHayBatallaParaEl() {
        assertTrue(MyGamesService.toActive("B", List.of(side(2L, true), side(null, true)), 1L).isEmpty());
    }

    @Test
    void batallaCorriendo() {
        Optional<MyGame.ActiveBattle> b = MyGamesService.toActive("B", List.of(side(1L, true), side(2L, true)), 1L);
        assertTrue(b.isPresent());
        assertFalse(b.get().waitingStart());
        assertFalse(b.get().waitingForYou());
    }

    @Test
    void pantallaPreviaEsperandole() {
        MyGame.ActiveBattle b = MyGamesService.toActive("B", List.of(side(1L, false), side(2L, true)), 1L).orElseThrow();
        assertTrue(b.waitingStart());
        assertTrue(b.waitingForYou());
    }

    @Test
    void pantallaPreviaEsperandoAlRival() {
        MyGame.ActiveBattle b = MyGamesService.toActive("B", List.of(side(1L, true), side(2L, false)), 1L).orElseThrow();
        assertTrue(b.waitingStart());
        assertFalse(b.waitingForYou());
    }

    @Test
    void ordenPrimeroLaQueLeEsperaLuegoConBatallaYLuegoLasNuevas() {
        MyGame sinBatallaVieja = game(1, null);
        MyGame sinBatallaNueva = game(5, null);
        MyGame conBatalla = game(2, new MyGame.ActiveBattle("B", false, true));
        MyGame leEspera = game(3, new MyGame.ActiveBattle("B", true, false));
        List<MyGame> sorted = List.of(sinBatallaVieja, sinBatallaNueva, conBatalla, leEspera).stream()
                .sorted(MyGamesService.ORDER).toList();
        assertEquals(List.of(3L, 2L, 5L, 1L), sorted.stream().map(MyGame::id).toList());
    }
}
