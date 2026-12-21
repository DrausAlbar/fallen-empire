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
import com.microgames.fallenempire.battle.fleet.FleetOptionsService;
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
    private final FleetOptionsService fleetOptionsService;

    public BattleController(GameService gameService, BattleService battleService,
                            BattleViewService battleViewService, BattleOrderService battleOrderService,
                            BattleStrategyService battleStrategyService, FleetOptionsService fleetOptionsService) {
        this.fleetOptionsService = fleetOptionsService;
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
        model.addAttribute("ticksPerRound", com.microgames.fallenempire.battle.rules.BattleRules.TICKS_PER_ROUND);   // th:data-* no admite T(...)
        // Pantalla previa: cada jugador elige flota y pulsa "Empezar" antes de que corra la batalla.
        if (battle != null && battle.waitingStart()) {
            model.addAttribute("fleets", fleetOptionsService.options());
            model.addAttribute("ownFleet", fleetOptionsService.ownFleet(id, principal.getUserId()));
            return "battle-ready";
        }
        return "battle";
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

    /** El jugador elige flota en la pantalla previa (antes de pulsar "Empezar"): se rehacen sus grupos. */
    @PostMapping("/games/{id}/battle/fleet")
    public String fleet(@PathVariable Long id,
                        @RequestParam("fleet") String fleet,
                        @AuthenticationPrincipal GamePrincipal principal,
                        RedirectAttributes redirectAttributes) {
        List<String> errors = battleService.chooseFleet(id, principal.getUserId(), fleet);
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

    /** Blanco prioritario de un grupo propio (la computadora de tiro lo sigue en su pista prioritaria). */
    @PostMapping("/games/{id}/battle/target")
    public String target(@PathVariable Long id,
                         @RequestParam Long stackId,
                         @RequestParam(required = false) Long targetStackId,
                         @AuthenticationPrincipal GamePrincipal principal,
                         RedirectAttributes redirectAttributes) {
        List<String> errors = battleOrderService.setPriorityTarget(id, principal.getUserId(), stackId, targetStackId);
        if (!errors.isEmpty()) {            // el blanco prioritario ya se ve en la tarjeta: sin aviso de éxito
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

    /** Modo de los sensores de un grupo propio: activos o pasivos. */
    @PostMapping("/games/{id}/battle/sensors")
    public String sensors(@PathVariable Long id,
                          @RequestParam Long stackId,
                          @RequestParam String mode,
                          @AuthenticationPrincipal GamePrincipal principal,
                          RedirectAttributes redirectAttributes) {
        List<String> errors = battleOrderService.setSensorMode(id, principal.getUserId(), stackId, mode);
        if (!errors.isEmpty()) {            // el modo elegido ya sale resaltado: sin aviso de éxito
            redirectAttributes.addFlashAttribute("errors", errors);
        }
        return "redirect:/games/" + id + "/battle";
    }

    /** Potencia de los sensores de un grupo propio: baja, normal o alta (solo en Activo). */
    @PostMapping("/games/{id}/battle/sensor-power")
    public String sensorPower(@PathVariable Long id,
                              @RequestParam Long stackId,
                              @RequestParam String power,
                              @AuthenticationPrincipal GamePrincipal principal,
                              RedirectAttributes redirectAttributes) {
        List<String> errors = battleOrderService.setSensorPower(id, principal.getUserId(), stackId, power);
        if (!errors.isEmpty()) {            // la potencia elegida ya sale resaltada: sin aviso de éxito
            redirectAttributes.addFlashAttribute("errors", errors);
        }
        return "redirect:/games/" + id + "/battle";
    }

    /** Barrido del radar de un grupo propio: amplio o enfocado. */
    @PostMapping("/games/{id}/battle/sensor-sweep")
    public String sensorSweep(@PathVariable Long id,
                              @RequestParam Long stackId,
                              @RequestParam String sweep,
                              @AuthenticationPrincipal GamePrincipal principal,
                              RedirectAttributes redirectAttributes) {
        List<String> errors = battleOrderService.setSensorSweep(id, principal.getUserId(), stackId, sweep);
        if (!errors.isEmpty()) {            // el barrido elegido ya sale resaltado: sin aviso de éxito
            redirectAttributes.addFlashAttribute("errors", errors);
        }
        return "redirect:/games/" + id + "/battle";
    }

    /** Postquemadores de un grupo propio, a mano (botón PQ): encender (on = true) o apagar. */
    @PostMapping("/games/{id}/battle/afterburners")
    public String afterburners(@PathVariable Long id,
                               @RequestParam Long stackId,
                               @RequestParam boolean on,
                               @AuthenticationPrincipal GamePrincipal principal,
                               RedirectAttributes redirectAttributes) {
        List<String> errors = battleOrderService.setAfterburners(id, principal.getUserId(), stackId, on);
        if (!errors.isEmpty()) {
            redirectAttributes.addFlashAttribute("errors", errors);
        }
        return "redirect:/games/" + id + "/battle";
    }

    /** Maniobras de emergencia de un grupo propio: encender (on = true) o apagar. */
    @PostMapping("/games/{id}/battle/emergency-maneuvers")
    public String emergencyManeuvers(@PathVariable Long id,
                                     @RequestParam Long stackId,
                                     @RequestParam boolean on,
                                     @AuthenticationPrincipal GamePrincipal principal,
                                     RedirectAttributes redirectAttributes) {
        List<String> errors = battleOrderService.setEmergencyManeuvers(id, principal.getUserId(), stackId, on);
        if (!errors.isEmpty()) {
            redirectAttributes.addFlashAttribute("errors", errors);
        }
        return "redirect:/games/" + id + "/battle";
    }

    /** Táctica elegida para un grupo propio. */
    @PostMapping("/games/{id}/battle/tactic")
    public String tactic(@PathVariable Long id,
                         @RequestParam Long stackId,
                         @RequestParam Long tacticId,
                         @AuthenticationPrincipal GamePrincipal principal,
                         RedirectAttributes redirectAttributes) {
        List<String> errors = battleOrderService.chooseTactic(id, principal.getUserId(), stackId, tacticId);
        if (!errors.isEmpty()) {
            redirectAttributes.addFlashAttribute("errors", errors);
        }
        return "redirect:/games/" + id + "/battle";
    }

    @PostMapping("/games/{id}/battle/orders")
    public String order(@PathVariable Long id,
                        @RequestParam Long stackId,
                        @RequestParam Long orderTypeId,
                        @RequestParam(required = false) Long targetStackId,
                        @RequestParam(required = false) Integer targetZone,
                        @RequestParam(required = false) Integer throttle,
                        @RequestParam(required = false) String reconMode,
                        @AuthenticationPrincipal GamePrincipal principal,
                        RedirectAttributes redirectAttributes) {

        List<String> errors = battleOrderService.submit(id, principal.getUserId(), stackId, orderTypeId,
                targetStackId, targetZone, throttle, reconMode);
        if (!errors.isEmpty()) {            // la orden dada ya se ve en la tarjeta: sin aviso de éxito
            redirectAttributes.addFlashAttribute("errors", errors);
        }
        return "redirect:/games/" + id + "/battle";
    }

    /** Dividir un grupo propio: 'ships' naves pasan a un grupo nuevo en la misma zona. */
    @PostMapping("/games/{id}/battle/split")
    public String split(@PathVariable Long id,
                        @RequestParam Long stackId,
                        @RequestParam int ships,
                        @AuthenticationPrincipal GamePrincipal principal,
                        RedirectAttributes redirectAttributes) {
        List<String> errors = battleOrderService.splitGroup(id, principal.getUserId(), stackId, ships);
        if (!errors.isEmpty()) {
            redirectAttributes.addFlashAttribute("errors", errors);
        }
        return "redirect:/games/" + id + "/battle";
    }
}
