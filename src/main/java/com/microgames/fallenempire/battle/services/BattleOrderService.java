package com.microgames.fallenempire.battle.services;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.microgames.fallenempire.battle.entities.Battle;
import com.microgames.fallenempire.battle.entities.BattleCooldown;
import com.microgames.fallenempire.battle.entities.BattleOrder;
import com.microgames.fallenempire.battle.entities.BattleSide;
import com.microgames.fallenempire.battle.entities.BattleStack;
import com.microgames.fallenempire.battle.entities.BattleStatus;
import com.microgames.fallenempire.battle.entities.BattleVisibility;
import com.microgames.fallenempire.battle.entities.OrderBehavior;
import com.microgames.fallenempire.battle.entities.OrderSource;
import com.microgames.fallenempire.battle.entities.OrderType;
import com.microgames.fallenempire.battle.entities.StackStatus;
import com.microgames.fallenempire.battle.maneuvers.OrderExecutionService;
import com.microgames.fallenempire.battle.maneuvers.StackManeuvers;
import com.microgames.fallenempire.battle.orders.OrderContext;
import com.microgames.fallenempire.battle.orders.OrderRejection;
import com.microgames.fallenempire.battle.orders.OrderValidator;
import com.microgames.fallenempire.battle.repository.BattleCooldownRepository;
import com.microgames.fallenempire.battle.repository.BattleOrderRepository;
import com.microgames.fallenempire.battle.repository.BattleSideRepository;
import com.microgames.fallenempire.battle.repository.BattleStackRepository;
import com.microgames.fallenempire.battle.repository.BattleVisibilityRepository;
import com.microgames.fallenempire.battle.repository.OrderTypeRepository;
import com.microgames.fallenempire.game.entities.Game;
import com.microgames.fallenempire.game.entities.GameStatus;
import com.microgames.fallenempire.game.repository.GameRepository;

/**
 * Registra las órdenes que da el jugador. Solo se aceptan para el turno que está por resolverse
 * y no se pueden cambiar una vez dadas, salvo ordenando el repliegue.
 *
 * El plazo se calcula en segundos REALES a partir del reloj de juego y de la velocidad ACTUAL de la partida,
 * así que sigue siendo correcto si cambias la velocidad entre pruebas.
 * fe.battle.order-lock-seconds = margen (segundos reales) antes del tic en el que ya no se aceptan órdenes.
 */
@Service
public class BattleOrderService {

    private static final String HOLD_CODE = "HOLD";

    private final GameRepository games;
    private final BattleSideRepository sides;
    private final BattleStackRepository stacks;
    private final BattleOrderRepository orders;
    private final BattleCooldownRepository cooldowns;
    private final OrderTypeRepository orderTypes;
    private final OrderValidator validator;
    private final BattleVisibilityRepository visibilities;
    private final OrderExecutionService executor;
    private final long lockSeconds;

    public BattleOrderService(GameRepository games, BattleSideRepository sides, BattleStackRepository stacks,
                              BattleOrderRepository orders, BattleCooldownRepository cooldowns,
                              OrderTypeRepository orderTypes, OrderValidator validator,
                              BattleVisibilityRepository visibilities,
                              OrderExecutionService executor,
                              @Value("${fe.battle.order-lock-seconds:0}") long lockSeconds) {
        this.games = games;
        this.sides = sides;
        this.stacks = stacks;
        this.orders = orders;
        this.cooldowns = cooldowns;
        this.orderTypes = orderTypes;
        this.validator = validator;
        this.visibilities = visibilities;
        this.executor = executor;
        this.lockSeconds = Math.max(0, lockSeconds);
    }

    /** Segundos reales que quedan para dar órdenes del turno actual; 0 = cerrado. */
    /** Segundos reales que dura el plazo de órdenes de un turno completo, a la velocidad actual (para la barra). */
    public long orderWindowSeconds(Game game, Battle battle) {
        long turnReal = (long) Math.ceil(battle.getTurnDurationSeconds() / Math.max(1e-9, game.getSpeedFactor()));
        return Math.max(1, turnReal - lockSeconds);
    }

    public long secondsToDeadline(Game game, Battle battle, Instant now) {
        if (battle.getStatus() != BattleStatus.ACTIVE || game.getStatus() != GameStatus.RUNNING) {
            return 0;
        }
        long remainingGame = battle.getNextTurnAtGameSeconds() - game.currentGameSeconds(now);
        if (remainingGame <= 0) {
            return 0;
        }
        long remainingReal = (long) Math.ceil(remainingGame / game.getSpeedFactor());
        return Math.max(0, remainingReal - lockSeconds);
    }

    /** Nivel de visibilidad que tiene un bando de cada grupo enemigo (stackId -> 0, 1, 2). */
    public Map<Long, Integer> enemyLevels(Long observerSideId) {
        Map<Long, Integer> levels = new HashMap<>();
        for (BattleVisibility v : visibilities.findByObserverSideId(observerSideId)) {
            levels.put(v.getTargetStack().getId(), v.getVisibilityLevel());
        }
        return levels;
    }

    /** Contexto de validación de un bando. Hay que llamarlo dentro de una transacción (relaciones lazy). */
    public OrderContext buildContext(int turn, BattleSide side, List<BattleStack> ownStacks,
                                     Collection<BattleOrder> requested) {
        Map<Long, Map<Long, Integer>> cooldownsByStack = new HashMap<>();
        List<Long> ids = ownStacks.stream().map(BattleStack::getId).toList();
        if (!ids.isEmpty()) {
            for (BattleCooldown c : cooldowns.findByStackIdIn(ids)) {
                cooldownsByStack.computeIfAbsent(c.getStack().getId(), k -> new HashMap<>())
                        .put(c.getOrderType().getId(), c.getAvailableFromTurn());
            }
        }
        Set<Long> reinforcing = new HashSet<>();
        for (BattleOrder o : requested) {
            if (o.getOrderType().getBehavior() == OrderBehavior.REINFORCE) {
                reinforcing.add(o.getStack().getId());
            }
        }
        OrderType hold = orderTypes.findByCode(HOLD_CODE)
                .orElseThrow(() -> new IllegalStateException("Falta la orden " + HOLD_CODE + " en el catálogo"));
        return new OrderContext(turn, cooldownsByStack, reinforcing, ownStacks.size(), hold, List.of(),
                enemyLevels(side.getId()), OrderContext.committed(requested), OrderContext.reinforced(requested),
                exposureInfo(side));
    }

    /** Lo que el enemigo sabe de cada grupo de este bando (stackId propio -> información 0-100). */
    public Map<Long, Double> exposureInfo(BattleSide side) {
        Map<Long, Double> levels = new HashMap<>();
        for (BattleVisibility v : visibilities.findByObserverSideBattleId(side.getBattle().getId())) {
            if (!v.getObserverSide().getId().equals(side.getId())) {
                levels.put(v.getTargetStack().getId(), v.getInfo());
            }
        }
        return levels;
    }

    /** Devuelve los errores para el usuario; lista vacía = orden registrada. */
    @Transactional
    public List<String> submit(Long gameId, Long userId, Long stackId, Long orderTypeId,
                               Integer percent, Long targetStackId, Integer targetZone) {
        return submit(gameId, userId, stackId, orderTypeId, percent, targetStackId, targetZone, null);
    }

    /** throttle: marcha elegida para el viaje (60, 80, 100 o -1, postquemadores) en las órdenes que la admiten. */
    @Transactional
    public List<String> submit(Long gameId, Long userId, Long stackId, Long orderTypeId,
                               Integer percent, Long targetStackId, Integer targetZone, Integer throttle) {
        // Se bloquea la partida igual que hace el tic: así una orden no se cuela mientras se resuelve el turno.
        Game game = games.findByIdForUpdate(gameId).orElse(null);
        if (game == null) {
            return List.of("La partida no existe.");
        }
        BattleSide side = sides.findFirstByBattleGameIdAndUserIdOrderByBattleIdDesc(gameId, userId).orElse(null);
        if (side == null) {
            return List.of("No tienes ninguna batalla en esta partida.");
        }
        Battle battle = side.getBattle();
        if (battle.getStatus() != BattleStatus.ACTIVE) {
            return List.of("La batalla ya ha terminado.");
        }
        if (BattleService.waitingStart(sides.findByBattleId(battle.getId()))) {
            return List.of("La batalla aún no ha empezado.");
        }
        if (secondsToDeadline(game, battle, Instant.now()) <= 0) {
            return List.of("El plazo para dar órdenes de este turno ha terminado.");
        }
        if (stackId == null || orderTypeId == null) {
            return List.of("Faltan datos de la orden.");
        }

        BattleStack stack = stacks.findById(stackId).orElse(null);
        if (stack == null || !stack.getSide().getId().equals(side.getId())) {
            return List.of("Ese grupo no es tuyo.");
        }
        OrderType type = orderTypes.findById(orderTypeId).orElse(null);
        if (type == null) {
            return List.of("La orden no existe.");
        }
        if (!type.isPlayerSelectable()) {
            return List.of(OrderRejection.NOT_SELECTABLE.getMessage());
        }
        BattleStack target = null;
        if (targetStackId != null) {
            target = stacks.findById(targetStackId).orElse(null);
        }

        int turn = battle.getTurnNumber() + 1;
        List<BattleStack> own = stacks.findBySideBattleId(battle.getId()).stream()
                .filter(s -> s.getSide().getId().equals(side.getId())).toList();
        List<BattleOrder> requested = new ArrayList<>(orders.findByStackSideBattleIdAndTurnNumber(battle.getId(), turn)
                .stream().filter(o -> o.getStack().getSide().getId().equals(side.getId())).toList());

        BattleOrder existing = requested.stream()
                .filter(o -> o.getStack().getId().equals(stack.getId())).findFirst().orElse(null);
        if (existing != null) {
            // Una orden dada para este turno aún no se ha ejecutado: se puede cambiar por cualquier otra.
            requested.remove(existing);   // el contexto no debe contar la orden que se sustituye
        }

        int effectivePercent = percent == null ? 100 : percent;
        OrderContext ctx = buildContext(turn, side, own, requested);
        Optional<OrderRejection> rejection = validator.validate(stack, type, effectivePercent, target, targetZone, ctx);
        if (rejection.isPresent()) {
            return List.of(rejection.get().getMessage());
        }
        if (existing != null && existing.getOrderType().getBehavior() != OrderBehavior.HOLD) {
            // La orden anterior desaparece (si la nueva separa una parte, el resto vuelve a quedarse sin orden).
            orders.delete(existing);
            orders.flush();   // Hibernate inserta antes de borrar: sin esto, la nueva choca con la clave única (grupo, turno)
            existing = null;
        }

        // Con una parte del grupo, esa parte se separa ya: el resto queda libre y puede recibir otra orden este turno
        // (con la que tuviera, Mantener posición, si ya la tenía).
        BattleStack ordered = stack;
        if (effectivePercent < 100 && splitsOnOrder(type.getBehavior())
                && stack.getStatus() == StackStatus.IN_POSITION) {
            BattleStack child = executor.detach(stack, effectivePercent);
            if (child != stack) {
                ordered = child;
                effectivePercent = 100;
                existing = null;
            }
        }

        BattleOrder order = existing != null ? existing : new BattleOrder();
        order.setStack(ordered);
        order.setOrderType(type);
        order.setTurnNumber(turn);
        order.setCommitmentPercent(effectivePercent);
        boolean fallBack = type.getBehavior() == OrderBehavior.FALL_BACK;
        Integer zone = null;
        if (fallBack) {
            zone = targetZone != null ? targetZone : StackManeuvers.defaultRetreatZone(ordered);
        } else if (StackManeuvers.hasDestinationChoice(type)) {
            zone = StackManeuvers.missionDestination(ordered, type, targetZone);
        }
        order.setTargetZone(zone);
        order.setThrottle(StackManeuvers.chosenThrottle(type, throttle));
        boolean needsTarget = type.getBehavior() == OrderBehavior.REINFORCE || type.getBehavior() == OrderBehavior.STRIKE
                || type.getBehavior() == OrderBehavior.ENERGY_TRANSFER;
        order.setTargetStack(needsTarget ? target : null);
        order.setOrderSource(OrderSource.PLAYER);
        orders.save(order);
        return List.of();
    }

    /** Órdenes que mueven solo una parte del grupo: todas menos mantener posición, reforzar y la retirada. */
    private static boolean splitsOnOrder(OrderBehavior b) {
        return b != OrderBehavior.HOLD && b != OrderBehavior.REINFORCE && b != OrderBehavior.WITHDRAW;
    }

    /**
     * El jugador pide un blanco para un arma de su grupo: al resolver el turno pasa al canal Sostenido de su
     * computadora de tiro (CombatEngine). targetStackId null borra la petición. Devuelve los errores (vacío si vale).
     */
    @Transactional
    public List<String> requestTarget(Long gameId, Long userId, Long stackId, int slot, Long targetStackId) {
        Game game = games.findByIdForUpdate(gameId).orElse(null);
        if (game == null) {
            return List.of("La partida no existe.");
        }
        BattleSide side = sides.findFirstByBattleGameIdAndUserIdOrderByBattleIdDesc(gameId, userId).orElse(null);
        if (side == null) {
            return List.of("No tienes ninguna batalla en esta partida.");
        }
        Battle battle = side.getBattle();
        if (battle.getStatus() != BattleStatus.ACTIVE) {
            return List.of("La batalla ya ha terminado.");
        }
        if (BattleService.waitingStart(sides.findByBattleId(battle.getId()))) {
            return List.of("La batalla aún no ha empezado.");
        }
        if (secondsToDeadline(game, battle, Instant.now()) <= 0) {
            return List.of("El plazo de este turno ha terminado.");
        }
        BattleStack stack = stackId == null ? null : stacks.findById(stackId).orElse(null);
        if (stack == null || !stack.getSide().getId().equals(side.getId())) {
            return List.of("Ese grupo no es tuyo.");
        }
        if (slot != 1 && slot != 2) {
            return List.of("Esa arma no existe.");
        }
        if (targetStackId != null) {
            BattleStack target = stacks.findById(targetStackId).orElse(null);
            if (target == null || !target.getSide().getBattle().getId().equals(battle.getId())
                    || target.getSide().getId().equals(side.getId()) || target.getShipCount() <= 0) {
                return List.of("Ese blanco no es válido.");
            }
        }
        stack.setTargetRequest(slot, targetStackId);
        stacks.save(stack);
        return List.of();
    }

    /** Marcha elegida para el grupo (60, 80 o 100 %): vale desde el próximo turno y cuando no la fija una orden. */
    @Transactional
    public List<String> setThrottle(Long gameId, Long userId, Long stackId, int throttle) {
        Game game = games.findByIdForUpdate(gameId).orElse(null);
        if (game == null) {
            return List.of("La partida no existe.");
        }
        BattleSide side = sides.findFirstByBattleGameIdAndUserIdOrderByBattleIdDesc(gameId, userId).orElse(null);
        if (side == null) {
            return List.of("No tienes ninguna batalla en esta partida.");
        }
        Battle battle = side.getBattle();
        if (battle.getStatus() != BattleStatus.ACTIVE) {
            return List.of("La batalla ya ha terminado.");
        }
        if (BattleService.waitingStart(sides.findByBattleId(battle.getId()))) {
            return List.of("La batalla aún no ha empezado.");
        }
        if (secondsToDeadline(game, battle, Instant.now()) <= 0) {
            return List.of("El plazo de este turno ha terminado.");
        }
        BattleStack stack = stackId == null ? null : stacks.findById(stackId).orElse(null);
        if (stack == null || !stack.getSide().getId().equals(side.getId()) || stack.getShipCount() <= 0) {
            return List.of("Ese grupo no es tuyo.");
        }
        if (!StackManeuvers.THROTTLE_CHOICES.contains(throttle)) {
            return List.of("Esa marcha no existe.");
        }
        stack.setThrottle(throttle);
        stacks.save(stack);
        return List.of();
    }
}
