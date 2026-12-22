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

/** Pestaña Flotas → Coste de naves de la herramienta (solo personal). */
@Controller
@RequestMapping("/admin/ship-costs")
public class AdminShipCostController {

    private static final String BASE = "redirect:/admin/ship-costs";

    private final AdminShipCostService costs;

    public AdminShipCostController(AdminShipCostService costs) {
        this.costs = costs;
    }

    @GetMapping({ "", "/" })
    public String index(@AuthenticationPrincipal GamePrincipal principal, Model model) {
        AdminController.requireStaff(principal);
        model.addAttribute("tab", "shipCosts");
        model.addAttribute("scPage", costs.page());
        return "admin";
    }

    @PostMapping("/{code}")
    public String save(@AuthenticationPrincipal GamePrincipal principal, @PathVariable String code,
                       @RequestParam Map<String, String> form, RedirectAttributes flash) {
        AdminController.requireStaff(principal);
        AdminController.report(flash, costs.save(code, form));
        return BASE + "#s-" + code;
    }

    @PostMapping("/{code}/draft")
    public String draft(@AuthenticationPrincipal GamePrincipal principal, @PathVariable String code,
                        RedirectAttributes flash) {
        AdminController.requireStaff(principal);
        AdminController.report(flash, costs.resetToDraft(code));
        return BASE + "#s-" + code;
    }
}