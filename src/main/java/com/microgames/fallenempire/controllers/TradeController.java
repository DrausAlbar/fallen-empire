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
import com.microgames.fallenempire.colony.view.DomainSides;
import com.microgames.fallenempire.colony.view.TradeView;
import com.microgames.fallenempire.colony.view.TradeViewService;
import com.microgames.fallenempire.factions.TradeRouteService;
import com.microgames.fallenempire.factions.rules.TradeKind;
import com.microgames.fallenempire.security.GamePrincipal;

/** Comercio de una colonia con el Imperio Caído (trade.html): sus rutas, comprar y vender. Solo para el dueño. */
@Controller
public class TradeController {

    private final TradeViewService views;
    private final TradeRouteService trade;
    private final DomainFrameService frames;
    private final ColonyFrameService colonyFrames;

    public TradeController(TradeViewService views, TradeRouteService trade, DomainFrameService frames,
                           ColonyFrameService colonyFrames) {
        this.views = views;
        this.trade = trade;
        this.frames = frames;
        this.colonyFrames = colonyFrames;
    }

    /** Sin colonia elegida: el comercio de la primera. */
    @GetMapping("/games/{id}/trade")
    public String first(@PathVariable Long id, @AuthenticationPrincipal GamePrincipal principal,
                        RedirectAttributes flash) {
        Optional<Long> colony = frames.owner(id, principal.getUserId()).flatMap(views::first);
        if (colony.isEmpty()) {
            flash.addFlashAttribute("errors", List.of("No tienes colonias en esa partida."));
            return "redirect:/games/" + id;
        }
        return back(id, colony.get());
    }

    /** El comercio de una colonia (el de una luna es el de su planeta). */
    @GetMapping("/games/{id}/trade/{colonyId}")
    public String page(@PathVariable Long id, @PathVariable Long colonyId,
                       @AuthenticationPrincipal GamePrincipal principal, RedirectAttributes flash, Model model) {
        Optional<TradeView.Page> page = frames.owner(id, principal.getUserId()).flatMap(o -> views.page(o, colonyId));
        Optional<DomainFrame> frame = page.flatMap(p -> colonyFrames.frame(id, principal.getUserId(), p.colonyId(),
                DomainSides.ColonySection.TRADE));
        if (page.isEmpty() || frame.isEmpty()) {
            flash.addFlashAttribute("errors", List.of("Esa colonia no es tuya."));
            return "redirect:/games/" + id;
        }
        model.addAttribute("page", page.get());
        model.addAttribute("frame", frame.get());
        return "trade";
    }

    @PostMapping("/games/{id}/trade/{colonyId}/buy")
    public String buy(@PathVariable Long id, @PathVariable Long colonyId, @RequestParam("resource") String resource,
                      @RequestParam("amount") String amount, @AuthenticationPrincipal GamePrincipal principal,
                      RedirectAttributes flash) {
        report(flash, trade.order(id, principal.getUserId(), colonyId, TradeKind.BUY, resource, whole(amount)),
                "Compra encargada.");
        return back(id, colonyId);
    }

    @PostMapping("/games/{id}/trade/{colonyId}/sell")
    public String sell(@PathVariable Long id, @PathVariable Long colonyId, @RequestParam("resource") String resource,
                       @RequestParam("amount") String amount, @AuthenticationPrincipal GamePrincipal principal,
                       RedirectAttributes flash) {
        report(flash, trade.order(id, principal.getUserId(), colonyId, TradeKind.SELL, resource, whole(amount)),
                "Venta encargada.");
        return back(id, colonyId);
    }

    /** La cantidad escrita, o 0 (que no vale) si no es un número entero. */
    private static int whole(String text) {
        try {
            return Integer.parseInt(text.trim());
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private static String back(long id, long colonyId) {
        return "redirect:/games/" + id + "/trade/" + colonyId;
    }

    private static void report(RedirectAttributes flash, List<String> errors, String ok) {
        if (errors.isEmpty()) {
            flash.addFlashAttribute("message", ok);
        } else {
            flash.addFlashAttribute("errors", errors);
        }
    }
}
