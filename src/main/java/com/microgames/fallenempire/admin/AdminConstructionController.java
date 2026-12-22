package com.microgames.fallenempire.admin;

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

/** Pestaña Economía → Construcciones de la herramienta (solo personal). */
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
        model.addAttribute("tab", "constructions");
        model.addAttribute("conPage", constructions.page());
        return "admin";
    }

    @PostMapping("/new")
    public String create(@AuthenticationPrincipal GamePrincipal principal, @RequestParam Map<String, String> form,
                         RedirectAttributes flash) {
        AdminController.requireStaff(principal);
        AdminController.report(flash, constructions.save(null, form));
        return BASE;
    }

    @PostMapping("/{code}")
    public String save(@AuthenticationPrincipal GamePrincipal principal, @PathVariable String code,
                       @RequestParam Map<String, String> form, RedirectAttributes flash) {
        AdminController.requireStaff(principal);
        AdminController.report(flash, constructions.save(code, form));
        return BASE + "#c-" + code;
    }

    @PostMapping("/{code}/delete")
    public String delete(@AuthenticationPrincipal GamePrincipal principal, @PathVariable String code,
                         RedirectAttributes flash) {
        AdminController.requireStaff(principal);
        AdminController.report(flash, constructions.delete(code));
        return BASE;
    }
}