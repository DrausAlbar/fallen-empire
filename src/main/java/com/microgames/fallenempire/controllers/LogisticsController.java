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

import com.microgames.fallenempire.logistics.LogisticsOrders;
import com.microgames.fallenempire.logistics.LogisticsService;
import com.microgames.fallenempire.logistics.view.LogisticsViewService;
import com.microgames.fallenempire.security.GamePrincipal;

/** Pantalla de logística de una partida de colonias (logistics.html): órdenes logísticas del jugador. */
@Controller
public class LogisticsController {

    private final LogisticsViewService views;
    private final LogisticsService logistics;

    public LogisticsController(LogisticsViewService views, LogisticsService logistics) {
        this.views = views;
        this.logistics = logistics;
    }

    @GetMapping("/games/{id}/logistics")
    public String page(@PathVariable Long id, @AuthenticationPrincipal GamePrincipal principal,
                       RedirectAttributes flash, Model model) {
        Optional<LogisticsViewService.Page> page = views.page(id, principal.getUserId());
        if (page.isEmpty()) {
            flash.addFlashAttribute("errors", List.of("No tienes imperio en esa partida."));
            return "redirect:/games/" + id;
        }
        model.addAttribute("page", page.get());
        return "logistics";
    }

    @PostMapping("/games/{id}/logistics")
    public String create(@PathVariable Long id, @RequestParam("origin") long origin,
                         @RequestParam("destination") long destination, @RequestParam("resource") String resource,
                         @RequestParam("perCycle") String perCycle, @RequestParam("keep") String keep,
                         @RequestParam("priority") int priority, @RequestParam("fleet") long fleet,
                         @AuthenticationPrincipal GamePrincipal principal, RedirectAttributes flash) {
        LogisticsOrders.Form form = new LogisticsOrders.Form(origin, destination, resource, number(perCycle),
                number(keep), priority, fleet);
        report(flash, logistics.create(id, principal.getUserId(), form), "Orden logística creada.");
        return back(id);
    }

    @PostMapping("/games/{id}/logistics/{orderId}")
    public String update(@PathVariable Long id, @PathVariable Long orderId, @RequestParam("perCycle") String perCycle,
                         @RequestParam("keep") String keep, @RequestParam("priority") int priority,
                         @AuthenticationPrincipal GamePrincipal principal, RedirectAttributes flash) {
        report(flash, logistics.update(id, principal.getUserId(), orderId, number(perCycle), number(keep), priority),
                "Orden cambiada.");
        return back(id);
    }

    @PostMapping("/games/{id}/logistics/{orderId}/pause")
    public String pause(@PathVariable Long id, @PathVariable Long orderId, @RequestParam("paused") boolean paused,
                        @AuthenticationPrincipal GamePrincipal principal, RedirectAttributes flash) {
        report(flash, logistics.pause(id, principal.getUserId(), orderId, paused),
                paused ? "Orden en pausa." : "Orden reanudada.");
        return back(id);
    }

    @PostMapping("/games/{id}/logistics/{orderId}/delete")
    public String delete(@PathVariable Long id, @PathVariable Long orderId,
                         @AuthenticationPrincipal GamePrincipal principal, RedirectAttributes flash) {
        report(flash, logistics.delete(id, principal.getUserId(), orderId),
                "Orden borrada: la flota queda libre.");
        return back(id);
    }

    private static String back(long id) {
        return "redirect:/games/" + id + "/logistics";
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