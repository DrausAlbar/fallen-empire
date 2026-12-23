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
import com.microgames.fallenempire.colony.view.GalaxyMap;
import com.microgames.fallenempire.colony.view.GalaxyMapService;
import com.microgames.fallenempire.game.dto.GameView;
import com.microgames.fallenempire.game.services.GameService;
import com.microgames.fallenempire.map.view.GalaxyViewService;
import com.microgames.fallenempire.map.view.GalaxyViews;
import com.microgames.fallenempire.security.GamePrincipal;

/**
 * Pantalla del mapa de una partida de colonias (galaxy.html, web de colonias): la página con la navegación y la
 * elección del sector inicial; los datos del mapa por JSON ({@link GalaxyMapService}) y, al elegir un sistema, su
 * detalle (planetas, lunas y distritos si el jugador lo ve). Para quien ve la partida y el personal.
 */
@Controller
public class MapController {

    private final GameService games;
    private final GalaxyMapService maps;
    private final GalaxyViewService views;
    private final EmpireService empires;

    public MapController(GameService games, GalaxyMapService maps, GalaxyViewService views, EmpireService empires) {
        this.games = games;
        this.maps = maps;
        this.views = views;
        this.empires = empires;
    }

    @GetMapping("/games/{id}/map")
    public String map(@PathVariable Long id, @AuthenticationPrincipal GamePrincipal principal,
                      RedirectAttributes flash, Model model) {
        Optional<GameView> game = games.getGameView(id, principal.getUserId(), principal.isStaff());
        if (game.isEmpty()) {
            flash.addFlashAttribute("errors", List.of("No participas en esa partida."));
            return "redirect:/games";
        }
        Optional<GalaxyMap.Page> page = maps.page(id, game.get().name(), game.get().imperialDate(),
                principal.getUserId(), principal.isStaff());
        if (page.isEmpty()) {
            flash.addFlashAttribute("errors", List.of("Esta partida no tiene mapa."));
            return "redirect:/games/" + id;
        }
        model.addAttribute("page", page.get());
        return "galaxy";
    }

    @GetMapping("/games/{id}/map/data")
    @ResponseBody
    public ResponseEntity<GalaxyMap.Data> data(@PathVariable Long id,
                                               @AuthenticationPrincipal GamePrincipal principal) {
        if (games.getGameView(id, principal.getUserId(), principal.isStaff()).isEmpty()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
        }
        return maps.data(id, principal.getUserId(), principal.isStaff()).map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.status(HttpStatus.NOT_FOUND).build());
    }

    @PostMapping("/games/{id}/map/sector")
    public String chooseSector(@PathVariable Long id, @RequestParam("sectorId") Long sectorId,
                               @AuthenticationPrincipal GamePrincipal principal, RedirectAttributes flash) {
        List<String> errors = empires.chooseSector(id, principal.getUserId(), sectorId);
        if (errors.isEmpty()) {
            flash.addFlashAttribute("message", "Tu dominio empieza aquí: tu planeta natal ya es tu primera colonia.");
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
