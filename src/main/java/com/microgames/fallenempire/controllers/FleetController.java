package com.microgames.fallenempire.controllers;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.microgames.fallenempire.colony.view.DomainFrameService;
import com.microgames.fallenempire.colony.view.DomainNav;
import com.microgames.fallenempire.colony.view.DomainSides;
import com.microgames.fallenempire.fleet.FleetService;
import com.microgames.fallenempire.factions.TradeOrders;
import com.microgames.fallenempire.factions.view.MarketViewService;
import com.microgames.fallenempire.fleet.view.FleetViewService;
import com.microgames.fallenempire.fleet.view.FleetViews;
import com.microgames.fallenempire.security.GamePrincipal;
import com.microgames.fallenempire.warfare.SiegeOrders;
import com.microgames.fallenempire.warfare.view.EncounterViewService;
import com.microgames.fallenempire.warfare.view.SiegeViewService;

/** Pantalla de flotas de una partida de colonias (fleets.html): mover, detener, dividir, unir, postura y nombre. */
@Controller
public class FleetController {

    /** Prefijo de los campos de cantidad al dividir: {@code take_<clase>}. */
    static final String TAKE_PREFIX = "take_";

    private final FleetViewService views;
    private final FleetService fleets;

    private final EncounterViewService encounters;
    private final SiegeViewService sieges;
    private final SiegeOrders siegeOrders;
    private final MarketViewService markets;
    private final TradeOrders trade;
    private final DomainFrameService frames;
    private final DomainSides sides;

    public FleetController(FleetViewService views, FleetService fleets, EncounterViewService encounters,
                           SiegeViewService sieges, SiegeOrders siegeOrders, MarketViewService markets,
                           TradeOrders trade, DomainFrameService frames, DomainSides sides) {
        this.sides = sides;
        this.frames = frames;
        this.markets = markets;
        this.trade = trade;
        this.encounters = encounters;
        this.sieges = sieges;
        this.siegeOrders = siegeOrders;
        this.views = views;
        this.fleets = fleets;
    }

    @GetMapping("/games/{id}/fleets")
    public String page(@PathVariable Long id, @AuthenticationPrincipal GamePrincipal principal,
                       RedirectAttributes flash, Model model) {
        Optional<FleetViews.FleetsPage> page = views.page(id, principal.getUserId());
        Optional<DomainFrameService.Owner> owner = frames.owner(id, principal.getUserId());
        if (page.isEmpty() || owner.isEmpty()) {
            flash.addFlashAttribute("errors", List.of("No tienes colonias en esa partida."));
            return "redirect:/games/" + id;
        }
        model.addAttribute("page", page.get());
        model.addAttribute("frame", frames.general(owner.get(), DomainNav.Page.FLEETS, sides.fleets(owner.get())));
        model.addAttribute("encounters", encounters.open(id, principal.getUserId()));
        model.addAttribute("sieges", sieges.byFleet(id, principal.getUserId()));
        model.addAttribute("shieldNote", sieges.shieldNote(id, principal.getUserId()));
        model.addAttribute("markets", markets.byFleet(id, principal.getUserId()));
        return "fleets";
    }

    @PostMapping("/games/{id}/fleets/{fleetId}/move")
    public String move(@PathVariable Long id, @PathVariable Long fleetId, @RequestParam("target") long target,
                       @AuthenticationPrincipal GamePrincipal principal, RedirectAttributes flash) {
        return back(id, flash, fleets.move(id, principal.getUserId(), fleetId, target), "Rumbo fijado.");
    }

    @PostMapping("/games/{id}/fleets/{fleetId}/stop")
    public String stop(@PathVariable Long id, @PathVariable Long fleetId,
                       @AuthenticationPrincipal GamePrincipal principal, RedirectAttributes flash) {
        return back(id, flash, fleets.stop(id, principal.getUserId(), fleetId),
                "La flota parará en el siguiente sistema.");
    }

    @PostMapping("/games/{id}/fleets/{fleetId}/split")
    public String split(@PathVariable Long id, @PathVariable Long fleetId,
                        @RequestParam Map<String, String> form,
                        @AuthenticationPrincipal GamePrincipal principal, RedirectAttributes flash) {
        Map<String, Integer> take = new LinkedHashMap<>();
        for (Map.Entry<String, String> e : form.entrySet()) {
            if (e.getKey().startsWith(TAKE_PREFIX) && !e.getValue().isBlank()) {
                try {
                    take.put(e.getKey().substring(TAKE_PREFIX.length()), Integer.parseInt(e.getValue().strip()));
                } catch (NumberFormatException ex) {
                    return back(id, flash, List.of("Las cantidades tienen que ser números enteros."), "");
                }
            }
        }
        return back(id, flash, fleets.split(id, principal.getUserId(), fleetId, take, form.get("name")),
                "Flota dividida.");
    }

    @PostMapping("/games/{id}/fleets/{fleetId}/merge")
    public String merge(@PathVariable Long id, @PathVariable Long fleetId, @RequestParam("other") long other,
                        @AuthenticationPrincipal GamePrincipal principal, RedirectAttributes flash) {
        return back(id, flash, fleets.merge(id, principal.getUserId(), fleetId, other), "Flotas unidas.");
    }

    @PostMapping("/games/{id}/fleets/{fleetId}/stance")
    public String stance(@PathVariable Long id, @PathVariable Long fleetId, @RequestParam("stance") String stance,
                         @AuthenticationPrincipal GamePrincipal principal, RedirectAttributes flash) {
        return back(id, flash, fleets.stance(id, principal.getUserId(), fleetId, stance), "Postura cambiada.");
    }

    @PostMapping("/games/{id}/fleets/{fleetId}/colonize")
    public String colonize(@PathVariable Long id, @PathVariable Long fleetId, @RequestParam("planet") long planet,
                           @AuthenticationPrincipal GamePrincipal principal, RedirectAttributes flash) {
        return back(id, flash, fleets.colonize(id, principal.getUserId(), fleetId, planet), "Colonia fundada.");
    }

    @PostMapping("/games/{id}/fleets/{fleetId}/siege")
    public String siege(@PathVariable Long id, @PathVariable Long fleetId, @RequestParam("target") String target,
                        @AuthenticationPrincipal GamePrincipal principal, RedirectAttributes flash) {
        String[] parts = target.split(":", 2);
        long colony;
        try {
            colony = Long.parseLong(parts[0]);
        } catch (NumberFormatException e) {
            return back(id, flash, List.of("Elige una colonia y un objetivo."), "");
        }
        return back(id, flash, siegeOrders.declare(id, principal.getUserId(), fleetId, colony,
                parts.length > 1 ? parts[1] : ""), "Intención de asedio declarada.");
    }

    @PostMapping("/games/{id}/fleets/{fleetId}/siege/lift")
    public String liftSiege(@PathVariable Long id, @PathVariable Long fleetId,
                            @AuthenticationPrincipal GamePrincipal principal, RedirectAttributes flash) {
        return back(id, flash, siegeOrders.lift(id, principal.getUserId(), fleetId), "Asedio levantado.");
    }

    @PostMapping("/games/{id}/fleets/{fleetId}/buy")
    public String buy(@PathVariable Long id, @PathVariable Long fleetId, @RequestParam("resource") String resource,
                      @RequestParam("amount") String amount, @AuthenticationPrincipal GamePrincipal principal,
                      RedirectAttributes flash) {
        double n = amount(amount);
        return back(id, flash, trade.buy(id, principal.getUserId(), fleetId, resource, n), "Compra hecha.");
    }

    @PostMapping("/games/{id}/fleets/{fleetId}/sell")
    public String sell(@PathVariable Long id, @PathVariable Long fleetId, @RequestParam("amount") String amount,
                       @AuthenticationPrincipal GamePrincipal principal, RedirectAttributes flash) {
        return back(id, flash, trade.sell(id, principal.getUserId(), fleetId, amount(amount)), "Venta hecha.");
    }

    /** Cantidad escrita por el jugador (admite coma decimal y puntos de millar); 0 si no es un número. */
    static double amount(String text) {
        if (text == null) {
            return 0;
        }
        String s = text.trim().replace(" ", "");
        if (s.contains(",")) {
            s = s.replace(".", "").replace(',', '.');
        }
        try {
            return Double.parseDouble(s);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    @PostMapping("/games/{id}/fleets/{fleetId}/rename")
    public String rename(@PathVariable Long id, @PathVariable Long fleetId, @RequestParam("name") String name,
                         @AuthenticationPrincipal GamePrincipal principal, RedirectAttributes flash) {
        return back(id, flash, fleets.rename(id, principal.getUserId(), fleetId, name), "Nombre cambiado.");
    }

    private static String back(long id, RedirectAttributes flash, List<String> errors, String ok) {
        if (errors.isEmpty()) {
            flash.addFlashAttribute("message", ok);
        } else {
            flash.addFlashAttribute("errors", errors);
        }
        return "redirect:/games/" + id + "/fleets";
    }
}