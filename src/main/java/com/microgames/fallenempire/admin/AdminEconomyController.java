package com.microgames.fallenempire.admin;

import java.util.Map;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.microgames.fallenempire.security.GamePrincipal;

/** Pestaña Economía → Producción y precios de la herramienta (solo personal). */
@Controller
@RequestMapping("/admin/economy")
public class AdminEconomyController {

    private static final String BASE = "redirect:/admin/economy";

    private final AdminEconomyService economy;

    public AdminEconomyController(AdminEconomyService economy) {
        this.economy = economy;
    }

    @GetMapping({ "", "/" })
    public String index(@AuthenticationPrincipal GamePrincipal principal, Model model) {
        AdminController.requireStaff(principal);
        model.addAttribute("tab", "economy");
        model.addAttribute("ecoPage", economy.page());
        return "admin";
    }

    @PostMapping("/raw")
    public String raw(@AuthenticationPrincipal GamePrincipal principal, @RequestParam Map<String, String> form,
                      RedirectAttributes flash) {
        AdminController.requireStaff(principal);
        AdminController.report(flash, economy.saveRaw(form));
        return BASE + "#eco-raw";
    }

    @PostMapping("/recipes")
    public String recipes(@AuthenticationPrincipal GamePrincipal principal, @RequestParam Map<String, String> form,
                          RedirectAttributes flash) {
        AdminController.requireStaff(principal);
        AdminController.report(flash, economy.saveRecipes(form));
        return BASE + "#eco-recipes";
    }

    @PostMapping("/extraction")
    public String extraction(@AuthenticationPrincipal GamePrincipal principal, @RequestParam Map<String, String> form,
                             RedirectAttributes flash) {
        AdminController.requireStaff(principal);
        AdminController.report(flash, economy.saveExtraction(form));
        return BASE + "#eco-extraction";
    }

    @PostMapping("/needs")
    public String needs(@AuthenticationPrincipal GamePrincipal principal, @RequestParam Map<String, String> form,
                        RedirectAttributes flash) {
        AdminController.requireStaff(principal);
        AdminController.report(flash, economy.saveNeeds(form));
        return BASE + "#eco-needs";
    }
}