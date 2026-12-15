package com.microgames.fallenempire.controllers;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import com.microgames.fallenempire.player.PlayerStatsService;
import com.microgames.fallenempire.security.GamePrincipal;

@Controller
public class HomeController {

    private final PlayerStatsService playerStats;

    public HomeController(PlayerStatsService playerStats) {
        this.playerStats = playerStats;
    }

    @GetMapping("/")
    public String home(@AuthenticationPrincipal GamePrincipal principal, Model model) {
        model.addAttribute("record", playerStats.record(principal == null ? null : principal.getUserId()));
        return "home";
    }
}
