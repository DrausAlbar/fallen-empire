package com.microgames.fallenempire.admin;

import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.microgames.fallenempire.map.catalog.PlaceKind;
import com.microgames.fallenempire.map.catalog.WeightTable;
import com.microgames.fallenempire.security.GamePrincipal;

/**
 * Pestaña Lugares de la herramienta (solo personal): el catálogo de lugares del modo colonias. Un resumen con la
 * cascada de probabilidades, una vista previa de mapas de muestra y una página por catálogo con sus fichas (crear, editar, borrar) y sus tablas de
 * porcentajes. Tras guardar se vuelve a la ficha o a la tabla tocada.
 */
@Controller
@RequestMapping("/admin/places")
public class AdminPlaceController {

    private static final String VIEW = "admin";
    private static final String BASE = "redirect:/admin/places";

    private final AdminPlaceService places;

    public AdminPlaceController(AdminPlaceService places) {
        this.places = places;
    }

    @GetMapping({ "", "/" })
    public String summary(@AuthenticationPrincipal GamePrincipal principal, Model model) {
        AdminController.requireStaff(principal);
        page(model, "summary");
        model.addAttribute("plcSummary", places.summary());
        return VIEW;
    }

    /** Vista previa de un mapa de muestra (cada visita genera otro). */
    @GetMapping("/preview")
    public String preview(@AuthenticationPrincipal GamePrincipal principal,
                          @RequestParam(required = false) String template,
                          @RequestParam(required = false) Integer players, Model model) {
        AdminController.requireStaff(principal);
        page(model, "preview");
        model.addAttribute("plcPreview", places.preview(template, players));
        return VIEW;
    }

    @GetMapping("/{slug}")
    public String kind(@AuthenticationPrincipal GamePrincipal principal, @PathVariable String slug, Model model) {
        AdminController.requireStaff(principal);
        PlaceViews.KindPage page = places.page(PlaceKind.fromSlug(slug));
        if (page == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        page(model, slug);
        model.addAttribute("plcPage", page);
        return VIEW;
    }

    @PostMapping("/{slug}/new")
    public String create(@AuthenticationPrincipal GamePrincipal principal, @PathVariable String slug,
                         @RequestParam Map<String, String> form, RedirectAttributes flash) {
        AdminController.requireStaff(principal);
        PlaceKind kind = kind(slug);
        List<String> errors = places.create(kind, form);
        AdminController.report(flash, errors);
        return BASE + "/" + slug + (errors.isEmpty() ? "" : "#nuevo");
    }

    @PostMapping("/weights/{table}")
    public String saveWeights(@AuthenticationPrincipal GamePrincipal principal, @PathVariable String table,
                              @RequestParam Map<String, String> form, RedirectAttributes flash) {
        AdminController.requireStaff(principal);
        WeightTable t;
        try {
            t = WeightTable.valueOf(table);
        } catch (IllegalArgumentException e) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        AdminController.report(flash, places.saveWeights(t, form));
        return BASE + "/" + t.getRows().getSlug() + "#" + t.name();
    }

    @PostMapping("/{slug}/{code}")
    public String save(@AuthenticationPrincipal GamePrincipal principal, @PathVariable String slug,
                       @PathVariable String code, @RequestParam Map<String, String> form, RedirectAttributes flash) {
        AdminController.requireStaff(principal);
        AdminController.report(flash, places.save(kind(slug), code, form));
        return BASE + "/" + slug + "#" + code;
    }

    @PostMapping("/{slug}/{code}/delete")
    public String delete(@AuthenticationPrincipal GamePrincipal principal, @PathVariable String slug,
                         @PathVariable String code, RedirectAttributes flash) {
        AdminController.requireStaff(principal);
        List<String> errors = places.delete(kind(slug), code);
        AdminController.report(flash, errors);
        return BASE + "/" + slug + (errors.isEmpty() ? "" : "#" + code);
    }

    // ---------- Piezas ----------

    private void page(Model model, String view) {
        model.addAttribute("tab", "places");
        model.addAttribute("plcView", view);
        model.addAttribute("plcNav", places.nav());
    }

    private static PlaceKind kind(String slug) {
        PlaceKind kind = PlaceKind.fromSlug(slug);
        if (kind == null || kind == PlaceKind.RESOURCE) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        return kind;
    }
}
