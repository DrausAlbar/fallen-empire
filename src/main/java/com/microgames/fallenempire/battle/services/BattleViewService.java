package com.microgames.fallenempire.battle.services;

import com.microgames.fallenempire.battle.view.ShipIcons;
import com.microgames.fallenempire.battle.view.StackDetails;
import com.microgames.fallenempire.battle.view.StatusLabels;
import com.microgames.fallenempire.battle.view.ViewScene;
import com.microgames.fallenempire.battle.view.WeaponViews;
import com.microgames.fallenempire.battle.view.ZoneMap;
import com.microgames.fallenempire.battle.mechanics.movement.Movement;
import com.microgames.fallenempire.battle.mechanics.movement.Throttle;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.microgames.fallenempire.battle.entities.IntelChannel;
import com.microgames.fallenempire.battle.repository.OrderTypeModifierRepository;
import com.microgames.fallenempire.battle.repository.TacticRepository;
import com.microgames.fallenempire.battle.entities.Tactic;
import com.microgames.fallenempire.battle.dto.BattleView;
import com.microgames.fallenempire.battle.dto.Fact;
import com.microgames.fallenempire.battle.dto.ObjectiveView;
import com.microgames.fallenempire.battle.dto.OrderOption;
import com.microgames.fallenempire.battle.dto.OrderPanel;
import com.microgames.fallenempire.battle.dto.ReportLine;
import com.microgames.fallenempire.battle.dto.SensorContact;
import com.microgames.fallenempire.battle.dto.SideStats;
import com.microgames.fallenempire.battle.dto.SignalView;
import com.microgames.fallenempire.battle.dto.StackView;
import com.microgames.fallenempire.battle.dto.StrategyOption;
import com.microgames.fallenempire.battle.dto.StrategyView;
import com.microgames.fallenempire.battle.dto.TargetOption;
import com.microgames.fallenempire.battle.dto.ZoneView;
import com.microgames.fallenempire.battle.dto.OrderIcons;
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
import com.microgames.fallenempire.battle.entities.BattleContact;
import com.microgames.fallenempire.battle.entities.BattleGhost;
import com.microgames.fallenempire.battle.repository.BattleContactRepository;
import com.microgames.fallenempire.battle.repository.BattleGhostRepository;
import com.microgames.fallenempire.battle.entities.BattleZone;
import com.microgames.fallenempire.battle.entities.OrderBehavior;
import com.microgames.fallenempire.battle.entities.OrderType;
import com.microgames.fallenempire.battle.combat.StatResolver;
import com.microgames.fallenempire.battle.entities.ModifierStat;
import com.microgames.fallenempire.battle.repository.BattleActiveModifierRepository;
import com.microgames.fallenempire.battle.entities.StrategyType;
import com.microgames.fallenempire.battle.entities.SideRole;
import com.microgames.fallenempire.battle.missions.common.MissionLifecycle;
import com.microgames.fallenempire.battle.rules.ZoneGeometry;
import com.microgames.fallenempire.battle.objective.Capture;
import com.microgames.fallenempire.battle.core.ObjectiveSettings;
import com.microgames.fallenempire.battle.objective.ObjectiveTexts;
import com.microgames.fallenempire.battle.rules.ZoneNames;
import com.microgames.fallenempire.battle.orders.OrderContext;
import com.microgames.fallenempire.battle.orders.OrderValidator;
import com.microgames.fallenempire.battle.orders.SplitRules;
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
import com.microgames.fallenempire.battle.report.RoundReportJson;
import com.microgames.fallenempire.battle.rules.BattleRules;
import com.microgames.fallenempire.battle.view.EnemyCards;
import com.microgames.fallenempire.battle.view.Facts;
import com.microgames.fallenempire.battle.view.Gauges;
import com.microgames.fallenempire.battle.view.Indicators;
import com.microgames.fallenempire.battle.view.GroupControls;
import com.microgames.fallenempire.battle.view.OrderOptions;
import com.microgames.fallenempire.battle.rules.GroupNames;
import com.microgames.fallenempire.game.entities.Game;
import com.microgames.fallenempire.game.repository.GameRepository;

/**
 * Construye lo que ve un jugador de su batalla. Del enemigo solo se muestra lo que permite la información
 * acumulada sobre cada grupo (tamaño, número aproximado, clase, estado) y un indicador general sin cifras.
 */
@Service
public class BattleViewService {

    private final GameRepository games;
    private final BattleSideRepository sides;
    private final BattleStackRepository stacks;
    private final BattleOrderRepository orders;
    private final BattleVisibilityRepository visibilities;
    private final BattleContactRepository contacts;
    private final BattleZoneRepository zones;
    private final OrderTypeRepository orderTypes;
    private final BattleTurnLogRepository logs;
    private final BattleOrderService orderService;
    private final OrderOptions orderOptions;
    private final EnemyCards enemyCards;
    private final WeaponViews weaponViews;
    private final ShipClassWeaponRepository loadouts;
    private final BattleAcquisitionRepository acquisitions;

    private final PlayerTagService playerTags;
    private final BattleRepository battles;
    private final PlayerStatsService playerStats;
    private final BattleStrategyService strategies;
    private final BattleActiveModifierRepository activeModifiers;
    private final OrderTypeModifierRepository orderModifiers;
    private final TacticRepository tacticTypes;
    private final BattleTacticService tacticService;
    private final GroupPanelBuilder panelBuilder;
    private final BattleGhostRepository ghosts;

    public BattleViewService(GameRepository games, BattleSideRepository sides, BattleStackRepository stacks,
                             BattleOrderRepository orders, BattleVisibilityRepository visibilities,
                             BattleContactRepository contacts,
                             BattleZoneRepository zones, OrderTypeRepository orderTypes,
                             BattleTurnLogRepository logs, BattleOrderService orderService,
                             OrderValidator validator, ShipClassWeaponRepository loadouts,
                             BattleAcquisitionRepository acquisitions, PlayerTagService playerTags,
                             PlayerStatsService playerStats, BattleRepository battles,
                             BattleStrategyService strategies,
                             BattleActiveModifierRepository activeModifiers,
                             OrderTypeModifierRepository orderModifiers,
                             TacticRepository tacticTypes, BattleTacticService tacticService,
                             GroupPanelBuilder panelBuilder, BattleGhostRepository ghosts) {
        this.panelBuilder = panelBuilder;
        this.ghosts = ghosts;
        this.tacticTypes = tacticTypes;
        this.tacticService = tacticService;
        this.activeModifiers = activeModifiers;
        this.orderModifiers = orderModifiers;
        this.strategies = strategies;
        this.battles = battles;
        this.playerTags = playerTags;
        this.playerStats = playerStats;
        this.loadouts = loadouts;
        this.acquisitions = acquisitions;
        this.games = games;
        this.sides = sides;
        this.stacks = stacks;
        this.orders = orders;
        this.visibilities = visibilities;
        this.contacts = contacts;
        this.zones = zones;
        this.orderTypes = orderTypes;
        this.logs = logs;
        this.orderService = orderService;
        this.orderOptions = new OrderOptions(validator, this::orderFacts);
        this.enemyCards = new EnemyCards(loadouts::findByShipClassId);
        this.weaponViews = new WeaponViews(loadouts::findByShipClassId);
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
        ViewScene sc = load(found.get(), gameId, spectator);
        Game game = sc.game();
        Battle battle = sc.battle();
        BattleSide ownSide = sc.ownSide();
        BattleSide enemySide = sc.enemySide();
        int turn = sc.turn();
        boolean active = sc.active();   // órdenes abiertas: sin pausa entre UT, mientras la batalla sigue
        List<BattleZone> zoneList = sc.zoneList();
        long deadline = orderService.secondsToDeadline(game, battle, Instant.now());

        List<StackView> stackViews = ownStackViews(sc);
        List<ZoneView> zoneViews = ZoneMap.zones(sc, enemyCards, weaponViews);
        Indicators ind = Indicators.of(sc);

        // Informes de las últimas rondas (la más reciente primero; la en curso, en vivo).
        List<ReportLine> reports = new ArrayList<>();
        for (BattleTurnLog l : logs.findTop10ByBattleIdOrderByTurnNumberDesc(battle.getId())) {
            boolean live = active && l.getTurnNumber() == BattleRules.roundOfTick(turn);
            reports.add(new ReportLine(l.getTurnNumber(),
                    RoundReportJson.read(l.summaryFor(ownSide.getSideRole())), live));
        }

        String objectiveZone = ObjectiveTexts.zoneName(battle.getObjective(), zoneList, ownSide.getSideRole());
        return Optional.of(new BattleView(
                battle.getId(),
                gameId,
                turn,
                !active,
                ind.resultLabel(),
                ind.endReasonLabel(),
                active,
                deadline,
                orderService.orderWindowSeconds(game, battle),
                game.getSpeedFactor(),
                new SideStats((int) Math.round(ownSide.getSupplies()),
                        ownSide.getCommandPoints(), ind.ownShips()),
                playerTag(ownSide),
                playerTag(enemySide),
                ind.detectedGroups(),
                ind.undetected(),
                zoneViews,
                stackViews,
                reports,
                spectator,
                ownSide.getSideRole().name(),
                strategyView(ownSide, active && !spectator),
                spectator ? strategyView(enemySide, false) : null,
                battle.getGoal().getLabel(),
                ObjectiveTexts.text(battle.getGoal(), objectiveZone),
                battle.getName(),
                active && (!ownSide.isReady() || !enemySide.isReady()),
                ownSide.isReady(),
                enemySide.isReady(),
                objectiveView(battle.getObjective(), objectiveZone, ownSide, enemySide, battle.getTurnNumber())));
    }

    /** Lee lo que necesita la vista del bando ownSide (el espectador lo ve todo y no recuerda contactos). */
    private ViewScene load(BattleSide ownSide, Long gameId, boolean spectator) {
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
        StatResolver speedStats = new StatResolver(
                tacticService.withTactics(activeModifiers.findBySideBattleId(battle.getId()), ownStacks),
                battle.getTurnNumber() + 1);
        for (BattleStack s : ownStacks) {
            s.setSpeedFactor(speedStats.apply(ModifierStat.SPEED, s, 1.0));
        }
        List<BattleStack> enemyStacks = all.stream()
                .filter(s -> s.getSide().getId().equals(enemySide.getId()))
                .sorted(Comparator.comparing(BattleStack::getId)).toList();

        int turn = battle.getTurnNumber() + 1;
        boolean active = battle.getStatus() == BattleStatus.ACTIVE;
        boolean ordersOpen = active;   // sin pausa entre UT: siempre abiertas mientras la batalla sigue
        boolean canOrder = ordersOpen && !spectator;   // el espectador ve la cuenta atrás, pero no da órdenes

        Map<Long, BattleOrder> given = new HashMap<>();
        for (BattleOrder o : orders.findByStackSideBattleIdAndTurnNumber(battle.getId(), turn)) {
            if (o.getStack().getSide().getId().equals(ownSide.getId())) {
                given.put(o.getStack().getId(), o);
            }
        }

        Map<Long, Double> infoByStack = new HashMap<>();
        Map<Long, Long> gathererByStack = new HashMap<>();   // enemigo -> grupo propio que recolecta su inteligencia
        Map<Long, IntelChannel> channelByStack = new HashMap<>();   // enemigo -> canal que lo delata
        Map<Long, List<SignalView>> signalsByStack = new HashMap<>();   // enemigo -> señal de cada canal
        for (BattleVisibility v : visibilities.findByObserverSideId(ownSide.getId())) {
            infoByStack.put(v.getTargetStack().getId(), v.getIntel());
            signalsByStack.put(v.getTargetStack().getId(), SignalViews.of(v));
            if (v.getDetectedBy() != null) {
                channelByStack.put(v.getTargetStack().getId(), v.getDetectedBy());
            }
            if (v.getBestObserverId() != null) {
                gathererByStack.put(v.getTargetStack().getId(), v.getBestObserverId());
            }
        }
        if (spectator) {
            enemyStacks.forEach(e -> infoByStack.put(e.getId(), 100.0));   // el espectador lo ve todo
        }
        // Herencia de información: lo que se recuerda de cada grupo enemigo (el espectador no lo necesita).
        Map<Long, BattleContact> contactByStack = new HashMap<>();
        List<BattleGhost> ghostList = new ArrayList<>();   // últimos contactos de grupos que han reaparecido
        if (!spectator) {
            for (BattleContact c : contacts.findByObserverSideId(ownSide.getId())) {
                contactByStack.put(c.getTargetStackId(), c);
            }
            ghostList.addAll(ghosts.findByObserverSideId(ownSide.getId()));
            ghostList.sort(Comparator.comparing(BattleGhost::getTargetStackId).thenComparing(BattleGhost::getAlias));
        }
        int lastResolved = turn - 1;
        // Lo que el enemigo sabe de cada grupo propio (sin fila todavía: el suelo).
        Map<Long, Double> enemyInfoByStack = new HashMap<>();
        for (BattleVisibility v : visibilities.findByObserverSideId(enemySide.getId())) {
            enemyInfoByStack.put(v.getTargetStack().getId(), v.getIntel());
        }

        // Nombres: los propios con su nombre; los enemigos con un indicativo que no revela nada (cambia con el alias
        // del contacto si el grupo ha reaparecido tras dejar un último contacto).
        Set<Long> enemyIds = new HashSet<>();
        enemyStacks.forEach(e -> enemyIds.add(e.getId()));
        java.util.function.Function<Long, String> enemyName = id -> enemyIds.contains(id)
                ? GroupNames.enemy(battle.getSeed(), ownSide.getId(), id, EnemyCards.aliasOf(contactByStack.get(id)))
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
            zoneNames.put(z.getAxisIndex(), ZoneNames.forViewer(z.getName(), z.getAxisIndex(), ownSide.getSideRole()));
        }
        EnemyCards.EnemyContext enemyCtx = new EnemyCards.EnemyContext(channelByStack, zoneNames);

        // Refuerzos pedidos este turno: grupo que recibe -> grupo que se une. Los dos quedan ocupados.
        Map<Long, String> reinforcedBy = new HashMap<>();
        for (BattleOrder o : given.values()) {
            if (o.getOrderType().getBehavior() == OrderBehavior.REINFORCE && o.getTargetStack() != null) {
                reinforcedBy.put(o.getTargetStack().getId(), "Recibe refuerzos de " + GroupNames.own(o.getStack()));
            }
        }
        return new ViewScene(game, battle, ownSide, enemySide, spectator, turn, active, canOrder, ownStacks, enemyStacks,
                enemyIds, speedStats, given, reinforcedBy, infoByStack, gathererByStack, signalsByStack, contactByStack,
                ghostList, enemyInfoByStack, enemyName, aimsByStack, zoneList, zoneNames, enemyCtx);
    }

    /** Tarjetas de los grupos propios, con su menú de órdenes, sus objetivos y su tarjeta grande. */
    private List<StackView> ownStackViews(ViewScene sc) {
        Map<Long, Long> gathererByStack = sc.gathererByStack();
        Map<Long, List<SignalView>> signalsByStack = sc.signalsByStack();
        Map<Long, BattleContact> contactByStack = sc.contactByStack();
        EnemyCards.EnemyContext enemyCtx = sc.enemyCtx();
        int lastResolved = sc.lastResolved();
        List<BattleStack> ownStacks = sc.ownStacks();
        List<BattleStack> enemyStacks = sc.enemyStacks();
        Map<Long, BattleOrder> given = sc.given();
        Map<Long, String> reinforcedBy = sc.reinforcedBy();
        Map<Long, Double> infoByStack = sc.infoByStack();
        Map<Long, Double> enemyInfoByStack = sc.enemyInfoByStack();
        Map<Long, List<BattleAcquisition>> aimsByStack = sc.aimsByStack();
        Map<Integer, String> zoneNames = sc.zoneNames();
        java.util.function.Function<Long, String> enemyName = sc.enemyName();
        List<BattleZone> zoneList = sc.zoneList();
        StatResolver speedStats = sc.speedStats();
        Battle battle = sc.battle();
        BattleSide ownSide = sc.ownSide();
        boolean spectator = sc.spectator();
        boolean canOrder = sc.canOrder();
        int turn = sc.turn();
        List<OrderType> types = canOrder
                ? orderTypes.findAll().stream().filter(OrderType::isPlayerSelectable)
                        .filter(BattleRules::orderEnabled)   // movimientos y misiones; las antiguas, en rediseño
                        .sorted(BattleRules.MENU_ORDER).toList()
                : List.of();
        OrderContext ctx = canOrder ? orderService.buildContext(turn, ownSide, ownStacks, given.values()) : null;
        ZoneGeometry geometry = ZoneGeometry.STANDARD;
        WeaponViews.Aiming aiming = new WeaponViews.Aiming(turn, enemyStacks, infoByStack, speedStats, zoneList, enemyName);

        // Para la tarjeta grande: icono de cada orden, por qué no se pueden dar, contactos del bando y grupos vivos.
        Map<Long, String> orderIcons = new HashMap<>();
        types.forEach(t -> orderIcons.put(t.getId(), OrderIcons.of(t)));
        String closedReason = spectator ? "Modo espectador: no se pueden dar órdenes."
                : "La batalla ha terminado.";
        List<SensorContact> sensorContacts = this.enemyCards.sensorContacts(enemyStacks, infoByStack, contactByStack,
                enemyName, battle.getSeed(), ownSide.getId(), turn, lastResolved, enemyCtx, signalsByStack);
        int aliveOwn = (int) ownStacks.stream().filter(x -> x.getShipCount() > 0).count();
        List<StackView> stackViews = new ArrayList<>();
        Map<Long, List<Tactic>> tacticsByClass = new HashMap<>();
        for (Tactic t : tacticTypes.findAll()) {
            tacticsByClass.computeIfAbsent(t.getShipClass().getId(), k -> new ArrayList<>()).add(t);
        }
        tacticsByClass.values().forEach(l -> l.sort(Comparator.comparing(Tactic::getId)));
        for (BattleStack s : ownStacks) {
            BattleOrder g = given.get(s.getId());
            List<BattleStack> candidates = canOrder ? OrderOptions.reinforceCandidates(s, ownStacks, ctx) : List.of();
            List<BattleStack> strikes = canOrder ? OrderOptions.strikeCandidates(s, enemyStacks, ctx) : List.of();
            List<OrderOption> options = canOrder && BattleRules.ORDERS_ENABLED
                    && !reinforcedBy.containsKey(s.getId())
                    ? orderOptions.optionsFor(s, g, types, ctx, candidates, strikes, geometry, zoneNames)
                    : List.of();
            List<TargetOption> targets = new ArrayList<>();
            for (BattleStack c : candidates) {
                targets.add(new TargetOption(c.getId(),
                        GroupNames.own(c) + " (" + c.getShipCount() + " naves)", "ALLY"));
            }
            for (BattleStack e : strikes) {
                targets.add(OrderOptions.strikeTarget(e, turn, ctx, enemyName, zoneNames));
            }
            if (canOrder) {
                targets.addAll(OrderOptions.retreatTargets(s, turn, geometry, zoneNames));
                for (OrderType type : types) {
                    if (MissionLifecycle.hasDestinationChoice(type)) {
                        targets.addAll(OrderOptions.destinationTargets(s, type, ctx, geometry, zoneNames));
                    }
                }
            }
            StackView view = new StackView(
                    s.getId(),
                    GroupNames.own(s),
                    s.getShipClass().getName(),
                    zoneNames.getOrDefault(Movement.zoneAt(s, turn), "Zona " + Movement.zoneAt(s, turn))
                            + " · posición " + Movement.positionAt(s, turn),
                    s.getShipCount(),
                    Gauges.hullPercent(s),
                    Gauges.shieldPercent(s),
                    StatusLabels.shownStatusLabel(s, g, reinforcedBy.get(s.getId())),
                    StatusLabels.shownStatusKind(s, g, reinforcedBy.get(s.getId())),
                    StatusLabels.missionLabel(s),
                    weaponViews.weaponsOf(s, turn, aimsByStack.getOrDefault(s.getId(), List.of()), enemyName, aiming),
                    Gauges.exposure(enemyInfoByStack.get(s.getId())),
                    StatusLabels.givenOrderLabel(s, g, reinforcedBy, zoneNames),
                    options,
                    targets,
                    StackDetails.details(s, loadouts.findByShipClassId(s.getShipClass().getId())),
                    ShipIcons.silhouette(s.getShipClass()),
                    Throttle.throttleLabel(s),
                    s.getThrottle(),
                    StatusLabels.throttleNote(s),
                    s.getSensorMode().name(),
                    GroupControls.SENSOR_MODES,
                    GroupControls.tacticView(s, turn, tacticsByClass.getOrDefault(s.getShipClass().getId(), List.of())), null);
            // La tarjeta grande: con los contactos del bando (y su blanco prioritario), sus pistas y sus órdenes.
            String zone = ZoneNames.shortName(zoneNames.getOrDefault(s.getZoneIndex(), "Zona " + s.getZoneIndex()));
            OrderPanel orderPanel = GroupPanelBuilder.orders(view, orderIcons, canOrder,
                    closedReason, SplitRules.canSplit(s, aliveOwn, turn), candidates, zone);
            stackViews.add(view.withPanel(panelBuilder.build(s, view, turn, speedStats,
                    EnemyCards.forStack(sensorContacts, s.getId(), s.getPriorityTargetId(), gathererByStack),
                    weaponViews.trackViews(s, aimsByStack.getOrDefault(s.getId(), List.of()), aiming), orderPanel)));
        }
        return stackViews;
    }

    /**
     * Control de la zona del objetivo, quién la está tomando (y en cuántas UT) y la moral de cada bando; null si la
     * batalla no tiene objetivo (su tipo de partida no lo lleva).
     */
    static ObjectiveView objectiveView(ObjectiveSettings rules, String zoneName, BattleSide own,
                                                  BattleSide enemy, int lastTick) {
        if (rules == null || !rules.isEnabled()) {
            return null;
        }
        String holder = own.isObjectiveHeld() ? "OWN" : enemy.isObjectiveHeld() ? "ENEMY" : null;
        Integer ownLeft = Capture.ticksToCapture(own, lastTick, rules.getCaptureTicks());
        Integer enemyLeft = Capture.ticksToCapture(enemy, lastTick, rules.getCaptureTicks());
        String capturing = ownLeft != null ? "OWN" : enemyLeft != null ? "ENEMY" : null;
        return new ObjectiveView(zoneName, rules.getZone(), holder, capturing,
                ownLeft != null ? ownLeft : enemyLeft,
                (int) Math.round(own.getMorale()), (int) Math.round(enemy.getMorale()),
                rules.getCaptureTicks(), (int) Math.round(rules.getMoraleLossPerRound()));
    }

    /** Estrategia de un bando para la cabecera; canChoose: el jugador puede elegir la del próximo ciclo. */
    private StrategyView strategyView(BattleSide side, boolean canChoose) {
        StrategyType current = side.getCurrentStrategy();
        StrategyType pending = side.getPendingStrategy();
        Long selectedId = pending != null ? pending.getId() : current != null ? current.getId() : null;
        List<StrategyOption> options = new ArrayList<>();
        for (StrategyType t : strategies.available()) {
            boolean selected = selectedId != null ? t.getId().equals(selectedId) : t.isDefaultStrategy();
            options.add(new StrategyOption(t.getId(), t.getName(), t.getDescription(), t.getCommandCost(),
                    selected));
        }
        return new StrategyView(
                current != null ? current.getName() : null,
                current != null ? current.getDescription() : null,
                side.getStrategyEndsAtTurn(),
                pending != null ? pending.getId() : null,
                pending != null ? pending.getName() : null,
                options,
                canChoose && !options.isEmpty());
    }

    /** Datos de una orden para la ventana (y la tarjeta de muestra de la administración): naves, destino, duración, enfriamiento, coste y efectos. */
    public List<Fact> orderFacts(OrderType type) {
        return Facts.orderFacts(type, t -> orderModifiers.findByOrderTypeId(t.getId()));
    }

    /** Jugador del bando (el bot si no tiene usuario), con su papel en la batalla. */
    private BattleView.PlayerTag playerTag(BattleSide side) {
        PlayerTag tag = playerTags.tag(side.getUserId());
        String role = side.getSideRole() == SideRole.ATTACKER ? "Atacante" : "Defensor";
        String record = side.getUserId() == null ? null : playerStats.record(side.getUserId()).battlesText();
        return new BattleView.PlayerTag(tag.name(), tag.icon(), role, record);
    }
}
