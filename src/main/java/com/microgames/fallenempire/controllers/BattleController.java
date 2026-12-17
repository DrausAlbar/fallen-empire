package com.microgames.fallenempire.controllers;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.microgames.fallenempire.battle.services.BattleOrderService;
import com.microgames.fallenempire.battle.dto.BattleView;
import com.microgames.fallenempire.battle.services.BattleService;
import com.microgames.fallenempire.battle.services.BattleStrategyService;
import com.microgames.fallenempire.battle.services.BattleViewService;
import com.microgames.fallenempire.battle.entities.SideRole;
import com.microgames.fallenempire.game.dto.GameView;
import com.microgames.fallenempire.game.services.GameService;
import com.microgames.fallenempire.security.GamePrincipal;

@Controller
public class BattleController {

    private final GameService gameService;
    private final BattleService battleService;
    private final BattleViewService battleViewService;
    private final BattleOrderService battleOrderService;
    private final BattleStrategyService battleStrategyService;

    public BattleController(GameService gameService, BattleService battleService,
                            BattleViewService battleViewService, BattleOrderService battleOrderService,
                            BattleStrategyService battleStrategyService) {
        this.battleStrategyService = battleStrategyService;
        this.gameService = gameService;
        this.battleService = battleService;
        this.battleViewService = battleViewService;
        this.battleOrderService = battleOrderService;
    }

    @GetMapping("/games/{id}/battle")
    public String view(@PathVariable Long id,
                       @RequestParam(name = "as", required = false) String as,
                       @AuthenticationPrincipal GamePrincipal principal,
                       RedirectAttributes redirectAttributes,
                       Model model) {

        Optional<GameView> game = gameService.getGameView(id, principal.getUserId(), principal.isStaff());
        if (game.isEmpty()) {
            redirectAttributes.addFlashAttribute("errors", List.of("No participas en esa partida."));
            return "redirect:/games";
        }
        // Espectador: bando desde el que se ve (?as=DEFENDER); el atacante por defecto.
        SideRole viewAs = "DEFENDER".equalsIgnoreCase(as) ? SideRole.DEFENDER : SideRole.ATTACKER;
        BattleView battle = battleViewService.getView(id, principal.getUserId(), principal.isStaff(), viewAs).orElse(null);
        model.addAttribute("game", game.get());
        model.addAttribute("battle", battle);
        model.addAttribute("stamp", battleViewService.stateStamp(id, principal.getUserId(), principal.isStaff()));
        // Pantalla previa: los dos jugadores pulsan "Empezar" antes de que corra la batalla.
        return battle != null && battle.waitingStart() ? "battle-ready" : "battle";
    }

    /** Estado ligero de la batalla (cambia con cada turno): la página lo consulta para recargarse solo entonces. */
    @GetMapping("/games/{id}/battle/state")
    @ResponseBody
    public Map<String, String> state(@PathVariable Long id, @AuthenticationPrincipal GamePrincipal principal) {
        return Map.of("stamp", battleViewService.stateStamp(id, principal.getUserId(), principal.isStaff()));
    }

    /** El jugador pulsa "Empezar" en la pantalla previa; cuando lo han hecho los dos, empieza la batalla. */
    @PostMapping("/games/{id}/battle/ready")
    public String ready(@PathVariable Long id,
                        @AuthenticationPrincipal GamePrincipal principal,
                        RedirectAttributes redirectAttributes) {
        List<String> errors = battleService.markReady(id, principal.getUserId());
        if (!errors.isEmpty()) {
            redirectAttributes.addFlashAttribute("errors", errors);
        }
        return "redirect:/games/" + id + "/battle";
    }

    /** Inicia una escaramuza contra el bot. */
    @PostMapping("/games/{id}/battle")
    public String create(@PathVariable Long id,
                         @AuthenticationPrincipal GamePrincipal principal,
                         RedirectAttributes redirectAttributes) {
        try {
            battleService.createSkirmish(id, principal.getUserId());   // sin aviso: ya se ve la batalla nueva
        } catch (IllegalStateException e) {
            redirectAttributes.addFlashAttribute("errors", List.of(e.getMessage()));
        }
        return "redirect:/games/" + id + "/battle";
    }

    /** Estrategia del próximo ciclo de 4 turnos. */
    @PostMapping("/games/{id}/battle/strategy")
    public String strategy(@PathVariable Long id,
                           @RequestParam(required = false) Long strategyId,
                           @AuthenticationPrincipal GamePrincipal principal,
                           RedirectAttributes redirectAttributes) {
        List<String> errors = battleStrategyService.choose(id, principal.getUserId(), strategyId);
        // Sin aviso al elegirla: la cabecera ya muestra la estrategia del próximo ciclo.
        if (!errors.isEmpty()) {
            redirectAttributes.addFlashAttribute("errors", errors);
        }
        return "redirect:/games/" + id + "/battle";
    }

    /** Blanco que pide el jugador para un arma de su grupo (pasa al canal Sostenido al resolver el turno). */
    @PostMapping("/games/{id}/battle/target")
    public String target(@PathVariable Long id,
                         @RequestParam Long stackId,
                         @RequestParam int slot,
                         @RequestParam(required = false) Long targetStackId,
                         @AuthenticationPrincipal GamePrincipal principal,
                         RedirectAttributes redirectAttributes) {
        List<String> errors = battleOrderService.requestTarget(id, principal.getUserId(), stackId, slot, targetStackId);
        if (!errors.isEmpty()) {            // el blanco pedido ya se ve en la lista: sin aviso de éxito
            redirectAttributes.addFlashAttribute("errors", errors);
        }
        return "redirect:/games/" + id + "/battle";
    }

    /** Marcha elegida para un grupo propio. */
    @PostMapping("/games/{id}/battle/throttle")
    public String throttle(@PathVariable Long id,
                           @RequestParam Long stackId,
                           @RequestParam int throttle,
                           @AuthenticationPrincipal GamePrincipal principal,
                           RedirectAttributes redirectAttributes) {
        List<String> errors = battleOrderService.setThrottle(id, principal.getUserId(), stackId, throttle);
        if (!errors.isEmpty()) {            // la marcha elegida ya sale resaltada: sin aviso de éxito
            redirectAttributes.addFlashAttribute("errors", errors);
        }
        return "redirect:/games/" + id + "/battle";
    }

    @PostMapping("/games/{id}/battle/orders")
    public String order(@PathVariable Long id,
                        @RequestParam Long stackId,
                        @RequestParam Long orderTypeId,
                        @RequestParam(required = false) Integer percent,
                        @RequestParam(required = false) Long targetStackId,
                        @RequestParam(required = false) Integer targetZone,
                        @RequestParam(required = false) Integer throttle,
                        @AuthenticationPrincipal GamePrincipal principal,
                        RedirectAttributes redirectAttributes) {

        List<String> errors = battleOrderService.submit(id, principal.getUserId(), stackId, orderTypeId,
                percent, targetStackId, targetZone, throttle);
        if (!errors.isEmpty()) {            // la orden dada ya se ve en la tarjeta: sin aviso de éxito
            redirectAttributes.addFlashAttribute("errors", errors);
        }
        return "redirect:/games/" + id + "/battle";
    }
}
