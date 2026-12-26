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

import com.microgames.fallenempire.colony.view.ColonyFrameService;
import com.microgames.fallenempire.colony.view.DomainFrame;
import com.microgames.fallenempire.colony.view.DomainFrameService;
import com.microgames.fallenempire.colony.view.DomainNav;
import com.microgames.fallenempire.colony.view.DomainSides;
import com.microgames.fallenempire.logistics.LogisticsOrders;
import com.microgames.fallenempire.logistics.LogisticsService;
import com.microgames.fallenempire.logistics.view.LogisticsViewService;
import com.microgames.fallenempire.security.GamePrincipal;

/**
 * Pantalla de logística de una partida de colonias (logistics.html): las órdenes logísticas de todo el dominio, o las de
 * una colonia. Los formularios llevan la colonia de su página ({@code colony}) para volver a ella.
 */
@Controller
public class LogisticsController {

    private final LogisticsViewService views;
    private final LogisticsService logistics;
    private final DomainFrameService frames;
    private final ColonyFrameService colonyFrames;
    private final DomainSides sides;

    public LogisticsController(LogisticsViewService views, LogisticsService logistics, DomainFrameService frames,
                               ColonyFrameService colonyFrames, DomainSides sides) {
        this.colonyFrames = colonyFrames;
        this.sides = sides;
        this.frames = frames;
        this.views = views;
        this.logistics = logistics;
    }

    @GetMapping("/games/{id}/logistics")
    public String page(@PathVariable Long id, @AuthenticationPrincipal GamePrincipal principal,
                       RedirectAttributes flash, Model model) {
        Optional<LogisticsViewService.Page> page = views.page(id, principal.getUserId());
        Optional<DomainFrameService.Owner> owner = frames.owner(id, principal.getUserId());
        if (page.isEmpty() || owner.isEmpty()) {
            flash.addFlashAttribute("errors", List.of("No tienes colonias en esa partida."));
            return "redirect:/games/" + id;
        }
        model.addAttribute("page", page.get());
        model.addAttribute("frame", frames.general(owner.get(), DomainNav.Page.LOGISTICS,
                sides.resources(owner.get(), DomainNav.Page.LOGISTICS)));
        return "logistics";
    }

    /** Las órdenes de una colonia. */
    @GetMapping("/games/{id}/colonies/{colonyId}/logistics")
    public String colony(@PathVariable Long id, @PathVariable Long colonyId,
                         @AuthenticationPrincipal GamePrincipal principal, RedirectAttributes flash, Model model) {
        Optional<LogisticsViewService.Page> page = views.page(id, principal.getUserId(), colonyId);
        Optional<DomainFrame> frame = colonyFrames.frame(id, principal.getUserId(), colonyId,
                DomainSides.ColonySection.LOGISTICS);
        if (page.isEmpty() || frame.isEmpty()) {
            flash.addFlashAttribute("errors", List.of("Esa colonia no es tuya."));
            return "redirect:/games/" + id + "/logistics";
        }
        model.addAttribute("page", page.get());
        model.addAttribute("frame", frame.get());
        return "logistics";
    }

    @PostMapping("/games/{id}/logistics")
    public String create(@PathVariable Long id, @RequestParam("origin") long origin,
                         @RequestParam("destination") long destination, @RequestParam("resource") String resource,
                         @RequestParam("perCycle") String perCycle, @RequestParam("keep") String keep,
                         @RequestParam("priority") int priority, @RequestParam("fleet") long fleet,
                         @RequestParam(name = "assign", defaultValue = "0") int assign,
                         @RequestParam(name = "colony", required = false) Long colony,
                         @AuthenticationPrincipal GamePrincipal principal, RedirectAttributes flash) {
        LogisticsOrders.Form form = new LogisticsOrders.Form(origin, destination, resource, number(perCycle),
                number(keep), priority, fleet, assign);
        report(flash, logistics.create(id, principal.getUserId(), form), "Orden logística creada.");
        return back(id, colony);
    }

    @PostMapping("/games/{id}/logistics/{orderId}")
    public String update(@PathVariable Long id, @PathVariable Long orderId, @RequestParam("perCycle") String perCycle,
                         @RequestParam("keep") String keep, @RequestParam("priority") int priority,
                         @RequestParam(name = "colony", required = false) Long colony,
                         @AuthenticationPrincipal GamePrincipal principal, RedirectAttributes flash) {
        report(flash, logistics.update(id, principal.getUserId(), orderId, number(perCycle), number(keep), priority),
                "Orden cambiada.");
        return back(id, colony);
    }

    @PostMapping("/games/{id}/logistics/{orderId}/pause")
    public String pause(@PathVariable Long id, @PathVariable Long orderId, @RequestParam("paused") boolean paused,
                        @RequestParam(name = "colony", required = false) Long colony,
                        @AuthenticationPrincipal GamePrincipal principal, RedirectAttributes flash) {
        report(flash, logistics.pause(id, principal.getUserId(), orderId, paused),
                paused ? "Orden en pausa." : "Orden reanudada.");
        return back(id, colony);
    }

    @PostMapping("/games/{id}/logistics/{orderId}/delete")
    public String delete(@PathVariable Long id, @PathVariable Long orderId,
                         @RequestParam(name = "colony", required = false) Long colony,
                         @AuthenticationPrincipal GamePrincipal principal, RedirectAttributes flash) {
        report(flash, logistics.delete(id, principal.getUserId(), orderId),
                "Orden borrada: la flota queda libre.");
        return back(id, colony);
    }

    /** A la página desde la que se actuó: la de la colonia, o la de todo el dominio. */
    private static String back(long id, Long colony) {
        return "redirect:/games/" + id + (colony == null ? "" : "/colonies/" + colony) + "/logistics";
    }

    /** Número escrito por el jugador (admite coma decimal); NaN si no lo es, y la validación lo rechaza. */
    static double number(String raw) {
        try {
            return Double.parseDouble(raw.trim().replace(',', '.'));
        } catch (NumberFormatException | NullPointerException e) {
            return Double.NaN;
        }
    }

    private static void report(RedirectAttributes flash, List<String> errors, String ok) {
        if (errors.isEmpty()) {
            flash.addFlashAttribute("message", ok);
        } else {
            flash.addFlashAttribute("errors", errors);
        }
    }
}