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

import com.microgames.fallenempire.security.GamePrincipal;

/**
 * Pestaña Recursos de la herramienta (solo personal): el catálogo de economía. Listado por nivel, ficha de cada
 * recurso con su cadena y su formulario (crear, editar, borrar), edificios de producción y grupos de mercado. Un
 * formulario de recurso con errores se vuelve a mostrar con lo escrito; los demás, tras redirigir.
 */
@Controller
@RequestMapping("/admin/resources")
public class AdminResourceController {

    private static final String VIEW = "admin";
    private static final String BASE = "redirect:/admin/resources";

    private final AdminResourceService resources;

    public AdminResourceController(AdminResourceService resources) {
        this.resources = resources;
    }

    // ---------- Recursos ----------

    @GetMapping({ "", "/" })
    public String index(@AuthenticationPrincipal GamePrincipal principal, Model model) {
        AdminController.requireStaff(principal);
        page(model, "index");
        model.addAttribute("resIndex", resources.index());
        return VIEW;
    }

    @GetMapping("/new")
    public String newResource(@AuthenticationPrincipal GamePrincipal principal, Model model) {
        AdminController.requireStaff(principal);
        editPage(model, null, resources.newForm());
        return VIEW;
    }

    @PostMapping("/new")
    public String create(@AuthenticationPrincipal GamePrincipal principal, @RequestParam Map<String, String> form,
                         Model model, RedirectAttributes flash) {
        AdminController.requireStaff(principal);
        AdminResourceService.SaveResult r = resources.save(null, form);
        if (!r.errors().isEmpty()) {
            model.addAttribute("errors", r.errors());
            editPage(model, null, resources.echo(r.code(), true, form));
            return VIEW;
        }
        AdminController.report(flash, List.of());
        return BASE + "/" + r.code();
    }

    @GetMapping("/{code}")
    public String resource(@AuthenticationPrincipal GamePrincipal principal, @PathVariable String code, Model model) {
        AdminController.requireStaff(principal);
        ResourceViews.Detail detail = resources.detail(code);
        if (detail == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        editPage(model, detail, resources.form(code));
        return VIEW;
    }

    @PostMapping("/{code}")
    public String save(@AuthenticationPrincipal GamePrincipal principal, @PathVariable String code,
                       @RequestParam Map<String, String> form, Model model, RedirectAttributes flash) {
        AdminController.requireStaff(principal);
        ResourceViews.Detail detail = resources.detail(code);
        if (detail == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        AdminResourceService.SaveResult r = resources.save(code, form);
        if (!r.errors().isEmpty()) {
            model.addAttribute("errors", r.errors());
            editPage(model, detail, resources.echo(code, false, form));
            return VIEW;
        }
        AdminController.report(flash, List.of());
        return BASE + "/" + code;
    }

    @PostMapping("/{code}/delete")
    public String delete(@AuthenticationPrincipal GamePrincipal principal, @PathVariable String code,
                         RedirectAttributes flash) {
        AdminController.requireStaff(principal);
        List<String> errors = resources.delete(code);
        AdminController.report(flash, errors);
        return errors.isEmpty() ? BASE : BASE + "/" + code;
    }

    // ---------- Edificios de producción ----------

    @GetMapping("/buildings")
    public String buildings(@AuthenticationPrincipal GamePrincipal principal, Model model) {
        AdminController.requireStaff(principal);
        page(model, "buildings");
        model.addAttribute("resBuildings", resources.buildings());
        return VIEW;
    }

    @PostMapping("/buildings/new")
    public String createBuilding(@AuthenticationPrincipal GamePrincipal principal,
                                 @RequestParam Map<String, String> form, RedirectAttributes flash) {
        AdminController.requireStaff(principal);
        AdminController.report(flash, resources.saveBuilding(null, form));
        return BASE + "/buildings";
    }

    @PostMapping("/buildings/{code}")
    public String saveBuilding(@AuthenticationPrincipal GamePrincipal principal, @PathVariable String code,
                               @RequestParam Map<String, String> form, RedirectAttributes flash) {
        AdminController.requireStaff(principal);
        AdminController.report(flash, resources.saveBuilding(code, form));
        return BASE + "/buildings";
    }

    @PostMapping("/buildings/{code}/delete")
    public String deleteBuilding(@AuthenticationPrincipal GamePrincipal principal, @PathVariable String code,
                                 RedirectAttributes flash) {
        AdminController.requireStaff(principal);
        AdminController.report(flash, resources.deleteBuilding(code));
        return BASE + "/buildings";
    }

    // ---------- Grupos de mercado ----------

    @GetMapping("/markets")
    public String markets(@AuthenticationPrincipal GamePrincipal principal, Model model) {
        AdminController.requireStaff(principal);
        page(model, "markets");
        model.addAttribute("resMarkets", resources.marketGroups());
        return VIEW;
    }

    @PostMapping("/markets/new")
    public String createMarket(@AuthenticationPrincipal GamePrincipal principal,
                               @RequestParam Map<String, String> form, RedirectAttributes flash) {
        AdminController.requireStaff(principal);
        AdminController.report(flash, resources.saveMarketGroup(null, form));
        return BASE + "/markets";
    }

    @PostMapping("/markets/{code}")
    public String saveMarket(@AuthenticationPrincipal GamePrincipal principal, @PathVariable String code,
                             @RequestParam Map<String, String> form, RedirectAttributes flash) {
        AdminController.requireStaff(principal);
        AdminController.report(flash, resources.saveMarketGroup(code, form));
        return BASE + "/markets";
    }

    @PostMapping("/markets/{code}/delete")
    public String deleteMarket(@AuthenticationPrincipal GamePrincipal principal, @PathVariable String code,
                               RedirectAttributes flash) {
        AdminController.requireStaff(principal);
        AdminController.report(flash, resources.deleteMarketGroup(code));
        return BASE + "/markets";
    }

    // ---------- Piezas ----------

    private static void page(Model model, String view) {
        model.addAttribute("tab", "resources");
        model.addAttribute("resView", view);
    }

    private void editPage(Model model, ResourceViews.Detail detail, ResourceViews.Form form) {
        page(model, detail == null ? "new" : "detail");
        model.addAttribute("resDetail", detail);
        model.addAttribute("resForm", form);
        model.addAttribute("resChoices", resources.choices());
    }
}
