package com.microgames.fallenempire.controllers;

import java.util.List;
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

import com.microgames.fallenempire.game.dto.CreateGameDTO;
import com.microgames.fallenempire.game.dto.GameView;
import com.microgames.fallenempire.game.services.GameDeletionService;
import com.microgames.fallenempire.game.services.GameService;
import com.microgames.fallenempire.security.GamePrincipal;

import jakarta.validation.Valid;

@Controller
public class GameController {

    private final GameService gameService;
    private final GameDeletionService gameDeletionService;

    public GameController(GameService gameService, GameDeletionService gameDeletionService) {
        this.gameDeletionService = gameDeletionService;
        this.gameService = gameService;
    }

    @GetMapping("/games")
    public String list(@AuthenticationPrincipal GamePrincipal principal, Model model) {
        model.addAttribute("games", gameService.listGames(principal.getUserId(), principal.isStaff()));
        return "games";
    }

    @GetMapping("/games/new")
    public String newForm(@AuthenticationPrincipal GamePrincipal principal, Model model) {
        model.addAttribute("createGameDTO", new CreateGameDTO());
        model.addAttribute("gameTypes", gameService.availableTypes(principal.isStaff()));
        return "game-new";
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
            model.addAttribute("gameTypes", gameService.availableTypes(principal.isStaff()));
            return "game-new";
        }

        var errors = gameService.validate(createGameDTO, principal.isStaff());
        if (!errors.isEmpty()) {
            model.addAttribute("errors", errors);
            model.addAttribute("gameTypes", gameService.availableTypes(principal.isStaff()));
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
        if (errors.isEmpty()) {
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
