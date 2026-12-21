package com.microgames.fallenempire.battle.services;

import com.microgames.fallenempire.battle.missions.common.Retreat;
import com.microgames.fallenempire.battle.mechanics.propulsion.Afterburners;
import com.microgames.fallenempire.battle.mechanics.movement.Throttle;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.function.Consumer;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.microgames.fallenempire.battle.rules.BattleRules;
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
import com.microgames.fallenempire.battle.entities.SensorMode;
import com.microgames.fallenempire.battle.entities.SensorPower;
import com.microgames.fallenempire.battle.entities.SensorSweep;
import com.microgames.fallenempire.battle.mechanics.propulsion.EmergencyManeuvers;
import com.microgames.fallenempire.battle.mechanics.propulsion.Fuel;
import com.microgames.fallenempire.battle.maneuvers.OrderExecutionService;
import com.microgames.fallenempire.battle.missions.common.MissionLifecycle;
import com.microgames.fallenempire.battle.rules.ZoneGeometry;
import com.microgames.fallenempire.battle.missions.bombing.Bombing;
import com.microgames.fallenempire.battle.missions.common.MissionControls;
import com.microgames.fallenempire.battle.missions.reconnaissance.Reconnaissance;
import com.microgames.fallenempire.battle.orders.KnownContacts;
import com.microgames.fallenempire.battle.orders.OrderContext;
import com.microgames.fallenempire.battle.repository.BattleContactRepository;
import com.microgames.fallenempire.battle.repository.BattleGhostRepository;
import com.microgames.fallenempire.battle.orders.OrderRejection;
import com.microgames.fallenempire.battle.orders.OrderValidator;
import com.microgames.fallenempire.battle.orders.SplitRules;
import com.microgames.fallenempire.battle.repository.BattleCooldownRepository;
import com.microgames.fallenempire.battle.repository.BattleOrderRepository;
import com.microgames.fallenempire.battle.repository.BattleSideRepository;
import com.microgames.fallenempire.battle.repository.BattleStackRepository;
import com.microgames.fallenempire.battle.repository.BattleVisibilityRepository;
import com.microgames.fallenempire.battle.repository.OrderTypeRepository;
import com.microgames.fallenempire.battle.repository.TacticRepository;
import com.microgames.fallenempire.game.entities.Game;
import com.microgames.fallenempire.game.entities.GameStatus;
import com.microgames.fallenempire.game.repository.GameRepository;

/**
 * Registra las órdenes que da el jugador. Solo se aceptan para el turno que está por resolverse
 * y no se pueden cambiar una vez dadas, salvo ordenando el repliegue.
 *
 * No hay pausa entre UT: mientras la batalla está en curso siempre se aceptan órdenes. Cada petición bloquea la partida
 * (findByIdForUpdate) igual que el tic, así que una orden que llega mientras se resuelve uno entra en la UT siguiente.
 * La cuenta atrás (secondsToDeadline) se calcula en segundos REALES con la velocidad ACTUAL de la partida.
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
    private final BattleTacticService tactics;
    private final TacticRepository tacticTypes;
    private final BattleContactRepository contacts;
    private final BattleGhostRepository ghosts;

    public BattleOrderService(GameRepository games, BattleSideRepository sides, BattleStackRepository stacks,
                              BattleOrderRepository orders, BattleCooldownRepository cooldowns,
                              OrderTypeRepository orderTypes, OrderValidator validator,
                              BattleVisibilityRepository visibilities,
                              OrderExecutionService executor,
                              BattleTacticService tactics, TacticRepository tacticTypes,
                              BattleContactRepository contacts, BattleGhostRepository ghosts) {
        this.contacts = contacts;
        this.ghosts = ghosts;
        this.games = games;
        this.sides = sides;
        this.stacks = stacks;
        this.orders = orders;
        this.cooldowns = cooldowns;
        this.orderTypes = orderTypes;
        this.validator = validator;
        this.visibilities = visibilities;
        this.executor = executor;
        this.tactics = tactics;
        this.tacticTypes = tacticTypes;
    }

    /** Segundos reales que dura una UT completa, a la velocidad actual (para la barra). */
    public long orderWindowSeconds(Game game, Battle battle) {
        long turnReal = (long) Math.ceil(battle.getTurnDurationSeconds() / Math.max(1e-9, game.getSpeedFactor()));
        return Math.max(1, turnReal);
    }

    /** Segundos reales que faltan para el próximo tic (la cuenta atrás); 0 si la batalla no está en curso o el tic va con retraso. */
    public long secondsToDeadline(Game game, Battle battle, Instant now) {
        if (battle.getStatus() != BattleStatus.ACTIVE || game.getStatus() != GameStatus.RUNNING) {
            return 0;
        }
        long remainingGame = battle.getNextTurnAtGameSeconds() - game.currentGameSeconds(now);
        if (remainingGame <= 0) {
            return 0;
        }
        long remainingReal = (long) Math.ceil(remainingGame / game.getSpeedFactor());
        return Math.max(0, remainingReal);
    }

    /** Inteligencia que tiene un bando de cada grupo enemigo (stackId -> 0-100). */
    public Map<Long, Double> enemyIntel(Long observerSideId) {
        Map<Long, Double> intel = new HashMap<>();
        for (BattleVisibility v : visibilities.findByObserverSideId(observerSideId)) {
            intel.put(v.getTargetStack().getId(), v.getIntel());
        }
        return intel;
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
                enemyIntel(side.getId()), OrderContext.committed(requested), OrderContext.reinforced(requested),
                exposureInfo(side), knownEnemyZones(side.getId(), turn));
    }

    /** Zonas donde el bando tiene contactos enemigos: vistos, recordados y fantasmas (alcance del reconocimiento). */
    public Set<Integer> knownEnemyZones(Long observerSideId, int turn) {
        return KnownContacts.zones(visibilities.findByObserverSideId(observerSideId),
                contacts.findByObserverSideId(observerSideId), ghosts.findByObserverSideId(observerSideId), turn);
    }

    /** Lo que el enemigo sabe de cada grupo de este bando (stackId propio -> inteligencia 0-100). */
    public Map<Long, Double> exposureInfo(BattleSide side) {
        Map<Long, Double> levels = new HashMap<>();
        for (BattleVisibility v : visibilities.findByObserverSideBattleId(side.getBattle().getId())) {
            if (!v.getObserverSide().getId().equals(side.getId())) {
                levels.put(v.getTargetStack().getId(), v.getIntel());
            }
        }
        return levels;
    }


    /**
     * Orden para el grupo entero (para una parte, antes splitGroup). throttle: marcha elegida para el viaje (50, 75,
     * 100 o -1, postquemadores) en las órdenes que la admiten. Devuelve los errores; vacía = orden registrada.
     */
    @Transactional
    public List<String> submit(Long gameId, Long userId, Long stackId, Long orderTypeId,
                               Long targetStackId, Integer targetZone, Integer throttle) {
        return submit(gameId, userId, stackId, orderTypeId, targetStackId, targetZone, throttle, null);
    }

    /**
     * Lo mismo con el modo de los sensores del reconocimiento en destino (reconMode: PASSIVE, por defecto, o ACTIVE),
     * que se guarda en el grupo al dar la orden.
     */
    @Transactional
    public List<String> submit(Long gameId, Long userId, Long stackId, Long orderTypeId,
                               Long targetStackId, Integer targetZone, Integer throttle, String reconMode) {
        if (!BattleRules.ORDERS_ENABLED) {
            return List.of("Las órdenes están desactivadas mientras se rediseñan.");
        }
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
        if (!BattleRules.orderEnabled(type)) {
            return List.of("Esa orden está desactivada mientras se rediseña.");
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

        int effectivePercent = BattleRules.WHOLE_GROUP_PERCENT;   // siempre el grupo entero (para una parte: splitGroup)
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

        BattleStack ordered = stack;
        BattleOrder order = existing != null ? existing : new BattleOrder();
        order.setStack(ordered);
        order.setOrderType(type);
        order.setTurnNumber(turn);
        order.setCommitmentPercent(effectivePercent);
        boolean fallBack = type.getBehavior() == OrderBehavior.FALL_BACK;
        Integer zone = null;
        if (fallBack) {
            zone = targetZone != null ? targetZone : Retreat.defaultRetreatZone(ordered);
        } else if (MissionLifecycle.hasDestinationChoice(type)) {
            zone = MissionLifecycle.missionDestination(ordered, type, targetZone);
        }
        order.setTargetZone(zone);
        order.setThrottle(Throttle.chosenThrottle(type, throttle));
        boolean needsTarget = type.getBehavior() == OrderBehavior.REINFORCE || Bombing.is(type);
        order.setTargetStack(needsTarget ? target : null);
        order.setOrderSource(OrderSource.PLAYER);
        orders.save(order);
        if (Reconnaissance.is(type)) {
            ordered.setReconSensorMode(reconStationMode(reconMode));
            stacks.save(ordered);
        }
        return List.of();
    }

    /**
     * Dividir: separa ya 'ships' naves del grupo en un grupo nuevo, libre y en la misma zona, que puede recibir sus
     * propias órdenes en esta misma UT (SplitRules). El grupo original conserva la orden que tuviera. Devuelve los
     * errores (vacío si se dividió).
     */
    @Transactional
    public List<String> splitGroup(Long gameId, Long userId, Long stackId, int ships) {
        return tryChangeOwnStack(gameId, userId, stackId, s -> {
            int turn = s.getSide().getBattle().getTurnNumber() + 1;
            Optional<String> rejection = SplitRules.validate(s, ships, aliveGroups(s.getSide()), turn);
            if (rejection.isPresent()) {
                return List.of(rejection.get());
            }
            executor.splitShips(s, ships);
            return List.of();
        });
    }

    /** Grupos vivos del bando (para el tope de grupos al dividir). */
    private int aliveGroups(BattleSide side) {
        return (int) stacks.findBySideBattleId(side.getBattle().getId()).stream()
                .filter(x -> x.getSide().getId().equals(side.getId()) && x.getShipCount() > 0).count();
    }

    /**
     * Blanco prioritario del grupo: la computadora de tiro lo pone en su pista prioritaria y lo pasa a principal en
     * cuanto su barra alcanza a la de la principal (TrackingPhase). Se mantiene hasta que se cambie, se quite
     * (targetStackId null) o se destruya. Devuelve los errores (vacío si vale).
     */
    @Transactional
    public List<String> setPriorityTarget(Long gameId, Long userId, Long stackId, Long targetStackId) {
        BattleStack target = targetStackId == null ? null : stacks.findById(targetStackId).orElse(null);
        if (targetStackId != null && (target == null || target.getShipCount() <= 0)) {
            return List.of("Ese blanco no es válido.");
        }
        return tryChangeOwnStack(gameId, userId, stackId, s -> {
            if (target != null && (!target.getSide().getBattle().getId().equals(s.getSide().getBattle().getId())
                    || target.getSide().getId().equals(s.getSide().getId()))) {
                return List.of("Ese blanco no es válido.");
            }
            s.setPriorityTargetId(targetStackId);
            return List.of();
        });
    }

    /** Marcha elegida para el grupo (50, 75 o 100 %): vale desde el próximo tick y cuando no la fija una orden. */
    @Transactional
    public List<String> setThrottle(Long gameId, Long userId, Long stackId, int throttle) {
        if (!Throttle.THROTTLE_CHOICES.contains(throttle)) {
            return List.of("Esa marcha no existe.");
        }
        return changeFreeControls(gameId, userId, stackId, s -> s.setThrottle(throttle));
    }

    /** Aviso cuando los controles del grupo los fija su misión (MissionControls.controlsLocked). */
    static final String CONTROLS_LOCKED = "Los controles de este grupo los fija su misión hasta que termine.";

    /** Cambia un control del grupo si no lo fija su misión. */
    private List<String> changeFreeControls(Long gameId, Long userId, Long stackId, Consumer<BattleStack> change) {
        return tryChangeOwnStack(gameId, userId, stackId, s -> {
            if (MissionControls.controlsLocked(s)) {
                return List.of(CONTROLS_LOCKED);
            }
            change.accept(s);
            return List.of();
        });
    }

    /** Modo del reconocimiento en destino que pide el jugador: uno de Reconnaissance.STATION_MODES, o el de defecto. */
    static SensorMode reconStationMode(String code) {
        for (SensorMode m : Reconnaissance.STATION_MODES) {
            if (m.name().equals(code)) {
                return m;
            }
        }
        return Reconnaissance.DEFAULT_STATION_MODE;
    }

    /** Modo de los sensores del grupo (activos o pasivos): vale desde el próximo tick. */
    @Transactional
    public List<String> setSensorMode(Long gameId, Long userId, Long stackId, String mode) {
        SensorMode chosen;
        try {
            chosen = SensorMode.valueOf(mode);
        } catch (IllegalArgumentException | NullPointerException e) {
            return List.of("Ese modo de sensores no existe.");
        }
        return changeFreeControls(gameId, userId, stackId, s -> s.setSensorMode(chosen));
    }

    /**
     * Potencia de los sensores del grupo (baja, normal o alta): vale desde el próximo tick. Se puede elegir con los
     * sensores en Pasivo, pero no actúa hasta que se activan.
     */
    @Transactional
    public List<String> setSensorPower(Long gameId, Long userId, Long stackId, String power) {
        SensorPower chosen;
        try {
            chosen = SensorPower.valueOf(power);
        } catch (IllegalArgumentException | NullPointerException e) {
            return List.of("Esa potencia de sensores no existe.");
        }
        return changeFreeControls(gameId, userId, stackId, s -> s.setSensorPower(chosen));
    }

    /** Barrido del radar del grupo (amplio o enfocado): vale desde el próximo tick. */
    @Transactional
    public List<String> setSensorSweep(Long gameId, Long userId, Long stackId, String sweep) {
        SensorSweep chosen;
        try {
            chosen = SensorSweep.valueOf(sweep);
        } catch (IllegalArgumentException | NullPointerException e) {
            return List.of("Ese barrido del radar no existe.");
        }
        return changeFreeControls(gameId, userId, stackId, s -> s.setSensorSweep(chosen));
    }

    /**
     * Enciende o apaga las maniobras de emergencia del grupo (EmergencyManeuvers): solo si su propulsión las permite y,
     * para encenderlas, si le queda combustible. Vale desde el próximo tick.
     */
    @Transactional
    public List<String> setEmergencyManeuvers(Long gameId, Long userId, Long stackId, boolean on) {
        return tryChangeOwnStack(gameId, userId, stackId, s -> {
            if (MissionControls.afterburnersLocked(s)) {
                return List.of(CONTROLS_LOCKED);
            }
            if (!EmergencyManeuvers.available(s.getShipClass())) {
                return List.of("Sus propulsores no permiten maniobras de emergencia.");
            }
            if (on && !Fuel.hasFuel(s)) {
                return List.of("No le queda combustible.");
            }
            s.setEmergencyManeuvers(on);
            return List.of();
        });
    }

    /**
     * Enciende o apaga a mano los postquemadores del grupo (botón PQ): solo si su propulsión los tiene y, para
     * encenderlos, si le queda combustible. Valen desde el próximo tick; a mitad de viaje, el resto del trayecto se
     * recalcula con la velocidad nueva (Afterburners.setAfterburners).
     */
    @Transactional
    public List<String> setAfterburners(Long gameId, Long userId, Long stackId, boolean on) {
        return tryChangeOwnStack(gameId, userId, stackId, s -> {
            if (MissionControls.afterburnersLocked(s)) {
                return List.of(CONTROLS_LOCKED);
            }
            if (s.getShipClass().getAfterburnerSpeed() <= 0) {
                return List.of("Sus propulsores no tienen postquemadores.");
            }
            if (on && !Fuel.hasFuel(s)) {
                return List.of("No le queda combustible.");
            }
            Afterburners.setAfterburners(s, on, s.getSide().getBattle().getTurnNumber(), ZoneGeometry.STANDARD);
            return List.of();
        });
    }

    /**
     * Cambia un ajuste de un grupo propio vivo (marcha, sensores...), con la partida bloqueada, si la batalla está en
     * marcha; el cambio puede rechazarse: si devuelve errores, no se guarda nada.
     */
    private List<String> tryChangeOwnStack(Long gameId, Long userId, Long stackId,
                                           java.util.function.Function<BattleStack, List<String>> change) {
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
        BattleStack stack = stackId == null ? null : stacks.findById(stackId).orElse(null);
        if (stack == null || !stack.getSide().getId().equals(side.getId()) || stack.getShipCount() <= 0) {
            return List.of("Ese grupo no es tuyo.");
        }
        List<String> errors = change.apply(stack);
        if (errors.isEmpty()) {
            stacks.save(stack);
        }
        return errors;
    }

    /** Táctica elegida para un grupo propio: cancela la activa y empieza a activar la nueva (BattleTacticService). */
    @Transactional
    public List<String> chooseTactic(Long gameId, Long userId, Long stackId, Long tacticId) {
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
        BattleStack stack = stackId == null ? null : stacks.findById(stackId).orElse(null);
        if (stack == null || !stack.getSide().getId().equals(side.getId()) || stack.getShipCount() <= 0) {
            return List.of("Ese grupo no es tuyo.");
        }
        String error = tactics.choose(stack, tacticId == null ? null : tacticTypes.findById(tacticId).orElse(null),
                battle.getTurnNumber() + 1);
        if (error != null) {
            return List.of(error);
        }
        stacks.save(stack);
        return List.of();
    }
}
