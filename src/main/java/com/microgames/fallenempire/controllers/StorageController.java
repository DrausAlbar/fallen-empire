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

import com.microgames.fallenempire.colony.StorageService;
import com.microgames.fallenempire.colony.view.ColonyFrameService;
import com.microgames.fallenempire.colony.view.DomainFrame;
import com.microgames.fallenempire.colony.view.DomainFrameService;
import com.microgames.fallenempire.colony.view.DomainNav;
import com.microgames.fallenempire.colony.view.DomainSides;
import com.microgames.fallenempire.colony.view.StorageTotalViewService;
import com.microgames.fallenempire.colony.view.StorageView;
import com.microgames.fallenempire.colony.view.StorageViewService;
import com.microgames.fallenempire.security.GamePrincipal;

/**
 * Almacenes: los de todo el dominio (storage-total.html) y el de cada colonia, donde se reparte su espacio (storage.html).
 * Solo para el dueño.
 */
@Controller
public class StorageController {

    private final StorageViewService views;
    private final StorageTotalViewService totals;
    private final StorageService storage;
    private final DomainFrameService frames;
    private final ColonyFrameService colonyFrames;
    private final DomainSides sides;

    public StorageController(StorageViewService views, StorageTotalViewService totals, StorageService storage,
                             DomainFrameService frames, ColonyFrameService colonyFrames, DomainSides sides) {
        this.colonyFrames = colonyFrames;
        this.sides = sides;
        this.totals = totals;
        this.views = views;
        this.storage = storage;
        this.frames = frames;
    }

    /** Los almacenes de todo el dominio. */
    @GetMapping("/games/{id}/storage")
    public String total(@PathVariable Long id, @AuthenticationPrincipal GamePrincipal principal,
                        RedirectAttributes flash, Model model) {
        Optional<DomainFrameService.Owner> owner = frames.owner(id, principal.getUserId());
        if (owner.isEmpty()) {
            flash.addFlashAttribute("errors", List.of("No tienes colonias en esa partida."));
            return "redirect:/games/" + id;
        }
        model.addAttribute("page", totals.page(owner.get()));
        model.addAttribute("frame", frames.general(owner.get(), DomainNav.Page.STORAGE,
                sides.resources(owner.get(), DomainNav.Page.STORAGE)));
        return "storage-total";
    }

    /** El almacén de una colonia (el de una luna es el de su planeta). */
    @GetMapping("/games/{id}/storage/{colonyId}")
    public String page(@PathVariable Long id, @PathVariable Long colonyId,
                       @AuthenticationPrincipal GamePrincipal principal, RedirectAttributes flash, Model model) {
        Optional<DomainFrameService.Owner> owner = frames.owner(id, principal.getUserId());
        Optional<StorageView.Page> page = owner.flatMap(o -> views.page(o, colonyId));
        Optional<DomainFrame> frame = page.flatMap(p -> colonyFrames.frame(id, principal.getUserId(), p.colonyId(),
                DomainSides.ColonySection.STORAGE));
        if (page.isEmpty() || frame.isEmpty()) {
            flash.addFlashAttribute("errors", List.of("Ese almacén no es tuyo."));
            return "redirect:/games/" + id + (owner.isEmpty() ? "" : "/storage");
        }
        model.addAttribute("page", page.get());
        model.addAttribute("frame", frame.get());
        return "storage";
    }

    /** Sube ({@code more}) o baja ({@code less}) el límite del recurso que lleva el botón. */
    @PostMapping("/games/{id}/storage/{colonyId}/limit")
    public String limit(@PathVariable Long id, @PathVariable Long colonyId, @RequestParam("step") int step,
                        @RequestParam(name = "more", required = false) String more,
                        @RequestParam(name = "less", required = false) String less,
                        @AuthenticationPrincipal GamePrincipal principal, RedirectAttributes flash) {
        boolean up = more != null;
        String code = up ? more : String.valueOf(less);
        report(flash, storage.change(id, principal.getUserId(), colonyId, code, step, up), "Límite cambiado.");
        return back(id, colonyId);
    }

    /** Reparte el espacio libre de un tipo entre los recursos que lo usan. */
    @PostMapping("/games/{id}/storage/{colonyId}/share")
    public String share(@PathVariable Long id, @PathVariable Long colonyId, @RequestParam("type") String type,
                        @AuthenticationPrincipal GamePrincipal principal, RedirectAttributes flash) {
        report(flash, storage.share(id, principal.getUserId(), colonyId, type), "Espacio repartido.");
        return back(id, colonyId);
    }

    /** Hasta dónde se llena una reserva antes que el almacén. */
    @PostMapping("/games/{id}/storage/{colonyId}/goal")
    public String goal(@PathVariable Long id, @PathVariable Long colonyId, @RequestParam("resource") String resource,
                       @RequestParam("goal") int goal, @AuthenticationPrincipal GamePrincipal principal,
                       RedirectAttributes flash) {
        report(flash, storage.goal(id, principal.getUserId(), colonyId, resource, goal), "Reserva cambiada.");
        return back(id, colonyId);
    }

    /** Quita de la lista un recurso que está a 0 y no se espera. */
    @PostMapping("/games/{id}/storage/{colonyId}/remove")
    public String remove(@PathVariable Long id, @PathVariable Long colonyId, @RequestParam("resource") String resource,
                         @AuthenticationPrincipal GamePrincipal principal, RedirectAttributes flash) {
        report(flash, storage.remove(id, principal.getUserId(), colonyId, resource), "Recurso quitado de la lista.");
        return back(id, colonyId);
    }

    private static String back(long id, long colonyId) {
        return "redirect:/games/" + id + "/storage/" + colonyId;
    }

    private static void report(RedirectAttributes flash, List<String> errors, String ok) {
        if (errors.isEmpty()) {
            flash.addFlashAttribute("message", ok);
        } else {
            flash.addFlashAttribute("errors", errors);
        }
    }
}
