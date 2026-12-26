package com.microgames.fallenempire.controllers;

import java.util.List;
import java.util.Optional;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.microgames.fallenempire.colony.view.DomainSides;
import com.microgames.fallenempire.colony.view.DomainView;
import com.microgames.fallenempire.colony.view.DomainViewService;
import com.microgames.fallenempire.colony.view.SummaryView;
import com.microgames.fallenempire.colony.view.SummaryViewService;
import com.microgames.fallenempire.colony.view.SystemView;
import com.microgames.fallenempire.colony.view.SystemViewService;
import com.microgames.fallenempire.game.engine.EmpireLog;
import com.microgames.fallenempire.security.GamePrincipal;

/**
 * Páginas de la web de colonias que miran todo el dominio del jugador (docs/web-colonias.md): Sectores (domain.html:
 * los sectores con colonias, sus sistemas y planetas), Sistemas (systems.html: los que tienen colonias), Resumen
 * (summary.html: registro, combates y ataques, comercio y rutas, avisos de los sectores; una dirección por sección) y la
 * página de cada sistema (system.html: sus planetas, colonias, flotas y saltos). Solo para quien tiene dominio en la
 * partida.
 */
@Controller
public class DomainController {

    private final DomainViewService domains;
    private final SummaryViewService summaries;
    private final SystemViewService systems;
    private final EmpireLog log;

    public DomainController(DomainViewService domains, SummaryViewService summaries, SystemViewService systems,
                            EmpireLog log) {
        this.log = log;
        this.domains = domains;
        this.summaries = summaries;
        this.systems = systems;
    }

    @GetMapping("/games/{id}/domain")
    public String domain(@PathVariable Long id, @AuthenticationPrincipal GamePrincipal principal,
                         RedirectAttributes flash, Model model) {
        Optional<DomainView.Page> page = domains.page(id, principal.getUserId());
        if (page.isEmpty()) {
            flash.addFlashAttribute("errors", List.of("No tienes colonias en esa partida."));
            return "redirect:/games/" + id;
        }
        model.addAttribute("page", page.get());
        model.addAttribute("frame", page.get().frame());
        return "domain";
    }

    @GetMapping("/games/{id}/systems")
    public String systems(@PathVariable Long id, @AuthenticationPrincipal GamePrincipal principal,
                          RedirectAttributes flash, Model model) {
        Optional<DomainView.SystemsPage> page = domains.systems(id, principal.getUserId());
        if (page.isEmpty()) {
            flash.addFlashAttribute("errors", List.of("No tienes colonias en esa partida."));
            return "redirect:/games/" + id;
        }
        model.addAttribute("page", page.get());
        model.addAttribute("frame", page.get().frame());
        return "systems";
    }

    /** El registro es la primera sección del Resumen. */
    @GetMapping("/games/{id}/log")
    public String log(@PathVariable Long id) {
        return "redirect:/games/" + id + "/summary";
    }

    /** Una sección del Resumen (sin sección, el registro). Al abrir el registro, sus sucesos quedan vistos. */
    @GetMapping({ "/games/{id}/summary", "/games/{id}/summary/{section}" })
    public String summary(@PathVariable Long id, @PathVariable(name = "section", required = false) String path,
                          @AuthenticationPrincipal GamePrincipal principal, RedirectAttributes flash, Model model) {
        Optional<DomainSides.SummarySection> section = DomainSides.SummarySection.of(path == null ? "" : path);
        if (section.isEmpty()) {
            return "redirect:/games/" + id + "/summary";
        }
        Optional<SummaryView.Page> page = summaries.page(id, principal.getUserId(), section.get());
        if (page.isEmpty()) {
            flash.addFlashAttribute("errors", List.of("No tienes colonias en esa partida."));
            return "redirect:/games/" + id;
        }
        model.addAttribute("page", page.get());
        model.addAttribute("frame", page.get().frame());
        if (section.get() == DomainSides.SummarySection.LOG) {
            model.addAttribute("lines", log.readAll(id, principal.getUserId()).orElse(List.of()));
        }
        return "summary";
    }

    @GetMapping("/games/{id}/systems/{systemId}")
    public String system(@PathVariable Long id, @PathVariable Long systemId,
                         @AuthenticationPrincipal GamePrincipal principal, RedirectAttributes flash, Model model) {
        Optional<SystemView.Page> page = systems.page(id, systemId, principal.getUserId());
        if (page.isEmpty()) {
            flash.addFlashAttribute("errors", List.of("Ese sistema no está en tu partida."));
            return "redirect:/games/" + id + "/systems";
        }
        model.addAttribute("page", page.get());
        model.addAttribute("frame", page.get().frame());
        return "system";
    }
}
