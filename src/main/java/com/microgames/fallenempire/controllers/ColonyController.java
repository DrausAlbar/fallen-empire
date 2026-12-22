package com.microgames.fallenempire.controllers;

import java.util.List;
import java.util.Optional;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.microgames.fallenempire.colony.ConstructionService;
import com.microgames.fallenempire.colony.view.ColonyViewService;
import com.microgames.fallenempire.colony.view.ColonyViews;
import com.microgames.fallenempire.security.GamePrincipal;

/**
 * Resumen del imperio (empire.html) y pantalla de colonia (colony.html) de una partida de colonias, con encargar y
 * cancelar obras. Solo para el dueño.
 */
@Controller
public class ColonyController {

    private final ColonyViewService views;
    private final ConstructionService constructions;

    public ColonyController(ColonyViewService views, ConstructionService constructions) {
        this.views = views;
        this.constructions = constructions;
    }

    @GetMapping("/games/{id}/empire")
    public String empire(@PathVariable Long id, @AuthenticationPrincipal GamePrincipal principal,
                         RedirectAttributes flash, Model model) {
        Optional<ColonyViews.EmpirePage> page = views.empire(id, principal.getUserId());
        if (page.isEmpty()) {
            flash.addFlashAttribute("errors", List.of("No tienes imperio en esa partida."));
            return "redirect:/games/" + id;
        }
        model.addAttribute("page", page.get());
        return "empire";
    }

    @GetMapping("/games/{id}/colonies/{colonyId}")
    public String colony(@PathVariable Long id, @PathVariable Long colonyId,
                         @AuthenticationPrincipal GamePrincipal principal, RedirectAttributes flash, Model model) {
        Optional<ColonyViews.ColonyPage> page = views.colony(id, principal.getUserId(), colonyId);
        if (page.isEmpty()) {
            flash.addFlashAttribute("errors", List.of("Esa colonia no es tuya."));
            return "redirect:/games/" + id + "/empire";
        }
        model.addAttribute("page", page.get());
        return "colony";
    }

    @PostMapping("/games/{id}/colonies/{colonyId}/build")
    public String build(@PathVariable Long id, @PathVariable Long colonyId, @RequestParam("position") int position,
                        @RequestParam("slot") int slot, @RequestParam("type") String type,
                        @AuthenticationPrincipal GamePrincipal principal, RedirectAttributes flash) {
        report(flash, constructions.order(id, principal.getUserId(), colonyId, position, slot, type), "Obra encargada.");
        return "redirect:/games/" + id + "/colonies/" + colonyId;
    }

    @PostMapping("/games/{id}/colonies/{colonyId}/cancel/{constructionId}")
    public String cancel(@PathVariable Long id, @PathVariable Long colonyId, @PathVariable Long constructionId,
                         @AuthenticationPrincipal GamePrincipal principal, RedirectAttributes flash) {
        report(flash, constructions.cancel(id, principal.getUserId(), constructionId),
                "Obra cancelada: se devuelve su coste.");
        return "redirect:/games/" + id + "/colonies/" + colonyId;
    }

    private static void report(RedirectAttributes flash, List<String> errors, String ok) {
        if (errors.isEmpty()) {
            flash.addFlashAttribute("message", ok);
        } else {
            flash.addFlashAttribute("errors", errors);
        }
    }
}