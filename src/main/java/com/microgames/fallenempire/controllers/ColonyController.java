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
import com.microgames.fallenempire.colony.view.ColoniesView;
import com.microgames.fallenempire.colony.view.ColoniesViewService;
import com.microgames.fallenempire.colony.view.ColonyViewService;
import com.microgames.fallenempire.colony.view.ColonyViews;
import com.microgames.fallenempire.fleet.ShipyardService;
import com.microgames.fallenempire.fleet.view.ShipyardViewService;
import com.microgames.fallenempire.security.GamePrincipal;
import com.microgames.fallenempire.victory.view.StandingsViewService;

/**
 * Mis colonias (empire.html, ya con el diseño de la web de colonias) y pantalla de colonia (colony.html) de una
 * partida de colonias, con encargar y cancelar obras y naves del astillero. Solo para el dueño.
 */
@Controller
public class ColonyController {

    private final ColonyViewService views;
    private final ColoniesViewService coloniesViews;
    private final ConstructionService constructions;
    private final ShipyardViewService shipyardViews;
    private final ShipyardService shipyards;
    private final StandingsViewService standings;

    public ColonyController(ColonyViewService views, ColoniesViewService coloniesViews,
                            ConstructionService constructions, ShipyardViewService shipyardViews,
                            ShipyardService shipyards, StandingsViewService standings) {
        this.coloniesViews = coloniesViews;
        this.standings = standings;
        this.views = views;
        this.constructions = constructions;
        this.shipyardViews = shipyardViews;
        this.shipyards = shipyards;
    }

    /** Mis colonias (web de colonias): el marco común y una tarjeta por colonia, con la clasificación debajo. */
    @GetMapping("/games/{id}/empire")
    public String empire(@PathVariable Long id, @AuthenticationPrincipal GamePrincipal principal,
                         RedirectAttributes flash, Model model) {
        Optional<ColoniesView.Page> page = coloniesViews.page(id, principal.getUserId());
        if (page.isEmpty()) {
            flash.addFlashAttribute("errors", List.of("No tienes colonias en esa partida."));
            return "redirect:/games/" + id;
        }
        model.addAttribute("page", page.get());
        model.addAttribute("frame", page.get().frame());
        model.addAttribute("standings", standings.standings(id, principal.getUserId()));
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
        model.addAttribute("shipyard", shipyardViews.of(id, principal.getUserId(), colonyId).orElse(null));
        return "colony";
    }

    @PostMapping("/games/{id}/colonies/{colonyId}/build")
    public String build(@PathVariable Long id, @PathVariable Long colonyId, @RequestParam("position") int position,
                        @RequestParam("slot") int slot, @RequestParam("type") String type,
                        @AuthenticationPrincipal GamePrincipal principal, RedirectAttributes flash) {
        report(flash, constructions.order(id, principal.getUserId(), colonyId, position, slot, type), "Obra encargada.");
        return "redirect:/games/" + id + "/colonies/" + colonyId;
    }

    @PostMapping("/games/{id}/colonies/{colonyId}/ships")
    public String orderShips(@PathVariable Long id, @PathVariable Long colonyId,
                             @RequestParam("classCode") String classCode, @RequestParam("quantity") int quantity,
                             @AuthenticationPrincipal GamePrincipal principal, RedirectAttributes flash) {
        report(flash, shipyards.order(id, principal.getUserId(), colonyId, classCode, quantity), "Naves encargadas.");
        return "redirect:/games/" + id + "/colonies/" + colonyId + "#co-shipyard";
    }

    @PostMapping("/games/{id}/colonies/{colonyId}/ships/{orderId}/cancel")
    public String cancelShips(@PathVariable Long id, @PathVariable Long colonyId, @PathVariable Long orderId,
                              @AuthenticationPrincipal GamePrincipal principal, RedirectAttributes flash) {
        report(flash, shipyards.cancel(id, principal.getUserId(), orderId),
                "Pedido cancelado: se devuelve lo de las naves que faltaban.");
        return "redirect:/games/" + id + "/colonies/" + colonyId + "#co-shipyard";
    }

    @PostMapping("/games/{id}/colonies/{colonyId}/cancel/{constructionId}")
    public String cancel(@PathVariable Long id, @PathVariable Long colonyId, @PathVariable Long constructionId,
                         @AuthenticationPrincipal GamePrincipal principal, RedirectAttributes flash) {
        report(flash, constructions.cancel(id, principal.getUserId(), constructionId),
                "Obra cancelada: se devuelve su coste.");
        return "redirect:/games/" + id + "/colonies/" + colonyId;
    }

    @PostMapping("/games/{id}/colonies/{colonyId}/buildings/{buildingId}/allocation")
    public String allocate(@PathVariable Long id, @PathVariable Long colonyId, @PathVariable Long buildingId,
                           @RequestParam java.util.Map<String, String> form,
                           @AuthenticationPrincipal GamePrincipal principal, RedirectAttributes flash) {
        java.util.Map<String, Integer> percents = new java.util.LinkedHashMap<>();
        for (var e : form.entrySet()) {
            if (e.getKey().startsWith(SHARE_PREFIX)) {
                try {
                    percents.put(e.getKey().substring(SHARE_PREFIX.length()),
                            e.getValue().isBlank() ? 0 : Integer.parseInt(e.getValue().strip()));
                } catch (NumberFormatException ex) {
                    report(flash, List.of("Cada parte es un número entero de 0 a 100."), "");
                    return "redirect:/games/" + id + "/colonies/" + colonyId;
                }
            }
        }
        report(flash, constructions.allocate(id, principal.getUserId(), colonyId, buildingId, percents),
                "Reparto guardado.");
        return "redirect:/games/" + id + "/colonies/" + colonyId;
    }

    /** Prefijo de los campos del reparto: {@code share_<receta>}. */
    static final String SHARE_PREFIX = "share_";

    private static void report(RedirectAttributes flash, List<String> errors, String ok) {
        if (errors.isEmpty()) {
            flash.addFlashAttribute("message", ok);
        } else {
            flash.addFlashAttribute("errors", errors);
        }
    }
}