package com.microgames.fallenempire.admin;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import com.microgames.fallenempire.security.GamePrincipal;

/** Pestaña Flotas → Combate automático de la herramienta (solo personal): calibración contra el duelo táctico. */
@Controller
@RequestMapping("/admin/auto-combat")
public class AdminAutoCombatController {

    private final AdminAutoCombatService service;

    public AdminAutoCombatController(AdminAutoCombatService service) {
        this.service = service;
    }

    @GetMapping({ "", "/" })
    public String index(@AuthenticationPrincipal GamePrincipal principal, Model model,
                        @RequestParam(required = false) String a, @RequestParam(defaultValue = "10") int na,
                        @RequestParam(required = false) String b, @RequestParam(defaultValue = "10") int nb,
                        @RequestParam(defaultValue = "0") int distance) {
        AdminController.requireStaff(principal);
        model.addAttribute("tab", "autoCombat");
        AdminAutoCombatService.Form form = a == null || b == null ? null
                : new AdminAutoCombatService.Form(a, na, b, nb, distance);
        model.addAttribute("acPage", service.page(form));
        return "admin";
    }
}
