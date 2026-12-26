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

import com.microgames.fallenempire.colony.ConstructionService;
import com.microgames.fallenempire.colony.WorkforceService;
import com.microgames.fallenempire.colony.view.ColonyFrameService;
import com.microgames.fallenempire.colony.view.ColoniesView;
import com.microgames.fallenempire.colony.view.ColoniesViewService;
import com.microgames.fallenempire.colony.view.ColonyViewService;
import com.microgames.fallenempire.colony.view.ColonyViews;
import com.microgames.fallenempire.colony.view.DomainFrame;
import com.microgames.fallenempire.colony.view.DomainSides;
import com.microgames.fallenempire.fleet.ShipyardService;
import com.microgames.fallenempire.fleet.view.ShipyardViewService;
import com.microgames.fallenempire.security.GamePrincipal;
import com.microgames.fallenempire.victory.view.StandingsViewService;

/**
 * Colonias (empire.html) y pantalla de colonia (colony.html), con el marco de la web de colonias, de una
 * partida de colonias, con encargar y cancelar obras y naves del astillero. Solo para el dueño.
 */
@Controller
public class ColonyController {

    private final ColonyViewService views;
    private final ColoniesViewService coloniesViews;
    private final ConstructionService constructions;
    private final WorkforceService workforce;
    private final ShipyardViewService shipyardViews;
    private final ShipyardService shipyards;
    private final StandingsViewService standings;
    private final ColonyFrameService colonyFrames;

    public ColonyController(ColonyViewService views, ColoniesViewService coloniesViews,
                            ConstructionService constructions, ShipyardViewService shipyardViews,
                            ShipyardService shipyards, StandingsViewService standings,
                            ColonyFrameService colonyFrames, WorkforceService workforce) {
        this.workforce = workforce;
        this.colonyFrames = colonyFrames;
        this.coloniesViews = coloniesViews;
        this.standings = standings;
        this.views = views;
        this.constructions = constructions;
        this.shipyardViews = shipyardViews;
        this.shipyards = shipyards;
    }

    /** Colonias (web de colonias): el marco común y una tarjeta por colonia, con la clasificación debajo. */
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
        Optional<DomainFrame> frame = colonyFrames.frame(id, principal.getUserId(), colonyId,
                DomainSides.ColonySection.PLANET);
        if (page.isEmpty() || frame.isEmpty()) {
            flash.addFlashAttribute("errors", List.of("Esa colonia no es tuya."));
            return "redirect:/games/" + id + "/empire";
        }
        model.addAttribute("page", page.get());
        model.addAttribute("frame", frame.get());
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
                "Obra cancelada: se devuelve lo que costó.");
        return "redirect:/games/" + id + "/colonies/" + colonyId;
    }

    /** Demuele el último nivel de un edificio. */
    @PostMapping("/games/{id}/colonies/{colonyId}/buildings/{buildingId}/demolish")
    public String demolish(@PathVariable Long id, @PathVariable Long colonyId, @PathVariable Long buildingId,
                           @AuthenticationPrincipal GamePrincipal principal, RedirectAttributes flash) {
        report(flash, constructions.demolish(id, principal.getUserId(), colonyId, buildingId), "Demolición encargada.");
        return "redirect:/games/" + id + "/colonies/" + colonyId;
    }

    @PostMapping("/games/{id}/colonies/{colonyId}/buildings/{buildingId}/specialization")
    public String specialize(@PathVariable Long id, @PathVariable Long colonyId, @PathVariable Long buildingId,
                             @RequestParam("choice") String choice,
                             @AuthenticationPrincipal GamePrincipal principal, RedirectAttributes flash) {
        report(flash, constructions.specialize(id, principal.getUserId(), colonyId, buildingId, choice),
                "Especialización elegida.");
        return "redirect:/games/" + id + "/colonies/" + colonyId;
    }

    /** Grupos de trabajadores de un edificio: un número los fija; {@value #AUTOMATIC}, los deja solos. */
    @PostMapping("/games/{id}/colonies/{colonyId}/buildings/{buildingId}/workers")
    public String workers(@PathVariable Long id, @PathVariable Long colonyId, @PathVariable Long buildingId,
                          @RequestParam("groups") String groups,
                          @AuthenticationPrincipal GamePrincipal principal, RedirectAttributes flash) {
        boolean automatic = AUTOMATIC.equals(groups);
        try {
            Integer wanted = automatic ? null : Integer.valueOf(groups.strip());
            report(flash, workforce.assign(id, principal.getUserId(), colonyId, buildingId, wanted),
                    automatic ? "Los trabajadores de ese edificio se asignan solos." : "Trabajadores asignados.");
        } catch (NumberFormatException e) {
            report(flash, List.of("Los grupos de trabajadores son un número entero."), "");
        }
        return card(id, colonyId, buildingId);
    }

    /**
     * Un grupo más ({@code more}) o menos ({@code less}) en una receta. El formulario lleva los grupos de todas las
     * recetas que veía el jugador ({@code crew_<receta>}): se fijan esos con el cambio.
     */
    @PostMapping("/games/{id}/colonies/{colonyId}/buildings/{buildingId}/crews")
    public String crews(@PathVariable Long id, @PathVariable Long colonyId, @PathVariable Long buildingId,
                        @RequestParam Map<String, String> form,
                        @AuthenticationPrincipal GamePrincipal principal, RedirectAttributes flash) {
        try {
            Map<String, Integer> groups = new LinkedHashMap<>();
            form.forEach((field, value) -> {
                if (field.startsWith(CREW_PREFIX)) {
                    groups.put(field.substring(CREW_PREFIX.length()), Integer.valueOf(value.strip()));
                }
            });
            change(groups, form.get("more"), 1);
            change(groups, form.get("less"), -1);
            report(flash, workforce.assignRecipes(id, principal.getUserId(), colonyId, buildingId, groups),
                    "Trabajadores asignados.");
        } catch (NumberFormatException e) {
            report(flash, List.of("Los grupos de trabajadores son un número entero."), "");
        }
        return card(id, colonyId, buildingId);
    }

    private static void change(Map<String, Integer> groups, String recipe, int by) {
        if (recipe != null) {
            groups.merge(recipe, by, Integer::sum);
        }
    }

    /** La página de la colonia, en la tarjeta de ese edificio. */
    private static String card(long id, long colonyId, long buildingId) {
        return "redirect:/games/" + id + "/colonies/" + colonyId + "#co-e-" + buildingId;
    }

    static final String AUTOMATIC = "auto";

    /** Prefijo de los grupos de cada receta: {@code crew_<receta>}. */
    static final String CREW_PREFIX = "crew_";

    private static void report(RedirectAttributes flash, List<String> errors, String ok) {
        if (errors.isEmpty()) {
            flash.addFlashAttribute("message", ok);
        } else {
            flash.addFlashAttribute("errors", errors);
        }
    }
}