package com.microgames.fallenempire.controllers;

import java.util.List;
import java.util.Optional;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.microgames.fallenempire.game.dto.GameView;
import com.microgames.fallenempire.game.engine.EmpireLog;
import com.microgames.fallenempire.game.services.GameService;
import com.microgames.fallenempire.security.GamePrincipal;

/** Registro de sucesos del imperio de un jugador en una partida de colonias (empire-log.html). */
@Controller
public class EmpireLogController {

    private final GameService games;
    private final EmpireLog log;

    public EmpireLogController(GameService games, EmpireLog log) {
        this.games = games;
        this.log = log;
    }

    @GetMapping("/games/{id}/log")
    public String log(@PathVariable Long id, @AuthenticationPrincipal GamePrincipal principal,
                      RedirectAttributes flash, Model model) {
        Optional<GameView> game = games.getGameView(id, principal.getUserId(), principal.isStaff());
        Optional<List<EmpireLog.Line>> lines = log.readAll(id, principal.getUserId());
        if (game.isEmpty() || lines.isEmpty() || !game.get().hasMap()) {
            flash.addFlashAttribute("errors", List.of("No tienes registro en esa partida."));
            return "redirect:/games";
        }
        model.addAttribute("game", game.get());
        model.addAttribute("lines", lines.get());
        return "empire-log";
    }
}