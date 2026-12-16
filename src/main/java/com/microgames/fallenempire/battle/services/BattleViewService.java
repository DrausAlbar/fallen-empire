package com.microgames.fallenempire.battle.services;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.microgames.fallenempire.battle.entities.ModifierOperation;
import com.microgames.fallenempire.battle.entities.OrderTypeModifier;
import com.microgames.fallenempire.battle.repository.OrderTypeModifierRepository;
import com.microgames.fallenempire.battle.combat.InfoFormulas;
import com.microgames.fallenempire.battle.dto.BattleView;
import com.microgames.fallenempire.player.PlayerTag;
import com.microgames.fallenempire.player.PlayerTagService;
import com.microgames.fallenempire.player.PlayerStatsService;
import com.microgames.fallenempire.battle.entities.Battle;
import com.microgames.fallenempire.battle.entities.BattleAcquisition;
import com.microgames.fallenempire.battle.entities.BattleOrder;
import com.microgames.fallenempire.battle.entities.BattleSide;
import com.microgames.fallenempire.battle.entities.BattleStack;
import com.microgames.fallenempire.battle.entities.BattleStatus;
import com.microgames.fallenempire.battle.entities.BattleTurnLog;
import com.microgames.fallenempire.battle.entities.BattleVisibility;
import com.microgames.fallenempire.battle.entities.BattleZone;
import com.microgames.fallenempire.battle.entities.MissionPhase;
import com.microgames.fallenempire.battle.entities.OrderBehavior;
import com.microgames.fallenempire.battle.entities.OrderType;
import com.microgames.fallenempire.battle.combat.StatResolver;
import com.microgames.fallenempire.battle.entities.ModifierStat;
import com.microgames.fallenempire.battle.entities.MovementMode;
import com.microgames.fallenempire.battle.entities.SensorType;
import com.microgames.fallenempire.battle.repository.BattleActiveModifierRepository;
import com.microgames.fallenempire.battle.entities.StrategyType;
import com.microgames.fallenempire.battle.entities.ShipClass;
import com.microgames.fallenempire.battle.entities.ShipClassWeapon;
import com.microgames.fallenempire.battle.entities.Weapon;
import com.microgames.fallenempire.battle.entities.WeaponRange;
import com.microgames.fallenempire.battle.repository.WeaponRangeRepository;
import com.microgames.fallenempire.battle.entities.SideRole;
import com.microgames.fallenempire.battle.entities.StackStatus;
import com.microgames.fallenempire.battle.maneuvers.StackManeuvers;
import com.microgames.fallenempire.battle.maneuvers.ZoneGeometry;
import com.microgames.fallenempire.battle.orders.OrderContext;
import com.microgames.fallenempire.battle.orders.OrderRejection;
import com.microgames.fallenempire.battle.orders.OrderValidator;
import com.microgames.fallenempire.battle.repository.BattleAcquisitionRepository;
import com.microgames.fallenempire.battle.repository.BattleOrderRepository;
import com.microgames.fallenempire.battle.repository.BattleRepository;
import com.microgames.fallenempire.battle.repository.BattleSideRepository;
import com.microgames.fallenempire.battle.repository.BattleStackRepository;
import com.microgames.fallenempire.battle.repository.BattleTurnLogRepository;
import com.microgames.fallenempire.battle.repository.BattleVisibilityRepository;
import com.microgames.fallenempire.battle.repository.BattleZoneRepository;
import com.microgames.fallenempire.battle.repository.OrderTypeRepository;
import com.microgames.fallenempire.battle.repository.ShipClassWeaponRepository;
import com.microgames.fallenempire.battle.rules.BattleRules;
import com.microgames.fallenempire.battle.rules.GroupNames;
import com.microgames.fallenempire.game.entities.Game;
import com.microgames.fallenempire.game.repository.GameRepository;

/**
 * Construye lo que ve un jugador de su batalla. Del enemigo solo se muestra lo que permite la información
 * acumulada sobre cada grupo (tamaño, número aproximado, clase, estado) y un indicador general sin cifras.
 */
@Service
public class BattleViewService {

    private static final int MAX_REPORTS = 8;

    private final GameRepository games;
    private final BattleSideRepository sides;
    private final BattleStackRepository stacks;
    private final BattleOrderRepository orders;
    private final BattleVisibilityRepository visibilities;
    private final BattleZoneRepository zones;
    private final OrderTypeRepository orderTypes;
    private final BattleTurnLogRepository logs;
    private final BattleOrderService orderService;
    private final OrderValidator validator;
    private final ShipClassWeaponRepository loadouts;
    private final BattleAcquisitionRepository acquisitions;

    private final PlayerTagService playerTags;
    private final BattleRepository battles;
    private final WeaponRangeRepository weaponRanges;
    private final PlayerStatsService playerStats;
    private final BattleStrategyService strategies;
    private final BattleActiveModifierRepository activeModifiers;
    private final OrderTypeModifierRepository orderModifiers;

    public BattleViewService(GameRepository games, BattleSideRepository sides, BattleStackRepository stacks,
                             BattleOrderRepository orders, BattleVisibilityRepository visibilities,
                             BattleZoneRepository zones, OrderTypeRepository orderTypes,
                             BattleTurnLogRepository logs, BattleOrderService orderService,
                             OrderValidator validator, ShipClassWeaponRepository loadouts,
                             BattleAcquisitionRepository acquisitions, PlayerTagService playerTags,
                             PlayerStatsService playerStats, BattleRepository battles,
                             WeaponRangeRepository weaponRanges, BattleStrategyService strategies,
                             BattleActiveModifierRepository activeModifiers,
                             OrderTypeModifierRepository orderModifiers) {
        this.activeModifiers = activeModifiers;
        this.orderModifiers = orderModifiers;
        this.strategies = strategies;
        this.battles = battles;
        this.weaponRanges = weaponRanges;
        this.playerTags = playerTags;
        this.playerStats = playerStats;
        this.loadouts = loadouts;
        this.acquisitions = acquisitions;
        this.games = games;
        this.sides = sides;
        this.stacks = stacks;
        this.orders = orders;
        this.visibilities = visibilities;
        this.zones = zones;
        this.orderTypes = orderTypes;
        this.logs = logs;
        this.orderService = orderService;
        this.validator = validator;
    }

    /**
     * Marca ligera de la batalla que ve el usuario (id, turno y estado): cambia al resolverse un turno o al empezar
     * otra batalla. La página la consulta cada pocos segundos y solo se recarga cuando cambia. "none" si no ve ninguna.
     */
    @Transactional(readOnly = true)
    public String stateStamp(Long gameId, Long userId, boolean staff) {
        Optional<Battle> battle = sides.findFirstByBattleGameIdAndUserIdOrderByBattleIdDesc(gameId, userId)
                .map(BattleSide::getBattle);
        if (battle.isEmpty() && staff) {
            battle = battles.findFirstByGameIdOrderByIdDesc(gameId);
        }
        // Cuántos bandos han pulsado "Empezar": la pantalla previa se recarga cuando el rival lo pulsa.
        return battle.map(b -> b.getId() + "-" + b.getTurnNumber() + "-" + b.getStatus() + "-"
                + sides.findByBattleId(b.getId()).stream().filter(BattleSide::isReady).count()).orElse("none");
    }

    /**
     * Vista de la batalla del usuario en la partida; vacío si no tiene ninguna.
     * El personal (moderadores y master) que no juega en ella la ve como espectador: la última batalla de la
     * partida desde el bando viewAs (el atacante si es null), con toda la información de los dos bandos y sin órdenes.
     */
    @Transactional(readOnly = true)
    public Optional<BattleView> getView(Long gameId, Long userId, boolean staff, SideRole viewAs) {
        Optional<BattleSide> found = sides.findFirstByBattleGameIdAndUserIdOrderByBattleIdDesc(gameId, userId);
        boolean spectator = found.isEmpty();
        if (spectator) {
            if (!staff) {
                return Optional.empty();
            }
            SideRole role = viewAs == null ? SideRole.ATTACKER : viewAs;
            found = battles.findFirstByGameIdOrderByIdDesc(gameId)
                    .flatMap(b -> sides.findByBattleId(b.getId()).stream()
                            .filter(sd -> sd.getSideRole() == role).findFirst());
            if (found.isEmpty()) {
                return Optional.empty();
            }
        }
        BattleSide ownSide = found.get();
        Battle battle = ownSide.getBattle();
        Game game = games.findById(gameId)
                .orElseThrow(() -> new IllegalStateException("La partida no existe."));

        BattleSide enemySide = sides.findByBattleId(battle.getId()).stream()
                .filter(s -> !s.getId().equals(ownSide.getId())).findFirst()
                .orElseThrow(() -> new IllegalStateException("Falta el bando enemigo."));

        List<BattleStack> all = stacks.findBySideBattleId(battle.getId());
        List<BattleStack> ownStacks = all.stream()
                .filter(s -> s.getSide().getId().equals(ownSide.getId()))
                .sorted(Comparator.comparing(BattleStack::getId)).toList();
        // Velocidad con sus modificadores (estrategias), para los viajes que muestra el menú.
        StatResolver speedStats = new StatResolver(activeModifiers.findBySideBattleId(battle.getId()),
                battle.getTurnNumber() + 1);
        for (BattleStack s : ownStacks) {
            s.setSpeedFactor(speedStats.apply(ModifierStat.SPEED, s, 1.0));
        }
        List<BattleStack> enemyStacks = all.stream()
                .filter(s -> s.getSide().getId().equals(enemySide.getId()))
                .sorted(Comparator.comparing(BattleStack::getId)).toList();

        int turn = battle.getTurnNumber() + 1;
        boolean active = battle.getStatus() == BattleStatus.ACTIVE;
        long deadline = orderService.secondsToDeadline(game, battle, Instant.now());
        boolean ordersOpen = active && deadline > 0;
        boolean canOrder = ordersOpen && !spectator;   // el espectador ve el plazo, pero no da órdenes

        Map<Long, BattleOrder> given = new HashMap<>();
        for (BattleOrder o : orders.findByStackSideBattleIdAndTurnNumber(battle.getId(), turn)) {
            if (o.getStack().getSide().getId().equals(ownSide.getId())) {
                given.put(o.getStack().getId(), o);
            }
        }

        Map<Long, Double> infoByStack = new HashMap<>();
        for (BattleVisibility v : visibilities.findByObserverSideId(ownSide.getId())) {
            infoByStack.put(v.getTargetStack().getId(), v.getInfo());
        }
        if (spectator) {
            enemyStacks.forEach(e -> infoByStack.put(e.getId(), 100.0));   // el espectador lo ve todo
        }
        // Lo que el enemigo sabe de cada grupo propio (sin fila todavía: el suelo).
        Map<Long, Double> enemyInfoByStack = new HashMap<>();
        for (BattleVisibility v : visibilities.findByObserverSideId(enemySide.getId())) {
            enemyInfoByStack.put(v.getTargetStack().getId(), v.getInfo());
        }

        // Nombres: los propios con su nombre; los enemigos con un indicativo que no revela nada.
        Set<Long> enemyIds = new HashSet<>();
        enemyStacks.forEach(e -> enemyIds.add(e.getId()));
        java.util.function.Function<Long, String> enemyName = id -> enemyIds.contains(id)
                ? GroupNames.enemy(battle.getSeed(), ownSide.getId(), id)
                : "destruido";
        // Fijaciones de cada grupo propio sobre los enemigos (para el estado de sus armas).
        Map<Long, List<BattleAcquisition>> aimsByStack = new HashMap<>();
        for (BattleAcquisition a : acquisitions.findByAttackerStackSideBattleId(battle.getId())) {
            if (a.getAttackerStack().getSide().getId().equals(ownSide.getId())
                    && enemyIds.contains(a.getTargetStack().getId())) {
                aimsByStack.computeIfAbsent(a.getAttackerStack().getId(), k -> new ArrayList<>()).add(a);
            }
        }

        List<BattleZone> zoneList = zones.findAllByOrderByAxisIndex();
        // Nombres desde el punto de vista de quien mira: sus zonas tal cual y las del enemigo con "enemigo/a".
        Map<Integer, String> zoneNames = new HashMap<>();
        for (BattleZone z : zoneList) {
            zoneNames.put(z.getAxisIndex(), viewerZoneName(z.getName(), z.getAxisIndex(), ownSide.getSideRole()));
        }

        // ---------- Grupos propios con sus órdenes ----------
        List<OrderType> types = canOrder
                ? orderTypes.findAll().stream().filter(OrderType::isPlayerSelectable)
                        .sorted(Comparator.comparingInt((OrderType t) -> orderGroup(t).ordinal())
                                .thenComparing(OrderType::getId)).toList()
                : List.of();
        OrderContext ctx = canOrder ? orderService.buildContext(turn, ownSide, ownStacks, given.values()) : null;
        ZoneGeometry geometry = new ZoneGeometry(zoneList);

        // Objetivos de incursión: grupos enemigos con la posición fijada (nivel ≥ 1), descritos según lo que se sabe.
        List<BattleStack> strikeCandidates = canOrder
                ? enemyStacks.stream().filter(e -> ctx.enemyLevel(e.getId()) >= 1).toList()
                : List.of();
        List<BattleView.TargetOption> strikeTargets = new ArrayList<>();
        for (BattleStack e : strikeCandidates) {
            BattleView.UnitCard card = enemyCard(e, enemyName.apply(e.getId()), infoByStack.getOrDefault(e.getId(), 0.0),
                    InfoFormulas.stableOffset(battle.getSeed(), ownSide.getId(), e.getId()), turn);
            int ez = StackManeuvers.zoneAt(e, turn);
            String zone = shortName(zoneNames.getOrDefault(ez, "Zona " + ez));
            String label = card.name() + " · " + card.title() + " en " + zone + (card.detail() != null ? " (" + card.detail() + ")" : "");
            strikeTargets.add(new BattleView.TargetOption(e.getId(), label, "ENEMY"));
        }

        // Refuerzos pedidos este turno: grupo que recibe -> grupo que se une. Los dos quedan ocupados.
        Map<Long, String> reinforcedBy = new HashMap<>();
        for (BattleOrder o : given.values()) {
            if (o.getOrderType().getBehavior() == OrderBehavior.REINFORCE && o.getTargetStack() != null) {
                reinforcedBy.put(o.getTargetStack().getId(), "Recibe refuerzos de " + GroupNames.own(o.getStack()));
            } else if (o.getOrderType().getBehavior() == OrderBehavior.ENERGY_TRANSFER && o.getTargetStack() != null) {
                reinforcedBy.putIfAbsent(o.getTargetStack().getId(), "Recibe energía de " + GroupNames.own(o.getStack()));
            }
        }
        List<BattleView.StackView> stackViews = new ArrayList<>();
        for (BattleStack s : ownStacks) {
            BattleOrder g = given.get(s.getId());
            List<BattleStack> candidates = canOrder ? reinforceCandidates(s, ownStacks, ctx) : List.of();
            List<BattleView.OrderOption> options = canOrder
                    && !reinforcedBy.containsKey(s.getId())
                    ? optionsFor(s, g, types, ctx, candidates, strikeCandidates, transferCandidates(s, ownStacks, ctx),
                            geometry, zoneNames)
                    : List.of();
            List<BattleView.TargetOption> targets = new ArrayList<>();
            for (BattleStack c : candidates) {
                targets.add(new BattleView.TargetOption(c.getId(),
                        GroupNames.own(c) + " (" + c.getShipCount() + " naves)", "ALLY"));
            }
            if (canOrder) {
                for (BattleStack c : transferCandidates(s, ownStacks, ctx)) {
                    int room = (int) Math.round(StackManeuvers.energyTransferAmount(s, c));
                    targets.add(new BattleView.TargetOption(c.getId(), GroupNames.own(c) + " · "
                            + c.getShipClass().getName() + " (+" + room + " escudo)", "ALLY_ZONE"));
                }
            }
            targets.addAll(strikeTargets);
            if (canOrder) {
                targets.addAll(retreatTargets(s, turn, geometry, zoneNames));
                for (OrderType type : types) {
                    if (StackManeuvers.hasDestinationChoice(type)) {
                        targets.addAll(destinationTargets(s, type, geometry, zoneNames));
                    }
                }
            }
            stackViews.add(new BattleView.StackView(
                    s.getId(),
                    GroupNames.own(s),
                    s.getShipClass().getName(),
                    zoneNames.getOrDefault(StackManeuvers.zoneAt(s, turn), "Zona " + StackManeuvers.zoneAt(s, turn)),
                    s.getShipCount(),
                    hullPercent(s),
                    shieldPercent(s),
                    shownStatusLabel(s, g, reinforcedBy.get(s.getId())),
                    shownStatusKind(s, g, reinforcedBy.get(s.getId())),
                    missionLabel(s),
                    weaponsOf(s, turn, aimsByStack.getOrDefault(s.getId(), List.of()), enemyName),
                    exposure(enemyInfoByStack.get(s.getId())),
                    givenOrderLabel(s, g, reinforcedBy, zoneNames),
                    options,
                    targets,
                    details(s),
                    ShipIcons.silhouette(s.getShipClass())));
        }

        // ---------- Gráfico de zonas: rectángulos propios y contactos enemigos ----------
        List<BattleView.ZoneView> zoneViews = new ArrayList<>();
        for (BattleZone z : zoneList) {
            List<BattleView.UnitCard> ownCards = new ArrayList<>();
            for (BattleStack s : ownStacks) {
                if (StackManeuvers.zoneAt(s, turn) == z.getAxisIndex()) {   // en viaje: la zona por la que pasa
                    ownCards.add(new BattleView.UnitCard(s.getId(), GroupNames.own(s), s.getShipClass().getName(),
                            s.getShipCount(), hullPercent(s), shieldPercent(s),
                            shownStatusLabel(s, given.get(s.getId()), reinforcedBy.get(s.getId())), missionLabel(s),
                            false, true, given.containsKey(s.getId()), -1,
                            shownStatusKind(s, given.get(s.getId()), reinforcedBy.get(s.getId())),
                            weaponsOf(s, turn, aimsByStack.getOrDefault(s.getId(), List.of()), enemyName),
                            exposure(enemyInfoByStack.get(s.getId())),
                            ShipIcons.insignia(s.getShipClass())));
                }
            }
            List<BattleView.UnitCard> enemyCards = new ArrayList<>();
            for (BattleStack e : enemyStacks) {
                Double info = infoByStack.get(e.getId());
                if (StackManeuvers.zoneAt(e, turn) == z.getAxisIndex() && info != null && info > 0) {
                    enemyCards.add(enemyCard(e, enemyName.apply(e.getId()), info,
                            InfoFormulas.stableOffset(battle.getSeed(), ownSide.getId(), e.getId()), turn));
                }
            }
            zoneViews.add(new BattleView.ZoneView(zoneNames.get(z.getAxisIndex()), ownCards, enemyCards));
        }
        // El eje es absoluto: el defensor lo ve de su reserva a la enemiga, es decir, al revés.
        if (ownSide.getSideRole() == SideRole.DEFENDER) {
            Collections.reverse(zoneViews);
        }

        // ---------- Indicadores ----------
        int ownShips = ownStacks.stream().mapToInt(BattleStack::getShipCount).sum();
        int detectedGroups = 0;
        int undetected = 0;
        for (BattleStack e : enemyStacks) {
            if (InfoFormulas.level(infoByStack.getOrDefault(e.getId(), 0.0)) >= 1) {
                detectedGroups++;
            } else if (!infoByStack.containsKey(e.getId())) {
                undetected++;   // todavía sin calcular (antes del primer turno)
            }
        }

        String resultLabel = null;
        String endReasonLabel = null;
        if (!active) {
            if (battle.getWinnerRole() == null) {
                resultLabel = "Empate";
            } else if (spectator) {
                resultLabel = battle.getWinnerRole() == SideRole.ATTACKER ? "Gana el atacante" : "Gana el defensor";
            } else {
                resultLabel = battle.getWinnerRole() == ownSide.getSideRole() ? "Victoria" : "Derrota";
            }
            endReasonLabel = battle.getEndReason() == null ? null : switch (battle.getEndReason()) {
                case GOAL_ACHIEVED -> "Objetivo cumplido";
                case MORALE -> "Moral agotada";
                case ANNIHILATION -> "Aniquilación";
                case TURN_LIMIT -> "Límite de " + BattleRules.MAX_TURNS + " turnos";
                case SUPPLIES -> "Sin suministros";
            };
        }

        // ---------- Resumen de lo ocurrido (el más reciente primero) ----------
        List<BattleTurnLog> allLogs = logs.findByBattleIdOrderByTurnNumber(battle.getId());
        int from = Math.max(0, allLogs.size() - MAX_REPORTS);
        List<BattleView.ReportLine> reports = new ArrayList<>();
        for (int i = allLogs.size() - 1; i >= from; i--) {
            BattleTurnLog l = allLogs.get(i);
            String text = l.summaryFor(ownSide.getSideRole());
            TurnSummaryBuilder.SideTurnReport report = TurnReportJson.read(text);
            List<String> lines = report != null ? List.of()
                    : text == null || text.isBlank()
                            ? List.of("Sin resumen disponible para este turno.")
                            : Arrays.asList(text.split("\n"));
            reports.add(new BattleView.ReportLine(l.getTurnNumber(), report, lines));
        }

        return Optional.of(new BattleView(
                battle.getId(),
                gameId,
                turn,
                !active,
                resultLabel,
                endReasonLabel,
                ordersOpen,
                deadline,
                orderService.orderWindowSeconds(game, battle),
                game.getSpeedFactor(),
                new BattleView.SideStats((int) Math.round(ownSide.getMorale()), (int) Math.round(ownSide.getSupplies()),
                        ownSide.getCommandPoints(), ownShips),
                playerTag(ownSide),
                playerTag(enemySide),
                detectedGroups,
                undetected,
                zoneViews,
                stackViews,
                reports,
                spectator,
                ownSide.getSideRole().name(),
                strategyView(ownSide, active && !spectator),
                spectator ? strategyView(enemySide, false) : null,
                battle.getGoal().getLabel(),
                battle.getGoal().getObjective(),
                battle.getName(),
                active && (!ownSide.isReady() || !enemySide.isReady()),
                ownSide.isReady(),
                enemySide.isReady()));
    }

    /** Estrategia de un bando para la cabecera; canChoose: el jugador puede elegir la del próximo ciclo. */
    private BattleView.StrategyView strategyView(BattleSide side, boolean canChoose) {
        StrategyType current = side.getCurrentStrategy();
        StrategyType pending = side.getPendingStrategy();
        Long selectedId = pending != null ? pending.getId() : current != null ? current.getId() : null;
        List<BattleView.StrategyOption> options = new ArrayList<>();
        for (StrategyType t : strategies.available()) {
            boolean selected = selectedId != null ? t.getId().equals(selectedId) : t.isDefaultStrategy();
            options.add(new BattleView.StrategyOption(t.getId(), t.getName(), t.getDescription(), t.getCommandCost(),
                    selected));
        }
        return new BattleView.StrategyView(
                current != null ? current.getName() : null,
                current != null ? current.getDescription() : null,
                side.getStrategyEndsAtTurn(),
                pending != null ? pending.getId() : null,
                pending != null ? pending.getName() : null,
                options,
                canChoose && !options.isEmpty());
    }

    /**
     * Texto de la orden de este turno. Un refuerzo ocupa a los dos grupos: el que se une muestra a quién refuerza y el
     * que lo recibe, de quién (no admite otras órdenes).
     */
    private static String givenOrderLabel(BattleStack s, BattleOrder g, Map<Long, String> reinforcedBy,
                                          Map<Integer, String> zoneNames) {
        String receiving = reinforcedBy.get(s.getId());
        if (receiving != null) {
            return receiving;
        }
        if (g == null) {
            return null;
        }
        String label = g.getOrderType().getName() + " (" + g.getCommitmentPercent() + " %)";
        if ((g.getOrderType().getBehavior() == OrderBehavior.REINFORCE
                || g.getOrderType().getBehavior() == OrderBehavior.ENERGY_TRANSFER) && g.getTargetStack() != null) {
            return label + " a " + GroupNames.own(g.getTargetStack());
        }
        if (g.getTargetZone() != null) {
            return label + " hacia " + shortName(zoneNames.getOrDefault(g.getTargetZone(), "Zona " + g.getTargetZone()));
        }
        return label;
    }

    // ---------- Órdenes disponibles ----------

    /** Grupos propios a los que este grupo podría sumarse con REINFORCE: misma clase y zona, en posición y sin órdenes. */
    private List<BattleStack> reinforceCandidates(BattleStack stack, List<BattleStack> own, OrderContext ctx) {
        return own.stream()
                .filter(c -> !c.getId().equals(stack.getId()))
                .filter(c -> c.getShipClass().getId().equals(stack.getShipClass().getId()))
                .filter(c -> c.getZoneIndex() == stack.getZoneIndex())
                .filter(c -> c.getStatus() == StackStatus.IN_POSITION)
                .filter(c -> !ctx.reinforcingStackIds().contains(c.getId()))
                .filter(c -> !ctx.committedStackIds().contains(c.getId()))
                .toList();
    }

    /** Grupos propios de su zona a los que podría transferir escudo. */
    private static List<BattleStack> transferCandidates(BattleStack stack, List<BattleStack> own, OrderContext ctx) {
        return own.stream().filter(c -> OrderValidator.validTransferTarget(stack, c, ctx)).toList();
    }

    /** Motivos por los que una orden no aparece en el menú: no la puede ejecutar ese grupo o desde esa zona. */
    private static final Set<OrderRejection> HIDDEN = EnumSet.of(OrderRejection.STACK_BUSY,
            OrderRejection.CLASS_NOT_ALLOWED, OrderRejection.ORIGIN_DEPTH, OrderRejection.INVALID_DESTINATION,
            OrderRejection.RETREAT_ZONE_INVALID, OrderRejection.NOT_SELECTABLE, OrderRejection.NOTHING_TO_CANCEL);

    /**
     * Menú de órdenes del grupo: solo las que esa clase puede ejecutar desde su zona. Las que no se pueden dar ahora
     * (enfriamiento, tope de grupos...) aparecen desactivadas con el motivo. Un grupo ocupado solo ve la retirada,
     * si su misión aún se puede cancelar; replegándose, en retirada o de vuelta, nada.
     */
    /** Tipos de orden del menú, en el orden en que salen: ataques, acciones, reconocimiento, movimientos y el resto. */
    enum OrderGroup {
        ATTACK("Ataque"), ACTION("Acciones"), RECON("Reconocimiento"), MOVEMENT("Movimiento"), OTHER("Otras");

        final String label;

        OrderGroup(String label) {
            this.label = label;
        }
    }

    static OrderGroup orderGroup(OrderType t) {
        OrderBehavior b = t.getBehavior();
        String code = t.getCode() == null ? "" : t.getCode();
        if (b == OrderBehavior.STRIKE || b == OrderBehavior.BARRAGE
                || java.util.Set.of("BOMBARD", "ATTACK_ORDER", "AIR_SUPERIORITY", "SUPPORT_FIRE").contains(code)) {
            return OrderGroup.ATTACK;
        }
        if (b == OrderBehavior.ENERGY_TRANSFER
                || java.util.Set.of("EVASION_ORDER", "DRAW_FIRE", "QUICK_DEFENSE").contains(code)) {
            return OrderGroup.ACTION;
        }
        if ("RECON".equals(code) || "HIGH_POWER_SCAN".equals(code)) {
            return OrderGroup.RECON;
        }
        if (b == OrderBehavior.FALL_BACK || b == OrderBehavior.WITHDRAW || t.getMovementMode() == MovementMode.ADVANCE) {
            return OrderGroup.MOVEMENT;
        }
        return OrderGroup.OTHER;
    }

    private List<BattleView.OrderOption> optionsFor(BattleStack stack, BattleOrder given, List<OrderType> types,
                                                    OrderContext ctx, List<BattleStack> candidates,
                                                    List<BattleStack> strikeCandidates,
                                                    List<BattleStack> transferCandidates, ZoneGeometry geometry,
                                                    Map<Integer, String> zoneNames) {
        // Una vez dada la orden solo se puede sustituir por el repliegue o la retirada (y si ya es una de ellas, no
        // hay nada que hacer). Mantener posición es la orden por defecto: no bloquea, se puede cambiar por cualquier otra.
        if (given != null && (given.getOrderType().getBehavior() == OrderBehavior.FALL_BACK
                || given.getOrderType().getBehavior() == OrderBehavior.WITHDRAW)) {
            return List.of();
        }
        boolean locked = given != null && given.getOrderType().getBehavior() != OrderBehavior.HOLD;
        boolean busy = stack.getStatus() != StackStatus.IN_POSITION;
        // La artillería que espera su andanada y el grupo que ejecuta una orden con efecto solo pueden cancelarla con
        // la retirada, como un grupo en misión.
        boolean barrage = StackManeuvers.barragePending(stack, ctx.currentTurn())
                || StackManeuvers.effectActive(stack, ctx.currentTurn());
        List<BattleView.OrderOption> result = new ArrayList<>();
        for (OrderType type : types) {
            boolean fallBack = type.getBehavior() == OrderBehavior.FALL_BACK;
            boolean withdraw = type.getBehavior() == OrderBehavior.WITHDRAW;
            // En misión solo cabe la retirada; en posición con una orden ya dada, solo el repliegue.
            if (busy || barrage ? !withdraw : (locked && !fallBack)) {
                continue;
            }
            boolean reinforce = type.getBehavior() == OrderBehavior.REINFORCE;
            boolean strike = type.getBehavior() == OrderBehavior.STRIKE;
            boolean transfer = type.getBehavior() == OrderBehavior.ENERGY_TRANSFER;
            String targetKind = reinforce ? "ALLY" : strike ? "ENEMY" : fallBack ? "ZONE" : transfer ? "ALLY_ZONE"
                    : StackManeuvers.hasDestinationChoice(type) ? destinationKind(type) : null;
            boolean hold = type.getBehavior() == OrderBehavior.HOLD;
            List<Integer> percents = busy || barrage || hold || withdraw
                    || OrderValidator.wholeGroup(type.getBehavior())
                    ? List.of(100)
                    : Arrays.stream(BattleRules.COMMITMENT_OPTIONS)
                            .filter(p -> p <= type.getCommitmentPercent()).boxed().collect(Collectors.toList());
            if (percents.isEmpty()) {
                continue;
            }
            int percent = percents.get(percents.size() - 1);
            List<BattleStack> pool = reinforce ? candidates : strike ? strikeCandidates
                    : transfer ? transferCandidates : List.of();
            BattleStack target = pool.isEmpty() ? null : pool.get(0);

            Optional<OrderRejection> rejection = validator.validate(stack, type, percent, target, ctx);
            if (rejection.isPresent() && (HIDDEN.contains(rejection.get()) || !reachable(stack, type))) {
                continue;
            }
            String hint = orderHint(stack, type, ctx.currentTurn(), geometry, zoneNames);
            List<String> scale = missionScale(stack, type, percents);
            if (rejection.isEmpty()) {
                result.add(new BattleView.OrderOption(type.getId(), type.getName(), true, null, hint, targetKind,
                        percents, hold, scale, orderFacts(type), orderGroup(type).label));
                continue;
            }
            String reason = rejection.get().getMessage();
            if (rejection.get() == OrderRejection.ON_COOLDOWN) {
                int from = ctx.availableFromTurn(stack.getId(), type.getId());
                int left = from - ctx.currentTurn();
                reason = from == StackManeuvers.COOLDOWN_AFTER_MISSION
                        ? "En enfriamiento: empieza a contar cuando el grupo termine de retirarse."
                        : "En enfriamiento: disponible en " + left + (left == 1 ? " turno." : " turnos.");
            } else if (reinforce && target == null) {
                reason = "No hay otro grupo de la misma clase en esta zona, en posición y sin órdenes.";
            } else if (strike && target == null) {
                reason = "No hay ningún grupo enemigo con la posición fijada.";
            } else if (transfer && target == null) {
                reason = "No hay otro grupo propio en esta zona.";
            } else if (rejection.get() == OrderRejection.NOT_ENOUGH_COMMAND) {
                reason = "Faltan puntos de mando: cuesta " + type.getCommandPointCost() + " y hay "
                        + stack.getSide().getCommandPoints() + ".";
            } else if (rejection.get() == OrderRejection.DETECTED) {
                reason = "Detectado: el enemigo tiene fijada la posición del grupo. Espera a que la exposición baje"
                        + " de «Posición fijada».";
            } else if (rejection.get() == OrderRejection.WEAPON_RELOADING) {
                int left = stack.getSlot2ReadyAtTurn() - ctx.currentTurn();
                String weapon = loadouts.findByShipClassId(stack.getShipClass().getId()).stream()
                        .filter(l -> l.getSlot() == 2).map(l -> l.getWeapon().getName()).findFirst()
                        .orElse("Arma de distancia");
                reason = weapon + " recargando: disponible en " + left + (left == 1 ? " turno." : " turnos.");
            }
            result.add(new BattleView.OrderOption(type.getId(), type.getName(), false, reason, hint, targetKind,
                    percents, false, scale, orderFacts(type), orderGroup(type).label));
        }
        return result;
    }

    /**
     * La orden tiene sentido desde la posición del grupo, al margen del enfriamiento: clase permitida, zona de origen
     * y destino dentro del campo (o, en el repliegue, alguna zona detrás).
     */
    private static boolean reachable(BattleStack stack, OrderType type) {
        if (!type.getAllowedClasses().isEmpty() && type.getAllowedClasses().stream()
                .noneMatch(c -> c.getId().equals(stack.getShipClass().getId()))) {
            return false;
        }
        if (type.getBehavior() == OrderBehavior.FALL_BACK) {
            return !StackManeuvers.retreatZones(stack).isEmpty();
        }
        SideRole role = stack.getSide().getSideRole();
        int depth = BattleRules.depth(role, stack.getZoneIndex());
        if (depth < type.getMinOriginDepth() || depth > type.getMaxOriginDepth()) {
            return false;
        }
        return type.getZoneOffset() == 0 || type.getBehavior() == OrderBehavior.STRIKE
                || BattleRules.isValidZone(BattleRules.destinationZone(role, stack.getZoneIndex(), type.getZoneOffset()));
    }

    /** Texto de las órdenes tácticas (sin movimiento): efecto, duración, coste y enfriamiento. */
    private static String tacticalHint(OrderType type) {
        String cost = type.getCommandPointCost() > 0
                ? " Cuesta " + type.getCommandPointCost() + (type.getCommandPointCost() == 1 ? " punto" : " puntos")
                        + " de mando."
                : "";
        String cd = type.getCooldownTurns() > 0 ? " Enfriamiento " + turnsLabel(type.getCooldownTurns()) + "." : "";
        String duration = turnsLabel(Math.max(1, type.getDurationTurns()));
        return switch (type.getBehavior()) {
            case BARRAGE -> "Deja de disparar hasta que sus dos armas estén listas y entonces dispara todas a la vez,"
                    + " delatándose menos. Mientras espera solo puede retirarse." + cd;
            case ENERGY_TRANSFER -> "Pasa hasta el 10 % de su escudo máximo a otro grupo propio de su zona (lo que"
                    + " no le cabe se queda)." + cost + cd;
            case EFFECT -> switch (type.getCode()) {
                case "DRAW_FIRE" -> "Durante " + duration + " se delata más al disparar y regenera más escudo."
                        + cost + cd;
                case "ATTACK_ORDER" -> "Durante " + duration + " todos los grupos del bando aciertan más." + cost + cd;
                case "EVASION_ORDER" -> "Durante " + duration + " todos los grupos del bando esquivan más." + cost + cd;
                case "AIR_SUPERIORITY" -> "Durante " + duration + " gana el doble de rápido la información de los"
                        + " enemigos de su zona y los fija más rápido (×1,5), pero sus armas solo disparan a su propia"
                        + " zona." + cost + cd;
                case "QUICK_DEFENSE" -> "Durante " + duration + " sus armas disparan a los grupos enemigos más"
                        + " cercanos, fija los blancos algo antes e intercepta algo más de misiles, pero sus sensores"
                        + " pierden potencia." + cost + cd;
                case "HIGH_POWER_SCAN" -> "Durante " + duration + " sus sensores ganan potencia: mucho en su zona,"
                        + " algo a 1 zona y un poco a 2. A cambio, se le ve más (firma mayor)." + cost + cd;
                default -> "Efecto durante " + duration + "." + cost + cd;
            };
            default -> null;
        };
    }

    /** Qué hará la orden: destino y duración. */
    private static String orderHint(BattleStack stack, OrderType type, int turn, ZoneGeometry geometry,
                                    Map<Integer, String> zoneNames) {
        if (type.getBehavior() == OrderBehavior.HOLD) {
            return "Se queda en su zona y combate.";
        }
        if (type.getBehavior() == OrderBehavior.REINFORCE) {
            return "Se une a otro grupo de su clase en esta zona: suman naves, casco y escudo.";
        }
        if (type.getBehavior() == OrderBehavior.FALL_BACK) {
            return "Retrocede a la zona elegida a velocidad normal, combatiendo. No se puede cancelar.";
        }
        if (type.getBehavior() == OrderBehavior.WITHDRAW && StackManeuvers.effectActive(stack, turn)) {
            int zone = StackManeuvers.defaultRetreatZone(stack);
            int travel = geometry.travelTurns(stack.getZoneIndex(), zone, StackManeuvers.withdrawSpeed(stack));
            String name = stack.getEffectOrder() != null ? stack.getEffectOrder().getName() : "la orden";
            return "Cancela " + name + " y se retira a " + shortName(zoneNames.getOrDefault(zone, "Zona " + zone))
                    + " (" + turnsLabel(travel) + "), sin disparar y con más evasión. No se puede cancelar.";
        }
        if (type.getBehavior() == OrderBehavior.WITHDRAW && StackManeuvers.barragePending(stack, turn)) {
            int zone = StackManeuvers.defaultRetreatZone(stack);
            int travel = geometry.travelTurns(stack.getZoneIndex(), zone, StackManeuvers.withdrawSpeed(stack));
            return "Cancela la artillería y se retira a " + shortName(zoneNames.getOrDefault(zone, "Zona " + zone))
                    + " (" + turnsLabel(travel) + "), sin disparar y con más evasión. No se puede cancelar.";
        }
        String tactical = tacticalHint(type);
        if (tactical != null) {
            return tactical;
        }
        if (type.getBehavior() == OrderBehavior.WITHDRAW) {
            int zone = StackManeuvers.defaultRetreatZone(stack);
            int travel = StackManeuvers.retreatTurns(stack, zone, turn, geometry);
            return "Cancela la misión y vuelve a " + shortName(zoneNames.getOrDefault(zone, "Zona " + zone))
                    + " (" + turnsLabel(travel) + "), sin disparar y con más evasión. No se puede cancelar.";
        }
        if (type.isModifiersOnStation()) {
            return "Viaja a la zona objetivo (la suya o la siguiente), combatiendo por el camino. Al llegar, solo ese"
                    + " turno, su cañón de asalto pasa del 35 % al 70 % de eficacia a 1 zona, a cambio de esquivar menos"
                    + " (evasión ×0,8) y delatarse más al disparar el cañón (×1,5). Después vuelve a su zona sin ellas.";
        }
        if (type.getZoneOffset() == 0 || type.getBehavior() == OrderBehavior.STRIKE) {
            return null;
        }
        if (StackManeuvers.hasDestinationChoice(type)) {
            StringBuilder hint = new StringBuilder("Destino a elegir: de ").append(type.getZoneOffset())
                    .append(" a ").append(type.getMaxZoneOffset()).append(" zonas adelante");
            if (type.getDurationTurns() > 0) {
                hint.append(", ").append(turnsLabel(type.getDurationTurns())).append(" allí");
            }
            hint.append(type.isAutoReturn() ? ", vuelve al origen." : ".");
            return hint.toString();
        }
        int destination = BattleRules.destinationZone(stack.getSide().getSideRole(), stack.getZoneIndex(),
                type.getZoneOffset());
        if (!BattleRules.isValidZone(destination)) {
            return null;
        }
        int travel = geometry.travelTurns(stack.getZoneIndex(), destination, StackManeuvers.speed(stack));
        StringBuilder hint = new StringBuilder("Destino: ")
                .append(shortName(zoneNames.getOrDefault(destination, "Zona " + destination)))
                .append(" (").append(turnsLabel(travel)).append(" de viaje");
        if (type.getDurationTurns() > 0) {
            hint.append(", ").append(turnsLabel(type.getDurationTurns())).append(" allí");
        }
        hint.append(type.isAutoReturn() ? ", vuelve al origen)." : ").");
        return hint.toString();
    }

    /** Zonas a las que puede replegarse el grupo, con lo que tarda en llegar a cada una. */
    private static List<BattleView.TargetOption> retreatTargets(BattleStack stack, int turn, ZoneGeometry geometry,
                                                                Map<Integer, String> zoneNames) {
        List<BattleView.TargetOption> result = new ArrayList<>();
        for (int zone : StackManeuvers.retreatZones(stack)) {
            int travel = StackManeuvers.controlledRetreatTurns(stack, zone, geometry);
            String label = shortName(zoneNames.getOrDefault(zone, "Zona " + zone)) + " · " + turnsLabel(travel);
            result.add(new BattleView.TargetOption((long) zone, label, "ZONE"));
        }
        return result;
    }

    /** Tipo de objetivo de una orden con destino a elegir: uno por orden, porque cada una tiene sus zonas. */
    private static String destinationKind(OrderType type) {
        return (type.isModifiersOnStation() ? "AIM-" : "AHEAD-") + type.getId();
    }

    /** Destinos que puede elegir el grupo para la orden, con lo que tarda en llegar a cada uno. */
    private static List<BattleView.TargetOption> destinationTargets(BattleStack stack, OrderType type,
                                                                    ZoneGeometry geometry,
                                                                    Map<Integer, String> zoneNames) {
        List<BattleView.TargetOption> result = new ArrayList<>();
        List<Integer> zones = StackManeuvers.missionDestinations(stack, type);
        // El fuego de apoyo sale marcado a la zona más lejana que permite (la vecina); el resto, a la más cercana.
        boolean aim = type.isModifiersOnStation();
        Integer preferred = aim && !zones.isEmpty() ? zones.get(zones.size() - 1) : null;
        for (int zone : zones) {
            String name = shortName(zoneNames.getOrDefault(zone, "Zona " + zone));
            String label;
            if (zone == stack.getZoneIndex()) {
                label = name + " · su zona, sin viaje";
            } else {
                int travel = geometry.travelTurns(stack.getZoneIndex(), zone, StackManeuvers.speed(stack));
                label = name + " · " + turnsLabel(travel) + " de viaje";
            }
            result.add(new BattleView.TargetOption((long) zone, label, destinationKind(type),
                    preferred != null && zone == preferred));
        }
        return result;
    }

    private static String turnsLabel(int turns) {
        return turns + (turns == 1 ? " turno" : " turnos");
    }

    // ---------- Grupos enemigos según la información ----------

    /**
     * Lo que se ve de un grupo enemigo, por niveles: solo contacto (tamaño), posición fijada (clase de nave),
     * identificado (número de naves, aproximado hasta el estado), estado (número exacto, casco y escudo) e
     * información completa (enfriamiento de sus armas).
     */
    private BattleView.UnitCard enemyCard(BattleStack e, String name, double info, double offset, int turn) {
        int level = InfoFormulas.level(info);
        String size = e.getShipClass().getSize() == null ? "?" : e.getShipClass().getSize().getLabel();
        String title = level >= 1 ? e.getShipClass().getName() : "Grupo " + size;

        String shipsLabel = null;
        int[] range = InfoFormulas.countRange(e.getShipCount(), info, offset);
        if (range != null) {
            shipsLabel = range[0] == range[1]
                    ? range[0] + " naves"
                    : "≈ " + range[0] + "–" + range[1] + " naves";
        }
        boolean status = info >= InfoFormulas.STATUS_INFO;
        List<BattleView.WeaponView> weapons = info >= InfoFormulas.FULL_INFO ? enemyWeapons(e, turn) : List.of();
        return new BattleView.UnitCard(null, name, title, 0,
                status ? hullPercent(e) : -1, status ? shieldPercent(e) : -1,
                knowledgeLabel(info), shipsLabel, true, level >= 1, false, (int) Math.round(info), null, weapons,
                knowledge(info),
                level >= 1 ? ShipIcons.insignia(e.getShipClass()) : ShipIcons.contact(e.getShipClass()));
    }

    /** Armas de un grupo enemigo con información completa: solo el tipo y los turnos que le faltan para disparar. */
    private List<BattleView.WeaponView> enemyWeapons(BattleStack e, int turn) {
        List<BattleView.WeaponView> result = new ArrayList<>();
        for (ShipClassWeapon slot : loadouts.findByShipClassId(e.getShipClass().getId())) {
            int readyAt = slot.getSlot() == 1 ? e.getSlot1ReadyAtTurn() : e.getSlot2ReadyAtTurn();
            result.add(new BattleView.WeaponView(slot.getSlot(), slot.getWeapon().getName(), slot.getMounts(),
                    slot.getWeapon().getCooldownTurns(), Math.max(0, readyAt - turn), null, null, null, null,
                    0, 0, slot.getWeapon().isInterceptable(), List.of(), List.of(), slot.getWeapon().isService()));
        }
        result.sort(Comparator.comparingInt(BattleView.WeaponView::slot));
        return result;
    }

    /** Nivel de lo que se sabe de un grupo con esa información (lo mismo para los propios y los enemigos). */
    private static String knowledgeLabel(double info) {
        return knowledge(info).label();
    }

    private static BattleView.Exposure knowledge(double info) {
        if (info >= InfoFormulas.FULL_INFO) {
            return new BattleView.Exposure("Información completa", "full", 5, "fa-bullseye");
        }
        if (info >= InfoFormulas.STATUS_INFO) {
            return new BattleView.Exposure("Estado", "status", 4, "fa-magnifying-glass");
        }
        int level = InfoFormulas.level(info);
        if (level >= 2) {
            return new BattleView.Exposure("Identificado", "identified", 3, "fa-eye");
        }
        if (level == 1) {
            return new BattleView.Exposure("Posición fijada", "position", 2, "fa-location-crosshairs");
        }
        return new BattleView.Exposure("Solo contacto", "contact", 1, "fa-eye-slash");
    }

    /** Lo que el enemigo sabe de un grupo propio; sin fila todavía, el suelo. */
    private static BattleView.Exposure exposure(Double enemyInfo) {
        return knowledge(enemyInfo == null || enemyInfo <= 0 ? InfoFormulas.INFO_FLOOR : enemyInfo);
    }

    // ---------- Etiquetas ----------

    /** "Reserva (atacante)" -> "Reserva": en el gráfico las zonas se nombran por su posición, no por bando. */
    private static String shortName(String zoneName) {
        return zoneName.replaceAll("\\s*\\(.*\\)", "").trim();
    }

    /**
     * Nombre de una zona para quien la mira: las suyas sin más ("Frente") y las del enemigo marcadas ("Frente enemigo",
     * "Línea enemiga"), para distinguirlas. Tierra de nadie no es de nadie.
     */
    /**
     * Valor y riesgo de un reconocimiento con cada porcentaje de naves, para que el jugador elija: el valor es la
     * eficacia (InfoFormulas.reconEfficiency) y el riesgo, cuánto más se le ve (reconDetectionScale). Vacío si la
     * orden no es de reconocimiento.
     */
    private static List<String> missionScale(BattleStack stack, OrderType type, List<Integer> percents) {
        if (type.getReconZoneInfo() <= 0 && type.getReconNextZoneInfo() <= 0) {
            return List.of();
        }
        List<String> result = new ArrayList<>();
        for (int p : percents) {
            int ships = BattleRules.shipsSent(stack.getShipCount(), p);
            double efficiency = InfoFormulas.reconEfficiency(ships);
            double detection = InfoFormulas.reconDetectionScale(ships);
            String value = efficiency < 0.3 ? "Muy bajo" : efficiency < 0.55 ? "Bajo" : efficiency < 0.75 ? "Medio"
                    : efficiency < 0.88 ? "Alto" : "Muy alto";
            String risk = detection < 0.85 ? "Bajo" : detection < 1.05 ? "Medio" : detection < 1.2 ? "Alto" : "Muy alto";
            result.add(ships + (ships == 1 ? " nave" : " naves") + " · Valor: " + value + " ("
                    + Math.round(efficiency * 100) + " %) · Riesgo: " + risk);
        }
        return result;
    }

    /** Tierra de nadie: la zona central del eje. */
    private static final int MIDDLE_ZONE = (BattleRules.FIRST_ZONE + BattleRules.LAST_ZONE) / 2;

    static String viewerZoneName(String zoneName, int axisIndex, SideRole viewer) {
        String base = shortName(zoneName);
        boolean enemyZone = viewer == SideRole.ATTACKER
                ? axisIndex > MIDDLE_ZONE
                : axisIndex < MIDDLE_ZONE;
        if (!enemyZone) {
            return base;
        }
        return base + (base.endsWith("a") ? " enemiga" : " enemigo");
    }

    /** Munición de cada arma: marcador hasta que exista el sistema de suministros. */
    private static final String AMMO_PLACEHOLDER = "—";

    /**
     * Las dos armas del grupo: cuántos turnos le faltan a cada una para volver a disparar (0 = lista) y qué hace.
     * - Recargando: disparó y aún no está lista (blanco: al que disparó).
     * - Disparando: está lista y dispara en el turno que viene (disparó el último turno o tiene un blanco fijado).
     * - Apuntando: la fijación sobre su mejor blanco aún no llega a su umbral (con el porcentaje).
     * - Sin blanco.
     * Los blancos se nombran con el indicativo enemigo (o "destruido").
     */
    private List<BattleView.WeaponView> weaponsOf(BattleStack s, int turn, List<BattleAcquisition> aims,
                                                  java.util.function.Function<Long, String> enemyName) {
        int lastTurn = turn - 1;
        BattleAcquisition bestAim = aims.stream()
                .filter(a -> a.getProgress() > 0)
                .max(Comparator.comparingDouble(BattleAcquisition::getProgress)
                        .thenComparing(a -> -a.getTargetStack().getId()))
                .orElse(null);
        List<BattleView.WeaponView> result = new ArrayList<>();
        for (ShipClassWeapon slot : loadouts.findByShipClassId(s.getShipClass().getId())) {
            boolean first = slot.getSlot() == 1;
            int readyAt = first ? s.getSlot1ReadyAtTurn() : s.getSlot2ReadyAtTurn();
            Long lastTarget = first ? s.getSlot1TargetId() : s.getSlot2TargetId();
            Integer firedTurn = first ? s.getSlot1FiredTurn() : s.getSlot2FiredTurn();
            int toReady = Math.max(0, readyAt - turn);

            String state;
            String kind;
            String target = null;
            if (slot.getWeapon().isService()) {
                // Bahía de servicio: no dispara; repara tras el combate si el grupo está en posición.
                boolean inPosition = s.getStatus() == StackStatus.IN_POSITION;
                state = inPosition ? "Repara tras el combate" : "Solo repara en posición";
                kind = inPosition ? "service" : "idle";
            } else if (toReady > 0) {
                // En el bombardeo la recarga está en pausa: empieza al terminar (StackManeuvers.holdWeaponReloads).
                boolean paused = s.getMissionOrder() != null && s.getMissionOrder().isAutoReturn()
                        && s.getMissionOrder().isCovertStrike();
                state = paused ? "Recarga al terminar la misión" : "Recargando";
                kind = "reload";
                target = lastTarget != null ? enemyName.apply(lastTarget) : null;
            } else if (firedTurn != null && firedTurn == lastTurn && lastTarget != null) {
                state = "Disparando";
                kind = "fire";
                target = enemyName.apply(lastTarget);
            } else if (bestAim != null) {
                double lock = Math.max(1e-6, Math.min(1.0, slot.getWeapon().getLockThreshold()));
                target = enemyName.apply(bestAim.getTargetStack().getId());
                if (bestAim.getProgress() >= lock - 1e-9) {
                    // Lista y con el blanco fijado: dispara en el turno que viene.
                    state = "Disparando";
                    kind = "fire";
                } else {
                    state = "Apuntando " + (int) Math.round(100 * bestAim.getProgress() / lock) + " %";
                    kind = "aim";
                }
            } else {
                state = "Sin blanco";
                kind = "idle";
            }
            result.add(new BattleView.WeaponView(slot.getSlot(), slot.getWeapon().getName(), slot.getMounts(),
                    slot.getWeapon().getCooldownTurns(), toReady, state, kind, target, AMMO_PLACEHOLDER,
                    (int) Math.round(slot.getWeapon().getDamage()), (int) Math.round(slot.getWeapon().getPenetration()),
                    slot.getWeapon().isInterceptable(), slot.getWeapon().isService() ? List.of() : ranges(slot.getWeapon()),
                    weaponFacts(slot.getWeapon(), slot.getMounts(), s.getShipCount()), slot.getWeapon().isService()));
        }
        result.sort(Comparator.comparingInt(BattleView.WeaponView::slot));
        return result;
    }

    /** Casco y escudo en números, y las características de la clase para la ventana de órdenes. */
    private static BattleView.Details details(BattleStack s) {
        ShipClass c = s.getShipClass();
        long n = s.getShipCount();
        SensorType sensor = c.getSensorType();
        return new BattleView.Details(
                Math.round(s.getHullPool()), n * c.getHull(),
                Math.round(s.getShieldPool()), n * c.getShield(), n * c.getShieldRegen(),
                c.getArmor(), c.getEvasion(), c.getSignature(), StackManeuvers.speed(s),
                sensor == null ? "—" : sensor.getLabel(), sensor == null ? null : sensor.getDescription(),
                c.getSensors(),
                c.getSize() == null ? "—" : c.getSize().getLabel(), decimal(c.getAcquisition()),
                (int) Math.round(100 * c.getMissileDefense()), (int) Math.round(c.getShieldHardness()),
                sensor == null ? 0 : (int) Math.round(100 * sensor.getFalloff()),
                sensorRanges(c));
    }

    /** Firmas de referencia de un blanco pequeño, mediano y grande para la tabla de los sensores. */
    private static final int[] SENSOR_REFERENCE_SIGNATURES = { 10, 30, 80 };

    /** Tope de información que permiten los sensores de la clase de 0 a 4 zonas, sin modificadores de zona ni de orden. */
    private static List<BattleView.SensorRange> sensorRanges(ShipClass c) {
        SensorType sensor = c.getSensorType();
        double falloff = sensor == null ? 0 : sensor.getFalloff();
        List<BattleView.SensorRange> result = new ArrayList<>();
        for (int d = 0; d <= 4; d++) {
            List<BattleView.SensorCap> caps = new ArrayList<>();
            for (int sig : SENSOR_REFERENCE_SIGNATURES) {
                double cap = InfoFormulas.passiveCap(c.getSensors(), falloff, sig, 1.0, d);
                caps.add(new BattleView.SensorCap((int) Math.round(cap), knowledge(cap).kind()));
            }
            result.add(new BattleView.SensorRange(d, caps));
        }
        return result;
    }

    /** Ficha completa de un arma del grupo propio. */
    private static List<BattleView.Fact> weaponFacts(Weapon w, int mounts, int ships) {
        List<BattleView.Fact> f = new ArrayList<>();
        if (w.isService()) {
            return serviceFacts(w, mounts, ships);
        }
        f.add(new BattleView.Fact("Monturas", mounts + " por nave · " + (long) mounts * ships + " en el grupo",
                "Cada montura dispara una vez por andanada y tira su propio dado."));
        f.add(new BattleView.Fact("Daño por impacto", decimal(w.getDamage()), null));
        f.add(new BattleView.Fact("Penetración", decimal(w.getPenetration()),
                "Frente al blindaje y al escudo: cuanto más alta, más daño pasa del escudo al casco."));
        if (w.isInterceptable()) {
            f.add(new BattleView.Fact("Misil", "impacta seguro si no lo derriban",
                    "Lo pueden interceptar los antiaéreos enemigos y la defensa propia del blanco."));
        } else {
            f.add(new BattleView.Fact("Precisión", Math.round(100 * w.getAccuracy()) + " %",
                    "Probabilidad base de impacto, antes del alcance, el tamaño, el seguimiento y la información."));
            f.add(new BattleView.Fact("Seguimiento", decimal(w.getTrackingSpeed()),
                    "Frente a la evasión del blanco: las armas lentas fallan contra naves ágiles, sobre todo de cerca."));
            f.add(new BattleView.Fact("Resolución", decimal(w.getResolution()),
                    "Frente a la firma del blanco: con firma menor que la resolución, acierta menos."));
        }
        f.add(new BattleView.Fact("Fijación", Math.round(100 * w.getLockThreshold()) + " %",
                "Barra de fijación que necesita para disparar al blanco."));
        f.add(new BattleView.Fact("Recarga", turnsLabel(w.getCooldownTurns()),
                w.getCooldownTurns() == 0 ? "Dispara todos los turnos." : "Turnos sin disparar tras cada andanada."));
        if (w.getPreferredSize() != null) {
            f.add(new BattleView.Fact("Blanco preferido", w.getPreferredSize().getLabel(),
                    "Da más peso a los blancos de este tamaño al elegir a quién disparar."));
        }
        if (w.getInterceptCapacity() > 0) {
            f.add(new BattleView.Fact("Intercepción", w.getInterceptCapacity() + " misil por montura y turno",
                    "Protege su zona y la siguiente hacia el enemigo. Cada intento ocupa un arma, que ese turno no"
                            + " dispara."));
        }
        if (w.getRevealGain() > 0) {
            f.add(new BattleView.Fact("Delación", "+" + decimal(w.getRevealGain()) + " por andanada, hasta "
                    + decimal(w.getRevealCap()), "Información que da al enemigo sobre el grupo cada vez que dispara."));
        }
        return f;
    }

    /** Ficha de la bahía de servicio: lo que repara, a quién y cuándo. */
    private static List<BattleView.Fact> serviceFacts(Weapon w, int mounts, int ships) {
        long total = (long) mounts * ships;
        List<BattleView.Fact> f = new ArrayList<>();
        f.add(new BattleView.Fact("Bahías", mounts + " por nave · " + total + " en el grupo", null));
        f.add(new BattleView.Fact("Reparación", "+" + decimal(w.getRepairHull()) + " casco y +"
                + decimal(w.getRepairShield()) + " escudo por bahía y turno",
                "En el grupo: +" + decimal(w.getRepairHull() * total) + " casco y +"
                        + decimal(w.getRepairShield() * total) + " escudo por turno."));
        f.add(new BattleView.Fact("A quién", "al grupo propio más dañado de su zona, él incluido",
                "Por porcentaje: el casco al que menos casco le queda y el escudo al que menos escudo; lo que sobra"
                        + " pasa al siguiente."));
        f.add(new BattleView.Fact("Cuándo", "cada turno, tras el combate",
                "Solo si la nave de apoyo y el grupo reparado están en posición (no en viaje ni en misión)."));
        f.add(new BattleView.Fact("Naves perdidas", "no las recupera",
                "Repara el casco de las naves que quedan, como mucho hasta su máximo."));
        f.add(new BattleView.Fact("Suministros", "más adelante", "También repartirá suministros cuando existan."));
        return f;
    }

    /** Datos de una orden para la ventana: naves, destino, duración, enfriamiento, coste y efectos. */
    private List<BattleView.Fact> orderFacts(OrderType type) {
        List<BattleView.Fact> f = new ArrayList<>();
        OrderBehavior b = type.getBehavior();
        f.add(new BattleView.Fact("Naves", OrderValidator.wholeGroup(b) || b == OrderBehavior.HOLD
                || b == OrderBehavior.WITHDRAW ? "grupo entero" : "hasta el " + type.getCommitmentPercent() + " %", null));
        if (b == OrderBehavior.FALL_BACK) {
            f.add(new BattleView.Fact("Destino", "zona de la retaguardia a elegir", null));
        } else if (type.isModifiersOnStation()) {
            f.add(new BattleView.Fact("Zona objetivo", "su zona o la siguiente, a elegir",
                    "Viaja allí combatiendo, aplica sus bonificaciones al llegar y vuelve al origen."));
            f.add(new BattleView.Fact("Bonificaciones", "solo al llegar", "Durante el viaje combate sin ellas."));
        } else if (type.getZoneOffset() > 0) {
            int max = Math.max(type.getZoneOffset(), type.getMaxZoneOffset());
            f.add(new BattleView.Fact("Destino", (max > type.getZoneOffset() ? type.getZoneOffset() + "–" + max
                    : String.valueOf(max)) + (max == 1 ? " zona" : " zonas") + " adelante", null));
        }
        if (type.getDurationTurns() > 0 && b != OrderBehavior.HOLD) {
            f.add(new BattleView.Fact(type.getZoneOffset() > 0 || type.isModifiersOnStation() ? "En destino" : "Duración",
                    turnsLabel(type.getDurationTurns()), null));
        }
        if (type.isAutoReturn()) {
            f.add(new BattleView.Fact("Regreso", "vuelve a su zona al terminar", null));
        }
        if (type.isCovert()) {
            f.add(new BattleView.Fact("Encubierta", type.isCovertStrike() ? "en la ida; ataca en destino" : "no ataca",
                    type.isCovertStrike()
                            ? "En la ida no dispara salvo si lo detectan; si lo atacan, fracasa y se retira. Vuelve deprisa (×1,5), sin disparar y sin poder fracasar."
                            : "Si el enemigo le fija la posición, devuelve el fuego, fracasa y se retira."));
        }
        f.add(new BattleView.Fact("Enfriamiento", type.getCooldownTurns() > 0
                ? turnsLabel(type.getCooldownTurns()) + ", desde que termina" : "ninguno", null));
        if (type.getCommandPointCost() > 0) {
            f.add(new BattleView.Fact("Coste", type.getCommandPointCost() + " PM", null));
        }
        for (OrderTypeModifier m : orderModifiers.findByOrderTypeId(type.getId())) {
            String stat = statLabel(m.getStat());
            if (stat != null) {
                f.add(new BattleView.Fact(stat, (m.getOperation() == ModifierOperation.MULTIPLY ? "×" : "+")
                        + decimal(m.getAmount()) + (type.isSideWide() ? " (todo el bando)" : "")
                        + (m.isOnStation() && !type.isModifiersOnStation() ? " (en destino)" : ""), null));
            }
        }
        return f;
    }

    /** Nombre de una estadística modificable para la ficha de las órdenes. */
    private static String statLabel(ModifierStat stat) {
        return switch (stat) {
            case DAMAGE -> "Daño";
            case PENETRATION -> "Penetración";
            case ACCURACY -> "Precisión";
            case EVASION -> "Evasión";
            case SIGNATURE -> "Firma";
            case SPEED -> "Velocidad";
            case SENSORS -> "Sensores";
            case ACQUISITION -> "Adquisición";
            case SHIELD_REGEN -> "Regeneración del escudo";
            case INTERCEPTION -> "Intercepción";
            case EXPOSURE -> "Exposición";
            case TRACKING -> "Seguimiento";
            case INFO_LOSS -> "Pérdida de información enemiga";
            case REVEAL -> "Delación al disparar";
            case REACH -> "Alcance de las armas";
            case CLOSE_DETECTION -> "Detección en su zona";
            case NEIGHBOR_RANGE -> "Eficacia a 1 zona de los cañones";
            case CANNON_REVEAL -> "Delación de los cañones";
            case NEAREST_TARGET -> null;   // se explica en la descripción: blancos más cercanos
            case SENSORS_SAME_ZONE -> "Sensores en su zona";
            case SENSORS_NEXT_ZONE -> "Sensores a 1 zona";
            case SENSORS_FAR_ZONE -> "Sensores a 2 zonas";
        };
    }

    /** Número con hasta dos decimales y coma decimal (1,5; 0,25; 120). */
    private static String decimal(double v) {
        if (Math.abs(v - Math.rint(v)) < 1e-9) {
            return String.valueOf((long) Math.rint(v));
        }
        String s = String.format(java.util.Locale.ROOT, "%.2f", v);
        s = s.replaceAll("0+$", "").replaceAll("\\.$", "");
        return s.replace('.', ',');
    }

    /** Eficacia del arma en cada distancia, de la misma zona a 4 zonas (la tabla de alcances). */
    private List<BattleView.RangeCell> ranges(Weapon w) {
        if (rangeCache == null) {
            Map<Long, Map<Integer, Double>> all = new HashMap<>();
            for (WeaponRange r : weaponRanges.findAll()) {
                all.computeIfAbsent(r.getWeapon().getId(), k -> new HashMap<>()).put(r.getDistance(), r.getEfficiency());
            }
            rangeCache = all;
        }
        Map<Integer, Double> byDistance = rangeCache.getOrDefault(w.getId(), Map.of());
        List<BattleView.RangeCell> cells = new ArrayList<>();
        for (int d = 0; d <= MAX_SHOWN_RANGE; d++) {
            Double eff = byDistance.get(d);
            cells.add(new BattleView.RangeCell(d, eff == null || eff <= 0 ? -1 : (int) Math.round(eff * 100)));
        }
        return cells;
    }

    /** Distancias que se muestran en la tabla de alcances de la ventana (línea a línea son 4 zonas). */
    private static final int MAX_SHOWN_RANGE = 4;

    /** La tabla de alcances es un catálogo: se lee una vez y se guarda (cambia solo con los seeders, al arrancar). */
    private volatile Map<Long, Map<Integer, Double>> rangeCache;

    private static int hullPercent(BattleStack s) {
        return percent(s.getHullPool(), (double) s.getShipCount() * s.getShipClass().getHull());
    }

    private static int shieldPercent(BattleStack s) {
        return percent(s.getShieldPool(), (double) s.getShipCount() * s.getShipClass().getShield());
    }

    private static int percent(double value, double max) {
        if (max <= 0) {
            return 100;
        }
        return (int) Math.max(0, Math.min(100, Math.round(100.0 * value / max)));
    }

    /**
     * Estado del grupo para el color: en posición, en misión (ida en avance o en destino), en tránsito (ida),
     * volviendo (regreso normal de una misión), replegándose (repliegue controlado, combatiendo) o en retirada
     * (misión cancelada o fracasada, sin disparar).
     */
    private static String statusKind(BattleStack s) {
        if (s.getStatus() == StackStatus.RETREATING) {
            return "retreat";
        }
        if (s.getMissionPhase() == MissionPhase.RETURNING) {
            if (s.getMissionOrder() != null) {
                return "returning";
            }
            return s.getStatus() == StackStatus.ON_MISSION ? "fallback" : "retreat";
        }
        return switch (s.getStatus()) {
            case IN_POSITION -> s.getBarrageTurn() != null || s.getEffectUntilTurn() != null ? "mission" : "position";
            case ON_MISSION -> "mission";
            default -> "transit";
        };
    }

    /** Estado del grupo y, si tiene una misión en curso, su orden: "En misión: Avance", "Volviendo: Reconocimiento"... */
    private static String statusLabel(BattleStack s) {
        if (s.getBarrageTurn() != null && s.getStatus() == StackStatus.IN_POSITION) {
            return "Artillería: andanada en el turno " + s.getBarrageTurn();
        }
        if (s.getEffectUntilTurn() != null && s.getStatus() == StackStatus.IN_POSITION) {
            String name = s.getEffectOrder() != null ? s.getEffectOrder().getName() : "Orden";
            return name + ": hasta el turno " + s.getEffectUntilTurn();
        }
        String base = switch (statusKind(s)) {
            case "position" -> "En posición";
            case "mission" -> "En misión";
            case "returning" -> "Volviendo";
            case "fallback" -> "Replegándose";
            case "retreat" -> "En retirada";
            default -> "En tránsito";
        };
        return s.getMissionOrder() != null ? base + ": " + s.getMissionOrder().getName() : base;
    }

    /**
     * Estado que se muestra: con una orden dada para el próximo turno (o si otro grupo va a reforzarlo) ya no está
     * esperando órdenes, así que sale "Orden: Avance" o "Recibe refuerzos de CL-4" en su propio color; si no, su estado.
     */
    private static String shownStatusKind(BattleStack s, BattleOrder given, String reinforcer) {
        return given != null || reinforcer != null ? "ordered" : statusKind(s);
    }

    private static String shownStatusLabel(BattleStack s, BattleOrder given, String reinforcer) {
        if (reinforcer != null) {
            return reinforcer;   // "Recibe refuerzos de CL-4" o "Recibe energía de AP-1"
        }
        if (given != null) {
            return "Orden: " + given.getOrderType().getName();
        }
        return statusLabel(s);
    }

    private static String missionLabel(BattleStack s) {
        return switch (s.getMissionPhase()) {
            case NONE -> null;
            // la orden ya sale en el estado (statusLabel): aquí solo la fase
            case OUTBOUND -> "en camino, llega en el turno " + s.getArrivesAtTurn();
            case ON_STATION -> "en destino hasta el turno " + (s.getReturnAtTurn() != null ? s.getReturnAtTurn() - 1 : s.getArrivesAtTurn());
            case RETURNING -> (s.getMissionOrder() == null ? "" : "de vuelta, ") + "llega en el turno " + s.getArrivesAtTurn();
        };
    }

    /** Jugador del bando (el bot si no tiene usuario), con su papel en la batalla. */
    private BattleView.PlayerTag playerTag(BattleSide side) {
        PlayerTag tag = playerTags.tag(side.getUserId());
        String role = side.getSideRole() == SideRole.ATTACKER ? "Atacante" : "Defensor";
        String record = side.getUserId() == null ? null : playerStats.record(side.getUserId()).battlesText();
        return new BattleView.PlayerTag(tag.name(), tag.icon(), role, record);
    }
}
