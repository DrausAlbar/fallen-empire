package com.microgames.fallenempire.battle.turn;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;

import com.microgames.fallenempire.battle.entities.BattleContact;
import com.microgames.fallenempire.battle.entities.BattleCooldown;
import com.microgames.fallenempire.battle.entities.BattleGhost;
import com.microgames.fallenempire.battle.entities.BattleOrder;
import com.microgames.fallenempire.battle.entities.BattleSide;
import com.microgames.fallenempire.battle.entities.BattleStack;
import com.microgames.fallenempire.battle.entities.BattleVisibility;
import com.microgames.fallenempire.battle.entities.OrderBehavior;
import com.microgames.fallenempire.battle.entities.OrderType;
import com.microgames.fallenempire.battle.maneuvers.OrderExecutionService.Assignment;
import com.microgames.fallenempire.battle.orders.KnownContacts;
import com.microgames.fallenempire.battle.orders.OrderContext;
import com.microgames.fallenempire.battle.orders.OrderResolver;
import com.microgames.fallenempire.battle.orders.ResolvedOrder;
import com.microgames.fallenempire.battle.report.BattleTurnLogData;
import com.microgames.fallenempire.battle.repository.BattleContactRepository;
import com.microgames.fallenempire.battle.repository.BattleCooldownRepository;
import com.microgames.fallenempire.battle.repository.BattleGhostRepository;
import com.microgames.fallenempire.battle.repository.BattleOrderRepository;
import com.microgames.fallenempire.battle.repository.BattleVisibilityRepository;
import com.microgames.fallenempire.battle.repository.OrderTypeRepository;

/**
 * Órdenes (etapa del turno): lee las órdenes pedidas para el turno y lo que cada bando necesita para validarlas
 * (enfriamientos, inteligencia sobre el enemigo, contactos y fantasmas, órdenes de reserva) y resuelve la orden
 * efectiva de cada grupo con OrderResolver, bando a bando y grupo a grupo por id (el orden importa: comparten el
 * azar del turno).
 */
@Component
public class OrderStep implements TurnStep {

    private static final String HOLD_CODE = "HOLD";

    private final BattleOrderRepository orders;
    private final BattleCooldownRepository cooldowns;
    private final OrderTypeRepository orderTypes;
    private final BattleVisibilityRepository visibilities;
    private final BattleContactRepository contacts;
    private final BattleGhostRepository ghosts;
    private final OrderResolver resolver;

    public OrderStep(BattleOrderRepository orders, BattleCooldownRepository cooldowns, OrderTypeRepository orderTypes,
                     BattleVisibilityRepository visibilities, BattleContactRepository contacts,
                     BattleGhostRepository ghosts, OrderResolver resolver) {
        this.orders = orders;
        this.cooldowns = cooldowns;
        this.orderTypes = orderTypes;
        this.visibilities = visibilities;
        this.contacts = contacts;
        this.ghosts = ghosts;
        this.resolver = resolver;
    }

    @Override
    public void run(TurnContext ctx) {
        ctx.assignments = resolve(ctx.battleId, ctx.battleSides, ctx.beforeOrders, ctx.turn, ctx.rng, ctx.orderLines);
    }

    /** La orden efectiva de cada grupo; apunta en lines la línea de cada una para el registro del turno. */
    public List<Assignment> resolve(Long battleId, List<BattleSide> battleSides, List<BattleStack> allStacks,
                                     int turn, Random rng, List<BattleTurnLogData.OrderLine> lines) {
        Map<Long, BattleOrder> requested = new HashMap<>();
        for (BattleOrder o : orders.findByStackSideBattleIdAndTurnNumber(battleId, turn)) {
            requested.put(o.getStack().getId(), o);
        }
        // Quién pidió reforzar (sin validar): un grupo así no puede ser receptor de otro refuerzo.
        Set<Long> reinforcing = requested.values().stream()
                .filter(o -> o.getOrderType().getBehavior() == OrderBehavior.REINFORCE)
                .map(o -> o.getStack().getId())
                .collect(Collectors.toSet());
        // Refuerzo: el receptor no puede tener otra orden que HOLD, y quien va a recibir refuerzos solo puede mantenerse.
        Set<Long> committed = OrderContext.committed(requested.values());
        Set<Long> reinforced = OrderContext.reinforced(requested.values());

        Map<Long, Map<Long, Integer>> cooldownsByStack = new HashMap<>();
        List<Long> stackIds = allStacks.stream().map(BattleStack::getId).toList();
        if (!stackIds.isEmpty()) {
            for (BattleCooldown c : cooldowns.findByStackIdIn(stackIds)) {
                cooldownsByStack.computeIfAbsent(c.getStack().getId(), k -> new HashMap<>())
                        .put(c.getOrderType().getId(), c.getAvailableFromTurn());
            }
        }

        OrderType hold = orderTypes.findByCode(HOLD_CODE)
                .orElseThrow(() -> new IllegalStateException("Falta la orden " + HOLD_CODE + " en el catálogo"));
        List<OrderType> pool = orderTypes.findByInRandomPoolTrue().stream()
                .sorted(Comparator.comparing(OrderType::getId)).toList();

        // Lo que cada bando sabe de los grupos enemigos (para las órdenes con objetivo enemigo).
        Map<Long, Map<Long, Double>> intelBySide = new HashMap<>();
        List<BattleVisibility> allVisibility = visibilities.findByObserverSideBattleId(battleId);
        for (BattleVisibility v : allVisibility) {
            intelBySide.computeIfAbsent(v.getObserverSide().getId(), k -> new HashMap<>())
                    .put(v.getTargetStack().getId(), v.getIntel());
        }
        // Zonas con contactos enemigos de cada bando (vistos, recordados y fantasmas): alcance del reconocimiento.
        List<BattleContact> allContacts = contacts.findByObserverSideBattleId(battleId);
        List<BattleGhost> allGhosts = ghosts.findByObserverSideBattleId(battleId);

        List<Assignment> result = new ArrayList<>();
        for (BattleSide side : battleSides) {
            List<BattleStack> own = allStacks.stream()
                    .filter(s -> s.getSide().getId().equals(side.getId()))
                    .sorted(Comparator.comparing(BattleStack::getId)).toList();
            // Lo que el enemigo sabe de los grupos de este bando: el reconocimiento no sale si lo tiene localizado.
            Map<Long, Double> exposure = new HashMap<>();
            intelBySide.forEach((observer, levels) -> {
                if (!observer.equals(side.getId())) {
                    exposure.putAll(levels);
                }
            });
            Set<Integer> knownZones = KnownContacts.zones(
                    allVisibility.stream().filter(v -> v.getObserverSide().getId().equals(side.getId())).toList(),
                    allContacts.stream().filter(c -> c.getObserverSide().getId().equals(side.getId())).toList(),
                    allGhosts.stream().filter(g -> g.getObserverSide().getId().equals(side.getId())).toList(), turn);
            OrderContext ctx = new OrderContext(turn, cooldownsByStack, reinforcing, own.size(), hold, pool,
                    intelBySide.getOrDefault(side.getId(), Map.of()), committed, reinforced, exposure, knownZones);

            for (BattleStack s : own) {
                ResolvedOrder resolved = resolver.resolve(s, requested.get(s.getId()), ctx, rng);
                result.add(new Assignment(s, resolved));
                lines.add(new BattleTurnLogData.OrderLine(
                        s.getId(),
                        resolved.continuesMission() ? "CONTINUE" : resolved.orderType().getCode(),
                        resolved.percent(),
                        resolved.source().name(),
                        resolved.rejected() == null ? null : resolved.rejected().name(),
                        resolved.targetStack() == null ? null : resolved.targetStack().getId()));
            }
        }
        return result;
    }
}
