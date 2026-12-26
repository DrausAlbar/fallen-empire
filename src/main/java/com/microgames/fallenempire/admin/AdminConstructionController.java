package com.microgames.fallenempire.admin;

import java.util.List;
import java.util.Map;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.microgames.fallenempire.security.GamePrincipal;

/**
 * Pestaña Economía → Construcciones de la herramienta (solo personal): el árbol de edificios arriba y, debajo, el elegido
 * ({@code /{code}}) o la ficha en blanco ({@code /new}).
 */
@Controller
@RequestMapping("/admin/constructions")
public class AdminConstructionController {

    private static final String BASE = "redirect:/admin/constructions";

    private final AdminConstructionService constructions;

    public AdminConstructionController(AdminConstructionService constructions) {
        this.constructions = constructions;
    }

    @GetMapping({ "", "/" })
    public String index(@AuthenticationPrincipal GamePrincipal principal, Model model) {
        AdminController.requireStaff(principal);
        AdminConstructionService.Page page = constructions.page();
        return show(model, page, AdminConstructionService.first(page).orElse(null));
    }

    @GetMapping("/new")
    public String blank(@AuthenticationPrincipal GamePrincipal principal, Model model) {
        AdminController.requireStaff(principal);
        return show(model, constructions.page(), null);
    }

    @GetMapping("/{code}")
    public String detail(@AuthenticationPrincipal GamePrincipal principal, @PathVariable String code, Model model) {
        AdminController.requireStaff(principal);
        AdminConstructionService.Page page = constructions.page();
        return page.row(code) == null ? BASE : show(model, page, code);
    }

    /** La página con esa construcción elegida, o con la ficha en blanco ({@code code} nulo). */
    private String show(Model model, AdminConstructionService.Page page, String code) {
        model.addAttribute("tab", "constructions");
        model.addAttribute("conPage", page);
        model.addAttribute("conRow", code == null ? null : page.row(code));
        model.addAttribute("conSheet", code == null ? null : constructions.sheet(code).orElse(null));
        return "admin";
    }

    @PostMapping("/new")
    public String create(@AuthenticationPrincipal GamePrincipal principal, @RequestParam Map<String, String> form,
                         RedirectAttributes flash) {
        AdminController.requireStaff(principal);
        List<String> errors = constructions.save(null, form);
        AdminController.report(flash, errors);
        return errors.isEmpty() ? BASE + "/" + form.getOrDefault("code", "").trim().toUpperCase() : BASE + "/new";
    }

    @PostMapping("/{code}")
    public String save(@AuthenticationPrincipal GamePrincipal principal, @PathVariable String code,
                       @RequestParam Map<String, String> form, RedirectAttributes flash) {
        AdminController.requireStaff(principal);
        AdminController.report(flash, constructions.save(code, form));
        return BASE + "/" + code;
    }

    @PostMapping("/{code}/delete")
    public String delete(@AuthenticationPrincipal GamePrincipal principal, @PathVariable String code,
                         RedirectAttributes flash) {
        AdminController.requireStaff(principal);
        List<String> errors = constructions.delete(code);
        AdminController.report(flash, errors);
        return errors.isEmpty() ? BASE : BASE + "/" + code;
    }
}