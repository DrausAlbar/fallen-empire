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
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.microgames.fallenempire.colony.EmpireService;
import com.microgames.fallenempire.colony.view.StartViewService;
import com.microgames.fallenempire.game.dto.GameView;
import com.microgames.fallenempire.game.engine.EmpireLog;
import com.microgames.fallenempire.game.services.GameService;
import com.microgames.fallenempire.map.view.GalaxyViewService;
import com.microgames.fallenempire.map.view.GalaxyViews;
import com.microgames.fallenempire.security.GamePrincipal;

/**
 * Pantalla del mapa de una partida de colonias (galaxy.html): la galaxia dibujada y, al elegir un sistema, su detalle
 * por JSON (planetas, lunas y distritos si el jugador lo ve), y la elección del sector inicial. Solo para sus jugadores
 * y el personal.
 */
@Controller
public class MapController {

    private final GameService games;
    private final GalaxyViewService views;
    private final EmpireService empires;
    private final StartViewService starts;
    private final EmpireLog log;

    public MapController(GameService games, GalaxyViewService views, EmpireService empires,
                         StartViewService starts, EmpireLog log) {
        this.log = log;
        this.games = games;
        this.views = views;
        this.empires = empires;
        this.starts = starts;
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
        model.addAttribute("start", starts.startChoice(id, principal.getUserId()).orElse(null));
        model.addAttribute("imperialDate", game.get().imperialDate());
        model.addAttribute("unseen", log.unseen(id, principal.getUserId()));
        model.addAttribute("isPlayer", !game.get().spectator());
        return "galaxy";
    }

    @PostMapping("/games/{id}/map/sector")
    public String chooseSector(@PathVariable Long id, @RequestParam("sectorId") Long sectorId,
                               @AuthenticationPrincipal GamePrincipal principal, RedirectAttributes flash) {
        List<String> errors = empires.chooseSector(id, principal.getUserId(), sectorId);
        if (errors.isEmpty()) {
            flash.addFlashAttribute("message", "Tu imperio empieza aquí: tu planeta natal ya es tu primera colonia.");
        } else {
            flash.addFlashAttribute("errors", errors);
        }
        return "redirect:/games/" + id + "/map";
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