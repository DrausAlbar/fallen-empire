package com.microgames.fallenempire.controllers;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.microgames.fallenempire.battle.entities.BattleZone;
import com.microgames.fallenempire.battle.repository.BattleZoneRepository;
import com.microgames.fallenempire.game.entities.GameType;
import com.microgames.fallenempire.game.dto.CreateGameDTO;
import com.microgames.fallenempire.game.dto.GameView;
import com.microgames.fallenempire.game.services.GameDeletionService;
import com.microgames.fallenempire.game.services.GameService;
import com.microgames.fallenempire.map.GalaxyService;
import com.microgames.fallenempire.security.GamePrincipal;

import jakarta.validation.Valid;

@Controller
public class GameController {

    private final GameService gameService;
    private final GameDeletionService gameDeletionService;
    private final BattleZoneRepository zones;
    private final GalaxyService galaxies;

    public GameController(GameService gameService, GameDeletionService gameDeletionService,
                          BattleZoneRepository zones, GalaxyService galaxies) {
        this.galaxies = galaxies;
        this.gameDeletionService = gameDeletionService;
        this.gameService = gameService;
        this.zones = zones;
    }

    /** Reglas de cada tipo de partida en una frase (el objetivo de sus batallas o las de colonias) (id del tipo -> texto), para el formulario. */
    private Map<Long, String> objectiveNotes(List<GameType> types) {
        Map<Integer, String> zoneNames = new HashMap<>();
        for (BattleZone z : zones.findAllByOrderByAxisIndex()) {
            zoneNames.put(z.getAxisIndex(), z.getName());
        }
        Map<Long, String> notes = new HashMap<>();
        for (GameType t : types) {
            if (t.getColony().hasMap()) {
                notes.put(t.getId(), t.getColony().describe(galaxies.templateName(t.getColony().getGalaxyTemplateCode())));
                continue;
            }
            int zone = t.getObjective().getZone();
            notes.put(t.getId(), t.getObjective().describe(zoneNames.getOrDefault(zone, "la zona " + zone)));
        }
        return notes;
    }

    @GetMapping("/games")
    public String list(@AuthenticationPrincipal GamePrincipal principal, Model model) {
        model.addAttribute("games", gameService.listGames(principal.getUserId(), principal.isStaff()));
        return "games";
    }

    @GetMapping("/games/new")
    public String newForm(@AuthenticationPrincipal GamePrincipal principal, Model model) {
        model.addAttribute("createGameDTO", new CreateGameDTO());
        addTypes(model, principal);
        return "game-new";
    }

    /** Tipos de partida que puede crear y el objetivo de cada uno, para el formulario. */
    private void addTypes(Model model, GamePrincipal principal) {
        List<GameType> types = gameService.availableTypes(principal.isStaff());
        model.addAttribute("gameTypes", types);
        model.addAttribute("objectiveNotes", objectiveNotes(types));
    }

    @GetMapping("/games/{id}")
    public String view(@PathVariable Long id,
            @AuthenticationPrincipal GamePrincipal principal,
            RedirectAttributes redirectAttributes,
            Model model) {

        Optional<GameView> view = gameService.getGameView(id, principal.getUserId(), principal.isStaff());
        if (view.isEmpty()) {
            redirectAttributes.addFlashAttribute("errors", List.of("No participas en esa partida."));
            return "redirect:/games";
        }
        model.addAttribute("game", view.get());
        return "game";
    }

    @PostMapping("/games")
    public String create(@Valid @ModelAttribute CreateGameDTO createGameDTO,
            BindingResult bindingResult,
            @AuthenticationPrincipal GamePrincipal principal,
            RedirectAttributes redirectAttributes,
            Model model) {

        if (bindingResult.hasErrors()) {
            addTypes(model, principal);
            return "game-new";
        }

        var errors = gameService.validate(createGameDTO, principal.isStaff());
        if (!errors.isEmpty()) {
            model.addAttribute("errors", errors);
            addTypes(model, principal);
            return "game-new";
        }

        gameService.createGame(createGameDTO, principal.getUserId());
        redirectAttributes.addFlashAttribute("message", "Partida creada.");
        return "redirect:/games";
    }

    @PostMapping("/games/{id}/join")
    public String join(@PathVariable Long id,
            @AuthenticationPrincipal GamePrincipal principal,
            RedirectAttributes redirectAttributes) {

        var errors = gameService.join(id, principal.getUserId(), principal.isStaff());
        if (errors.isEmpty() && gameService.hasMap(id)) {
            // colonias: lo siguiente es elegir el sector inicial, en el mapa
            redirectAttributes.addFlashAttribute("message", "Te has unido a la partida: elige tu sector inicial.");
            return "redirect:/games/" + id + "/map";
        } else if (errors.isEmpty()) {
            redirectAttributes.addFlashAttribute("message", "Te has unido a la partida.");
        } else {
            redirectAttributes.addFlashAttribute("errors", errors);
        }
        return "redirect:/games";
    }

    /** Borra la partida entera (solo el personal; a los demás, 404). */
    @PostMapping("/games/{id}/delete")
    public String delete(@PathVariable Long id,
            @AuthenticationPrincipal GamePrincipal principal,
            RedirectAttributes redirectAttributes) {
        if (principal == null || !principal.isStaff()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        if (gameDeletionService.delete(id)) {
            redirectAttributes.addFlashAttribute("message", "Partida borrada.");
        } else {
            redirectAttributes.addFlashAttribute("errors", List.of("La partida ya no existe."));
        }
        return "redirect:/games";
    }
}
