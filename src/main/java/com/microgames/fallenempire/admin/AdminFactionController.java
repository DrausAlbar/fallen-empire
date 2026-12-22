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

/** Pestaña Mapa → Facciones de la herramienta (solo personal). */
@Controller
@RequestMapping("/admin/factions")
public class AdminFactionController {

    private static final String BASE = "redirect:/admin/factions";

    private final AdminFactionService factions;

    public AdminFactionController(AdminFactionService factions) {
        this.factions = factions;
    }

    @GetMapping({ "", "/" })
    public String index(@AuthenticationPrincipal GamePrincipal principal, Model model) {
        AdminController.requireStaff(principal);
        model.addAttribute("tab", "factions");
        model.addAttribute("fcPage", factions.page());
        return "admin";
    }

    @PostMapping("/{code}")
    public String save(@AuthenticationPrincipal GamePrincipal principal, @PathVariable String code,
                       @RequestParam Map<String, String> form, RedirectAttributes flash) {
        AdminController.requireStaff(principal);
        AdminController.report(flash, factions.save(code, form));
        return BASE + "#f-" + code;
    }
}