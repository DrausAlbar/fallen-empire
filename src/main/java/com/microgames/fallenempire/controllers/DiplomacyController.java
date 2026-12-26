package com.microgames.fallenempire.controllers;

import java.util.List;
import java.util.Optional;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.microgames.fallenempire.colony.view.DomainFrameService;
import com.microgames.fallenempire.colony.view.DomainNav;
import com.microgames.fallenempire.colony.view.DomainSides;
import com.microgames.fallenempire.diplomacy.DiplomacyOrders;
import com.microgames.fallenempire.diplomacy.rules.DiplomacyRules;
import com.microgames.fallenempire.diplomacy.rules.TreatyType;
import com.microgames.fallenempire.diplomacy.view.DiplomacyViewService;
import com.microgames.fallenempire.security.GamePrincipal;

/** Diplomacia de una partida de colonias: la alianza del jugador (diplomacy.html) y sus tratados (treaties.html). */
@Controller
public class DiplomacyController {

    static final String BAD_TYPE = "Ese tratado no existe.";

    /** Direcciones de sus páginas, dentro de la partida. */
    private static final String ALLIANCE = "/diplomacy";
    private static final String TREATIES = "/diplomacy/treaties";

    private final DiplomacyViewService views;
    private final DiplomacyOrders orders;
    private final DomainFrameService frames;
    private final DomainSides sides;

    public DiplomacyController(DiplomacyViewService views, DiplomacyOrders orders, DomainFrameService frames,
                               DomainSides sides) {
        this.sides = sides;
        this.frames = frames;
        this.views = views;
        this.orders = orders;
    }

    @GetMapping("/games/{id}/diplomacy")
    public String alliance(@PathVariable Long id, @AuthenticationPrincipal GamePrincipal principal,
                           RedirectAttributes flash, Model model) {
        return page(id, principal, DomainSides.DiplomacySection.ALLIANCE, "diplomacy", flash, model);
    }

    @GetMapping("/games/{id}/diplomacy/treaties")
    public String treaties(@PathVariable Long id, @AuthenticationPrincipal GamePrincipal principal,
                           RedirectAttributes flash, Model model) {
        return page(id, principal, DomainSides.DiplomacySection.TREATIES, "treaties", flash, model);
    }

    private String page(long id, GamePrincipal principal, DomainSides.DiplomacySection section, String template,
                        RedirectAttributes flash, Model model) {
        Optional<DiplomacyViewService.Page> page = views.page(id, principal.getUserId());
        Optional<DomainFrameService.Owner> owner = frames.owner(id, principal.getUserId());
        if (page.isEmpty() || owner.isEmpty()) {
            flash.addFlashAttribute("errors", List.of("No tienes colonias en esa partida."));
            return "redirect:/games/" + id;
        }
        model.addAttribute("page", page.get());
        model.addAttribute("frame", frames.general(owner.get(), DomainNav.Page.DIPLOMACY, sides.diplomacy(owner.get(),
                section, page.get().invites().size(), page.get().incoming().size())));
        return template;
    }

    @PostMapping("/games/{id}/diplomacy/propose")
    public String propose(@PathVariable Long id, @RequestParam("player") long player, @RequestParam("type") String type,
                          @RequestParam(value = "cycles", defaultValue = "0") int cycles,
                          @RequestParam(value = "tribute", defaultValue = "0") int tribute,
                          @RequestParam(value = "role", defaultValue = "protector") String role,
                          @AuthenticationPrincipal GamePrincipal principal, RedirectAttributes flash) {
        Optional<TreatyType> treaty = type(type);
        if (treaty.isEmpty()) {
            report(flash, List.of(BAD_TYPE), "");
            return back(id, TREATIES);
        }
        String ok = treaty.get() == TreatyType.WAR
                ? "Guerra declarada: empieza dentro de " + DiplomacyRules.WAR_NOTICE_SECONDS / 3600 + " jornada."
                : "Propuesta enviada.";
        report(flash, orders.propose(id, principal.getUserId(), player, treaty.get(), cycles, tribute,
                !"vassal".equals(role)), ok);
        return back(id, TREATIES);
    }

    @PostMapping("/games/{id}/diplomacy/treaties/{treaty}/accept")
    public String accept(@PathVariable Long id, @PathVariable Long treaty,
                         @AuthenticationPrincipal GamePrincipal principal, RedirectAttributes flash) {
        report(flash, orders.accept(id, principal.getUserId(), treaty), "Tratado aceptado.");
        return back(id, TREATIES);
    }

    @PostMapping("/games/{id}/diplomacy/treaties/{treaty}/reject")
    public String reject(@PathVariable Long id, @PathVariable Long treaty,
                         @AuthenticationPrincipal GamePrincipal principal, RedirectAttributes flash) {
        report(flash, orders.reject(id, principal.getUserId(), treaty), "Propuesta descartada.");
        return back(id, TREATIES);
    }

    @PostMapping("/games/{id}/diplomacy/treaties/{treaty}/break")
    public String breakTreaty(@PathVariable Long id, @PathVariable Long treaty,
                              @AuthenticationPrincipal GamePrincipal principal, RedirectAttributes flash) {
        report(flash, orders.breakTreaty(id, principal.getUserId(), treaty),
                "Tratado roto: todos los jugadores reciben el aviso.");
        return back(id, TREATIES);
    }

    @PostMapping("/games/{id}/diplomacy/alliance")
    public String create(@PathVariable Long id, @RequestParam("name") String name,
                         @RequestParam(value = "free", defaultValue = "false") boolean free,
                         @AuthenticationPrincipal GamePrincipal principal, RedirectAttributes flash) {
        report(flash, orders.createAlliance(id, principal.getUserId(), name, free), "Alianza fundada.");
        return back(id, ALLIANCE);
    }

    @PostMapping("/games/{id}/diplomacy/alliance/invite")
    public String invite(@PathVariable Long id, @RequestParam("player") long player,
                         @AuthenticationPrincipal GamePrincipal principal, RedirectAttributes flash) {
        report(flash, orders.invite(id, principal.getUserId(), player), "Invitación enviada.");
        return back(id, TREATIES);
    }

    @PostMapping("/games/{id}/diplomacy/alliance/invites/{member}")
    public String answer(@PathVariable Long id, @PathVariable Long member, @RequestParam("accept") boolean accept,
                         @AuthenticationPrincipal GamePrincipal principal, RedirectAttributes flash) {
        report(flash, orders.answerInvite(id, principal.getUserId(), member, accept),
                accept ? "Has entrado en la alianza." : "Invitación rechazada.");
        return back(id, ALLIANCE);
    }

    @PostMapping("/games/{id}/diplomacy/alliance/leave")
    public String leave(@PathVariable Long id, @AuthenticationPrincipal GamePrincipal principal,
                        RedirectAttributes flash) {
        report(flash, orders.leave(id, principal.getUserId()), "Sales de la alianza: dejas de contar en una jornada.");
        return back(id, ALLIANCE);
    }

    @PostMapping("/games/{id}/diplomacy/alliance/free")
    public String free(@PathVariable Long id, @RequestParam("free") boolean free,
                       @AuthenticationPrincipal GamePrincipal principal, RedirectAttributes flash) {
        report(flash, orders.setFreeTreaties(id, principal.getUserId(), free),
                free ? "Los miembros pueden firmar tratados por su cuenta." : "Los tratados los firma el líder.");
        return back(id, ALLIANCE);
    }

    static Optional<TreatyType> type(String raw) {
        try {
            return Optional.of(TreatyType.valueOf(raw));
        } catch (IllegalArgumentException | NullPointerException e) {
            return Optional.empty();
        }
    }

    /** De vuelta a la página desde la que se actuó. */
    private static String back(long id, String page) {
        return "redirect:/games/" + id + page;
    }

    private static void report(RedirectAttributes flash, List<String> errors, String ok) {
        if (errors.isEmpty()) {
            flash.addFlashAttribute("message", ok);
        } else {
            flash.addFlashAttribute("errors", errors);
        }
    }
}
