package com.microgames.fallenempire.controllers;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.microgames.fallenempire.game.dto.CreateGameDTO;
import com.microgames.fallenempire.game.services.GameService;
import com.microgames.fallenempire.security.GamePrincipal;

import jakarta.validation.Valid;

@Controller
public class GameController {

    private final GameService gameService;

    public GameController(GameService gameService) {
        this.gameService = gameService;
    }

    @GetMapping("/games")
    public String list(@AuthenticationPrincipal GamePrincipal principal, Model model) {
        model.addAttribute("games", gameService.listGames(principal.getUserId()));
        return "games";
    }

    @GetMapping("/games/new")
    public String newForm(@AuthenticationPrincipal GamePrincipal principal, Model model) {
        model.addAttribute("createGameDTO", new CreateGameDTO());
        model.addAttribute("gameTypes", gameService.availableTypes(principal.isStaff()));
        return "game-new";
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
}