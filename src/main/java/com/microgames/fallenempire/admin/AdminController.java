package com.microgames.fallenempire.admin;

import com.microgames.fallenempire.battle.combat.IntelLevel;
import com.microgames.fallenempire.broadcast.BroadcastKind;
import com.microgames.fallenempire.broadcast.BroadcastService;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.List;
import java.util.Map;

import com.microgames.fallenempire.battle.entities.Weapon;
import com.microgames.fallenempire.security.GamePrincipal;

/**
 * Herramienta de administración (solo personal: moderadores y masters). Fichas para evaluar el
 * equilibrio (naves, armas, equipamiento y mecánicas); las naves, las armas y el equipamiento se pueden editar. SecurityConfig ya deniega /admin a los demás; aquí
 * se comprueba de nuevo y se responde 404.
 */
@Controller
@RequestMapping("/admin")
public class AdminController {

    private final AdminCatalogService catalog;
    private final AdminEditService edit;
    private final AdminCardSamples cardSamples;
    private final BroadcastService broadcasts;

    public AdminController(AdminCatalogService catalog, AdminEditService edit, AdminCardSamples cardSamples,
                           BroadcastService broadcasts) {
        this.catalog = catalog;
        this.edit = edit;
        this.cardSamples = cardSamples;
        this.broadcasts = broadcasts;
    }

    // ---------- Línea de emisiones ----------

    @GetMapping("/broadcast")
    public String broadcast(@AuthenticationPrincipal GamePrincipal principal, Model model) {
        requireStaff(principal);
        model.addAttribute("tab", "broadcast");
        model.addAttribute("broadcasts", broadcasts.rows());
        model.addAttribute("broadcastKinds", BroadcastKind.values());
        return "admin";
    }

    @PostMapping("/broadcast")
    public String createBroadcast(@AuthenticationPrincipal GamePrincipal principal,
                                  @RequestParam Map<String, String> form, RedirectAttributes flash) {
        requireStaff(principal);
        report(flash, broadcasts.save(null, form));
        return "redirect:/admin/broadcast";
    }

    @PostMapping("/broadcast/{id}")
    public String saveBroadcast(@AuthenticationPrincipal GamePrincipal principal, @PathVariable Long id,
                                @RequestParam Map<String, String> form, RedirectAttributes flash) {
        requireStaff(principal);
        report(flash, broadcasts.save(id, form));
        return "redirect:/admin/broadcast";
    }

    @PostMapping("/broadcast/{id}/delete")
    public String deleteBroadcast(@AuthenticationPrincipal GamePrincipal principal, @PathVariable Long id,
                                  RedirectAttributes flash) {
        requireStaff(principal);
        broadcasts.delete(id);
        report(flash, List.of());
        return "redirect:/admin/broadcast";
    }

    @GetMapping({ "", "/" })
    public String index(@AuthenticationPrincipal GamePrincipal principal) {
        requireStaff(principal);
        return "redirect:/admin/balance";
    }

    @GetMapping("/ships")
    public String ships(@AuthenticationPrincipal GamePrincipal principal) {
        requireStaff(principal);
        List<AdminView.Option> nav = edit.shipNav(null);
        return nav.isEmpty() ? "redirect:/admin/balance" : "redirect:/admin/ships/" + nav.get(0).value();
    }

    @GetMapping("/ships/{code}")
    public String ship(@AuthenticationPrincipal GamePrincipal principal, @PathVariable String code, Model model) {
        requireStaff(principal);
        AdminView.ShipEdit ship = edit.ship(code);
        if (ship == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        model.addAttribute("tab", "ships");
        model.addAttribute("shipNav", edit.shipNav(code));
        model.addAttribute("ship", ship);
        model.addAttribute("shipValue", catalog.values().stream()
                .filter(v -> v.name().equals(ship.name())).findFirst().orElse(null));
        model.addAttribute("simTargets", catalog.simulatorTargets());
        model.addAttribute("simIntel", catalog.simulatorIntelOptions());
        model.addAttribute("duelRange", catalog.duelRange());
        model.addAttribute("duelMaxShips", Simulators.DUEL_MAX_SHIPS);
        return "admin";
    }

    /** Duelo: un grupo de esta clase contra un grupo de otra; el resultado esperado en JSON. */
    @GetMapping("/ships/{code}/duel")
    @ResponseBody
    public ShipDuelSimulator.Result duel(@AuthenticationPrincipal GamePrincipal principal, @PathVariable String code,
                                         @RequestParam String vs, @RequestParam(defaultValue = "1") int ships,
                                         @RequestParam(defaultValue = "1") int enemyShips,
                                         @RequestParam(defaultValue = "0") int distance,
                                         @RequestParam(required = false) String intel) {
        requireStaff(principal);
        ShipDuelSimulator.Result r = catalog.simulateDuel(code, ships, vs, enemyShips, distance, intel);
        if (r == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        return r;
    }

    @PostMapping("/ships/{code}")
    public String saveShip(@AuthenticationPrincipal GamePrincipal principal, @PathVariable String code,
                           @RequestParam Map<String, String> form, RedirectAttributes flash) {
        requireStaff(principal);
        report(flash, edit.saveShip(code, form));
        return "redirect:/admin/ships/" + code;
    }

    @GetMapping("/balance")
    public String balance(@AuthenticationPrincipal GamePrincipal principal, Model model) {
        requireStaff(principal);
        model.addAttribute("tab", "balance");
        model.addAttribute("values", catalog.values());
        return "admin";
    }

    /** Matriz de combate: puntería de cada arma contra cada clase y lo que tarda cada clase en destruir a cada otra. */
    @GetMapping("/matrix")
    public String matrix(@AuthenticationPrincipal GamePrincipal principal, Model model) {
        requireStaff(principal);
        model.addAttribute("tab", "matrix");
        model.addAttribute("columns", catalog.classColumns());
        model.addAttribute("hitMatrix", catalog.hitMatrix());
        model.addAttribute("killMatrix", catalog.killMatrix());
        return "admin";
    }

    @GetMapping("/weapons")
    public String weapons(@AuthenticationPrincipal GamePrincipal principal, Model model) {
        requireStaff(principal);
        model.addAttribute("tab", "weapons");
        model.addAttribute("weapons", catalog.weapons());
        model.addAttribute("weaponNav", edit.weaponNav(null));
        return "admin";
    }

    @GetMapping("/weapons/{code}")
    public String weapon(@AuthenticationPrincipal GamePrincipal principal, @PathVariable String code, Model model) {
        requireStaff(principal);
        AdminView.WeaponEdit weapon = edit.weapon(code);
        if (weapon == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        model.addAttribute("tab", "weapons");
        model.addAttribute("weapons", catalog.weapons());
        model.addAttribute("weaponNav", edit.weaponNav(code));
        model.addAttribute("weaponEdit", weapon);
        Weapon w = catalog.weapon(code);
        model.addAttribute("simulator", w != null && w.getCode().equals(code) && !w.isPassive());
        model.addAttribute("simRange", w == null ? 0 : w.getRangeUnits());
        model.addAttribute("simTargets", catalog.simulatorTargets());
        model.addAttribute("simIntel", catalog.simulatorIntelOptions());
        return "admin";
    }

    /** Simulador del arma: una montura dispara a una nave de la clase; el resultado probable en JSON. */
    @GetMapping("/weapons/{code}/sim")
    @ResponseBody
    public WeaponSimulator.Result simulate(@AuthenticationPrincipal GamePrincipal principal, @PathVariable String code,
                                           @RequestParam String ship, @RequestParam(defaultValue = "0") int distance,
                                           @RequestParam(defaultValue = "0") double signature,
                                           @RequestParam(defaultValue = "1") int ships,
                                           @RequestParam(required = false) String intel) {
        requireStaff(principal);
        WeaponSimulator.Result r = catalog.simulate(code, ship, distance, signature, ships, intel);
        if (r == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        return r;
    }

    @PostMapping("/weapons/{code}")
    public String saveWeapon(@AuthenticationPrincipal GamePrincipal principal, @PathVariable String code,
                             @RequestParam Map<String, String> form, RedirectAttributes flash) {
        requireStaff(principal);
        report(flash, edit.saveWeapon(code, form));
        return "redirect:/admin/weapons/" + code;
    }

    static void report(RedirectAttributes flash, List<String> errors) {
        if (errors.isEmpty()) {
            flash.addFlashAttribute("saved", true);
        } else {
            flash.addFlashAttribute("errors", errors);
        }
    }

    @GetMapping("/equipment")
    public String equipment(@AuthenticationPrincipal GamePrincipal principal,
                            @RequestParam(name = "type", required = false) String type, Model model) {
        requireStaff(principal);
        equipmentModel(model, type, null);
        return "admin";
    }

    /** Pestaña de un tipo de equipamiento: sus piezas (y la elegida, si la hay). Sin tipo, el primero con piezas. */
    private void equipmentModel(Model model, String type, String code) {
        List<AdminView.EquipmentRow> all = catalog.equipment();
        if (type == null && code != null) {
            type = all.stream().filter(r -> r.code().equals(code)).map(AdminView.EquipmentRow::typeCode)
                    .findFirst().orElse(null);
        }
        if (type == null && !all.isEmpty()) {
            type = all.get(0).typeCode();
        }
        String selectedType = type;
        model.addAttribute("tab", "equipment");
        model.addAttribute("equipmentTabs", catalog.equipmentTabs(selectedType));
        model.addAttribute("equipmentType", selectedType);
        model.addAttribute("equipment", all.stream().filter(r -> r.typeCode().equals(selectedType)).toList());
        model.addAttribute("equipmentNav", edit.equipmentNav(code, selectedType));
    }

    @GetMapping("/cards")
    public String cards(@AuthenticationPrincipal GamePrincipal principal, Model model) {
        requireStaff(principal);
        model.addAttribute("tab", "cards");
        model.addAttribute("ownCards", cardSamples.own());
        model.addAttribute("enemyCards", cardSamples.enemy());
        model.addAttribute("groupPanels", cardSamples.panels());
        return "admin";
    }

    @GetMapping("/equipment/{code}")
    public String equipmentPiece(@AuthenticationPrincipal GamePrincipal principal, @PathVariable String code,
                                 Model model) {
        requireStaff(principal);
        AdminView.EquipmentEdit piece = edit.equipmentPiece(code);
        if (piece == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        equipmentModel(model, null, code);
        model.addAttribute("equipmentEdit", piece);
        return "admin";
    }

    @PostMapping("/equipment/{code}")
    public String saveEquipment(@AuthenticationPrincipal GamePrincipal principal, @PathVariable String code,
                                @RequestParam Map<String, String> form, RedirectAttributes flash) {
        requireStaff(principal);
        report(flash, edit.saveEquipment(code, form));
        return "redirect:/admin/equipment/" + code;
    }

    @GetMapping("/mechanics")
    public String mechanics(@AuthenticationPrincipal GamePrincipal principal,
                            @RequestParam(name = "weapon", required = false) String weaponCode,
                            @RequestParam(name = "info", required = false) String info, Model model) {
        requireStaff(principal);
        IntelLevel level = parseLevel(info);
        Weapon w = catalog.weapon(weaponCode == null ? "MAIN_BATTERY" : weaponCode);
        model.addAttribute("tab", "mechanics");
        model.addAttribute("sections", catalog.mechanics());
        model.addAttribute("colonySections", catalog.colonyMechanics());
        model.addAttribute("initialSupplies", AdminCatalogService.num(edit.initialSupplies()));
        model.addAttribute("weaponOptions", catalog.weaponOptions(w == null ? null : w.getCode()));
        model.addAttribute("infoOptions", catalog.infoOptions(level));
        model.addAttribute("weapon", w);
        model.addAttribute("hitRows", catalog.hitTable(w, level));
        model.addAttribute("damageRows", catalog.damageTable(w));
        return "admin";
    }

    @PostMapping("/settings")
    public String saveSettings(@AuthenticationPrincipal GamePrincipal principal,
                               @RequestParam Map<String, String> form, RedirectAttributes flash) {
        requireStaff(principal);
        report(flash, edit.saveSettings(form));
        return "redirect:/admin/mechanics";
    }

    private static IntelLevel parseLevel(String info) {
        try {
            return info == null ? IntelLevel.EVALUATING : IntelLevel.valueOf(info);
        } catch (IllegalArgumentException e) {
            return IntelLevel.EVALUATING;
        }
    }

    static void requireStaff(GamePrincipal principal) {
        if (principal == null || !principal.isStaff()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
    }
}
