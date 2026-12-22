package com.microgames.fallenempire.controllers;

import java.util.List;
import java.util.Optional;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.microgames.fallenempire.game.dto.GameView;
import com.microgames.fallenempire.game.services.GameService;
import com.microgames.fallenempire.map.view.GalaxyViewService;
import com.microgames.fallenempire.map.view.GalaxyViews;
import com.microgames.fallenempire.security.GamePrincipal;

/**
 * Pantalla del mapa de una partida de colonias (galaxy.html): la galaxia dibujada y, al elegir un sistema, su detalle
 * por JSON (planetas, lunas y distritos si el jugador lo ve). Solo para sus jugadores y el personal.
 */
@Controller
public class MapController {

    private final GameService games;
    private final GalaxyViewService views;

    public MapController(GameService games, GalaxyViewService views) {
        this.games = games;
        this.views = views;
    }

    @GetMapping("/games/{id}/map")
    public String map(@PathVariable Long id, @AuthenticationPrincipal GamePrincipal principal,
                      RedirectAttributes flash, Model model) {
        Optional<GameView> game = games.getGameView(id, principal.getUserId(), principal.isStaff());
        if (game.isEmpty()) {
            flash.addFlashAttribute("errors", List.of("No participas en esa partida."));
            return "redirect:/games";
        }
        Optional<GalaxyViews.GalaxyPage> page = views.page(id, game.get().name(), principal.getUserId(),
                principal.isStaff());
        if (page.isEmpty()) {
            flash.addFlashAttribute("errors", List.of("Esta partida no tiene mapa."));
            return "redirect:/games/" + id;
        }
        model.addAttribute("galaxy", page.get());
        return "galaxy";
    }

    @GetMapping("/games/{id}/map/systems/{systemId}")
    @ResponseBody
    public ResponseEntity<GalaxyViews.SystemDetail> system(@PathVariable Long id, @PathVariable Long systemId,
                                                           @AuthenticationPrincipal GamePrincipal principal) {
        if (!principal.isStaff() && !games.isPlayer(id, principal.getUserId())) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
        }
        return views.system(id, systemId, principal.getUserId(), principal.isStaff()).map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.status(HttpStatus.NOT_FOUND).build());
    }
}