package com.microgames.fallenempire.controllers;

import java.util.List;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import com.microgames.fallenempire.game.dto.MyGame;
import com.microgames.fallenempire.game.services.MyGamesService;
import com.microgames.fallenempire.player.PlayerStatsService;
import com.microgames.fallenempire.security.GamePrincipal;

/** Inicio del juego: historial, tus partidas en curso y acceso directo a tu batalla activa. */
@Controller
public class HomeController {

    private final PlayerStatsService playerStats;
    private final MyGamesService myGames;

    public HomeController(PlayerStatsService playerStats, MyGamesService myGames) {
        this.playerStats = playerStats;
        this.myGames = myGames;
    }

    @GetMapping("/")
    public String home(@AuthenticationPrincipal GamePrincipal principal, Model model) {
        Long userId = principal == null ? null : principal.getUserId();
        List<MyGame> games = myGames.current(userId);
        model.addAttribute("record", playerStats.record(userId));
        model.addAttribute("myGames", games);
        // El botón grande lleva a la primera con batalla (el orden pone delante la que le espera)
        model.addAttribute("battleGame", games.stream().filter(MyGame::hasActiveBattle).findFirst().orElse(null));
        return "home";
    }
}
