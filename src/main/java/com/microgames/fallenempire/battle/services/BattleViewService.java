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
import com.microgames.fallenempire.battle.repository.TacticRepository;
import com.microgames.fallenempire.battle.entities.Tactic;
import com.microgames.fallenempire.battle.combat.Ammo;
import com.microgames.fallenempire.battle.combat.Countermeasures;
import com.microgames.fallenempire.battle.combat.EmergencyManeuvers;
import com.microgames.fallenempire.battle.combat.CombatFormulas;
import com.microgames.fallenempire.battle.combat.IntelFormulas;
import com.microgames.fallenempire.battle.combat.IntelLevel;
import com.microgames.fallenempire.battle.dto.BattleView;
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
import com.microgames.fallenempire.battle.combat.ContactMemory;
import com.microgames.fallenempire.battle.repository.BattleContactRepository;
import com.microgames.fallenempire.battle.repository.BattleGhostRepository;
import com.microgames.fallenempire.battle.entities.BattleZone;
import com.microgames.fallenempire.battle.entities.MissionPhase;
import com.microgames.fallenempire.battle.entities.OrderBehavior;
import com.microgames.fallenempire.battle.entities.OrderType;
import com.microgames.fallenempire.battle.combat.StatResolver;
import com.microgames.fallenempire.battle.combat.TrackingFormulas;
import com.microgames.fallenempire.battle.entities.ModifierStat;
import com.microgames.fallenempire.battle.entities.MovementMode;
import com.microgames.fallenempire.battle.repository.BattleActiveModifierRepository;
import com.microgames.fallenempire.battle.entities.StrategyType;
import com.microgames.fallenempire.battle.entities.SensorMode;
import com.microgames.fallenempire.battle.entities.ShipClass;
import com.microgames.fallenempire.battle.entities.ShipSize;
import com.microgames.fallenempire.battle.entities.ShipClassWeapon;
import com.microgames.fallenempire.battle.entities.Weapon;
import com.microgames.fallenempire.battle.entities.SideRole;
import com.microgames.fallenempire.battle.entities.StackStatus;
import com.microgames.fallenempire.battle.entities.TrackingChannel;
import com.microgames.fallenempire.battle.maneuvers.Reconnaissance;
import com.microgames.fallenempire.battle.maneuvers.StackManeuvers;
import com.microgames.fallenempire.battle.maneuvers.ZoneGeometry;
import com.microgames.fallenempire.battle.entities.BattleGoal;
import com.microgames.fallenempire.battle.objective.Capture;
import com.microgames.fallenempire.battle.objective.ObjectiveSettings;
import com.microgames.fallenempire.battle.orders.OrderContext;
import com.microgames.fallenempire.battle.orders.OrderRejection;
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
    private final BattleContactRepository contacts;
    private final BattleZoneRepository zones;
    private final OrderTypeRepository orderTypes;
    private final BattleTurnLogRepository logs;
    private final BattleOrderService orderService;
    private final OrderValidator validator;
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
        long deadline = orderService.secondsToDeadline(game, battle, Instant.now());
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
        for (BattleVisibility v : visibilities.findByObserverSideId(ownSide.getId())) {
            infoByStack.put(v.getTargetStack().getId(), v.getIntel());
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
                ? GroupNames.enemy(battle.getSeed(), ownSide.getId(), id, aliasOf(contactByStack.get(id)))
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
                        .filter(BattleRules::orderEnabled)   // movimientos y misiones; las antiguas, en rediseño
                        .sorted(BattleRules.MENU_ORDER).toList()
                : List.of();
        OrderContext ctx = canOrder ? orderService.buildContext(turn, ownSide, ownStacks, given.values()) : null;
        ZoneGeometry geometry = ZoneGeometry.STANDARD;
        Aiming aiming = new Aiming(turn, enemyStacks, infoByStack, speedStats, zoneList, enemyName);

        // Objetivos de incursión: grupos enemigos Posicionados, descritos según lo que se sabe.
        List<BattleStack> strikeCandidates = canOrder
                ? enemyStacks.stream().filter(e -> ctx.enemyLevel(e.getId()).atLeast(IntelLevel.ANALYZING)).toList()
                : List.of();
        List<BattleView.TargetOption> strikeTargets = new ArrayList<>();
        for (BattleStack e : strikeCandidates) {
            BattleView.UnitCard card = enemyCard(e, enemyName.apply(e.getId()), infoByStack.getOrDefault(e.getId(), 0.0),
                    IntelFormulas.stableOffset(battle.getSeed(), ownSide.getId(), e.getId()), turn,
                    contactByStack.get(e.getId()), lastResolved);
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
            }
        }
        // Para la tarjeta grande: icono de cada orden, por qué no se pueden dar, contactos del bando y grupos vivos.
        Map<Long, String> orderIcons = new HashMap<>();
        types.forEach(t -> orderIcons.put(t.getId(), OrderIcons.of(t)));
        String closedReason = spectator ? "Modo espectador: no se pueden dar órdenes."
                : "La batalla ha terminado.";
        List<BattleView.SensorContact> sensorContacts = sensorContacts(enemyStacks, infoByStack, contactByStack,
                enemyName, battle.getSeed(), ownSide.getId(), turn, lastResolved);
        int aliveOwn = (int) ownStacks.stream().filter(x -> x.getShipCount() > 0).count();
        List<BattleView.StackView> stackViews = new ArrayList<>();
        Map<Long, List<Tactic>> tacticsByClass = new HashMap<>();
        for (Tactic t : tacticTypes.findAll()) {
            tacticsByClass.computeIfAbsent(t.getShipClass().getId(), k -> new ArrayList<>()).add(t);
        }
        tacticsByClass.values().forEach(l -> l.sort(Comparator.comparing(Tactic::getId)));
        for (BattleStack s : ownStacks) {
            BattleOrder g = given.get(s.getId());
            List<BattleStack> candidates = canOrder ? reinforceCandidates(s, ownStacks, ctx) : List.of();
            List<BattleView.OrderOption> options = canOrder && BattleRules.ORDERS_ENABLED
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
                        targets.addAll(destinationTargets(s, type, ctx, geometry, zoneNames));
                    }
                }
            }
            BattleView.StackView view = new BattleView.StackView(
                    s.getId(),
                    GroupNames.own(s),
                    s.getShipClass().getName(),
                    zoneNames.getOrDefault(StackManeuvers.zoneAt(s, turn), "Zona " + StackManeuvers.zoneAt(s, turn))
                            + " · posición " + StackManeuvers.positionAt(s, turn),
                    s.getShipCount(),
                    hullPercent(s),
                    shieldPercent(s),
                    shownStatusLabel(s, g, reinforcedBy.get(s.getId())),
                    shownStatusKind(s, g, reinforcedBy.get(s.getId())),
                    missionLabel(s),
                    weaponsOf(s, turn, aimsByStack.getOrDefault(s.getId(), List.of()), enemyName, aiming),
                    exposure(enemyInfoByStack.get(s.getId())),
                    givenOrderLabel(s, g, reinforcedBy, zoneNames),
                    options,
                    targets,
                    details(s, loadouts.findByShipClassId(s.getShipClass().getId())),
                    ShipIcons.silhouette(s.getShipClass()),
                    StackManeuvers.throttleLabel(s),
                    s.getThrottle(),
                    throttleNote(s),
                    s.getSensorMode().name(),
                    SENSOR_MODES,
                    tacticView(s, turn, tacticsByClass.getOrDefault(s.getShipClass().getId(), List.of())), null);
            // La tarjeta grande: con los contactos del bando (y su blanco prioritario), sus pistas y sus órdenes.
            String zone = shortName(zoneNames.getOrDefault(s.getZoneIndex(), "Zona " + s.getZoneIndex()));
            BattleView.OrderPanel orderPanel = GroupPanelBuilder.orders(view, orderIcons, canOrder,
                    closedReason, SplitRules.canSplit(s, aliveOwn, turn), candidates, zone);
            stackViews.add(view.withPanel(panelBuilder.build(s, view, turn, speedStats,
                    forStack(sensorContacts, s.getId(), s.getPriorityTargetId(), gathererByStack),
                    trackViews(s, aimsByStack.getOrDefault(s.getId(), List.of()), aiming), orderPanel)));
        }

        // ---------- Gráfico de zonas: rectángulos propios y contactos enemigos ----------
        List<BattleView.ZoneView> zoneViews = new ArrayList<>();
        for (BattleZone z : zoneList) {
            List<BattleView.UnitCard> ownCards = new ArrayList<>();
            Map<GroupKey, List<BattleView.UnitCard>> ownGroups = new HashMap<>();
            for (BattleStack s : ownStacks) {
                if (StackManeuvers.zoneAt(s, turn) == z.getAxisIndex()) {   // en viaje: la zona por la que pasa
                    ownCards.add(new BattleView.UnitCard(s.getId(), GroupNames.own(s), s.getShipClass().getName(),
                            s.getShipCount(), hullPercent(s), shieldPercent(s),
                            shownStatusLabel(s, given.get(s.getId()), reinforcedBy.get(s.getId())), missionLabel(s),
                            false, true, given.containsKey(s.getId()), -1,
                            shownStatusKind(s, given.get(s.getId()), reinforcedBy.get(s.getId())),
                            weaponsOf(s, turn, aimsByStack.getOrDefault(s.getId(), List.of()), enemyName, null),
                            exposure(enemyInfoByStack.get(s.getId())),
                            ShipIcons.insignia(s.getShipClass()),
                            StackManeuvers.positionAt(s, turn)));
                    ownGroups.computeIfAbsent(classKey(s.getShipClass()), k -> new ArrayList<>())
                            .add(ownCards.get(ownCards.size() - 1));
                }
            }
            List<BattleView.UnitCard> enemyCards = new ArrayList<>();
            Map<GroupKey, List<BattleView.UnitCard>> enemyGroups = new HashMap<>();
            for (BattleStack e : enemyStacks) {
                Double info = infoByStack.get(e.getId());
                // bajo el umbral de furtivo no sale en el mapa
                if (StackManeuvers.zoneAt(e, turn) == z.getAxisIndex() && info != null && ContactMemory.visible(info)) {
                    enemyCards.add(enemyCard(e, enemyName.apply(e.getId()), info,
                            IntelFormulas.stableOffset(battle.getSeed(), ownSide.getId(), e.getId()), turn,
                            contactByStack.get(e.getId()), lastResolved));
                    // con la clase sabida va con los de su clase; con el tamaño, con los de su tamaño; si no, contactos
                    BattleContact known = contactByStack.get(e.getId());
                    boolean classKnown = IntelLevel.reached(info, IntelLevel.SCANNING)
                            || (known != null && known.getKnownClass() != null);
                    boolean sizeKnown = IntelLevel.reached(info, IntelLevel.POSITIONING)
                            || (known != null && known.getSize() != null);
                    GroupKey key = classKnown ? classKey(e.getShipClass())
                            : sizeKnown ? sizeKey(e.getShipClass().getSize()) : CONTACT_KEY;
                    enemyGroups.computeIfAbsent(key, k -> new ArrayList<>()).add(enemyCards.get(enemyCards.size() - 1));
                }
            }
            // Últimos contactos: grupos que se han vuelto furtivos (o que ya no están), donde se les vio por última vez.
            for (BattleContact c : contactByStack.values().stream()
                    .sorted(Comparator.comparing(BattleContact::getTargetStackId)).toList()) {
                Double info = infoByStack.get(c.getTargetStackId());
                boolean visibleNow = enemyIds.contains(c.getTargetStackId()) && info != null && ContactMemory.visible(info);
                if (c.getLastSeenZone() == z.getAxisIndex() && ContactMemory.showsGhost(c, visibleNow, lastResolved)) {
                    enemyCards.add(ghostCard(c.getKnownClass(), c.getSize(), c.getLastSeenTurn(), c.getCountSeen(),
                            c.getCountInfo(), c.getCountTurn(),
                            GroupNames.enemy(battle.getSeed(), ownSide.getId(), c.getTargetStackId(), c.getAlias()),
                            IntelFormulas.stableOffset(battle.getSeed(), ownSide.getId(), c.getTargetStackId()),
                            lastResolved));
                    enemyGroups.computeIfAbsent(GHOST_KEY, k -> new ArrayList<>()).add(enemyCards.get(enemyCards.size() - 1));
                }
            }
            // y los que dejaron grupos que han reaparecido con otro indicativo
            for (BattleGhost g : ghostList) {
                if (g.getLastSeenZone() == z.getAxisIndex() && ContactMemory.ghostAlive(g.getLastSeenTurn(), lastResolved)) {
                    enemyCards.add(ghostCard(g.getKnownClass(), g.getSize(), g.getLastSeenTurn(), g.getCountSeen(),
                            g.getCountInfo(), g.getCountTurn(),
                            GroupNames.enemy(battle.getSeed(), ownSide.getId(), g.getTargetStackId(), g.getAlias()),
                            IntelFormulas.stableOffset(battle.getSeed(), ownSide.getId(), g.getTargetStackId()),
                            lastResolved));
                    enemyGroups.computeIfAbsent(GHOST_KEY, k -> new ArrayList<>()).add(enemyCards.get(enemyCards.size() - 1));
                }
            }
            zoneViews.add(new BattleView.ZoneView(zoneNames.get(z.getAxisIndex()), ownCards, enemyCards,
                    cardGroups(ownGroups, true), cardGroups(enemyGroups, false),
                    ZoneRulers.of(geometry, z.getAxisIndex(), ownSide.getSideRole())));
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
            if (IntelLevel.reached(infoByStack.getOrDefault(e.getId(), 0.0), IntelLevel.ANALYZING)) {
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
                case TURN_LIMIT -> "Límite de " + BattleRules.MAX_ROUNDS + " rondas";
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
                            ? List.of("Sin resumen disponible para esta UT.")
                            : Arrays.asList(text.split("\n"));
            reports.add(new BattleView.ReportLine(l.getTurnNumber(), report, lines));
        }

        String objectiveZone = objectiveZoneName(battle.getObjective(), zoneList, ownSide.getSideRole());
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
                new BattleView.SideStats((int) Math.round(ownSide.getSupplies()),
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
                objectiveText(battle.getGoal(), objectiveZone),
                battle.getName(),
                active && (!ownSide.isReady() || !enemySide.isReady()),
                ownSide.isReady(),
                enemySide.isReady(),
                objectiveView(battle.getObjective(), objectiveZone, ownSide, enemySide, battle.getTurnNumber())));
    }

    /**
     * Control de la zona del objetivo, quién la está tomando (y en cuántas UT) y la moral de cada bando; null si la
     * batalla no tiene objetivo (su tipo de partida no lo lleva).
     */
    static BattleView.ObjectiveView objectiveView(ObjectiveSettings rules, String zoneName, BattleSide own,
                                                  BattleSide enemy, int lastTick) {
        if (rules == null || !rules.isEnabled()) {
            return null;
        }
        String holder = own.isObjectiveHeld() ? "OWN" : enemy.isObjectiveHeld() ? "ENEMY" : null;
        Integer ownLeft = Capture.ticksToCapture(own, lastTick, rules.getCaptureTicks());
        Integer enemyLeft = Capture.ticksToCapture(enemy, lastTick, rules.getCaptureTicks());
        String capturing = ownLeft != null ? "OWN" : enemyLeft != null ? "ENEMY" : null;
        return new BattleView.ObjectiveView(zoneName, rules.getZone(), holder, capturing,
                ownLeft != null ? ownLeft : enemyLeft,
                (int) Math.round(own.getMorale()), (int) Math.round(enemy.getMorale()),
                rules.getCaptureTicks(), (int) Math.round(rules.getMoraleLossPerRound()));
    }

    /** Nombre de la zona del objetivo para el bando que mira ("Tierra de nadie"); null si no hay objetivo. */
    static String objectiveZoneName(ObjectiveSettings rules, List<BattleZone> zones, SideRole viewer) {
        if (rules == null || !rules.isEnabled()) {
            return null;
        }
        return zones.stream().filter(z -> z.getAxisIndex() == rules.getZone()).findFirst()
                .map(z -> viewerZoneName(z.getName(), z.getAxisIndex(), viewer))
                .orElse("Zona " + rules.getZone());
    }

    /** Objetivo de la batalla, debajo del tipo: con objetivo, controlar su zona; si no, el de la meta. */
    static String objectiveText(BattleGoal goal, String objectiveZone) {
        return objectiveZone == null ? goal.getObjective()
                : "Controlar " + objectiveZone + " hasta agotar la moral enemiga, o destruir su flota";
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
        String label = g.getOrderType().getName();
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

    /** Aviso si una orden fija la marcha: al terminar, el grupo vuelve a la elegida. */
    /** Modos de los sensores que se pueden elegir, en el orden de la tabla. */
    private static final List<BattleView.SensorModeOption> SENSOR_MODES = java.util.Arrays.stream(SensorMode.values())
            .filter(SensorMode::selectable)   // los modos que solo fijan las misiones no se ofrecen
            .map(m ->new BattleView.SensorModeOption(m.name(), m.getLabel(), m.getDescription())).toList();

    private static String throttleNote(BattleStack s) {
        if (StackManeuvers.manualAfterburners(s)) {
            return "Postquemadores encendidos: la marcha no cuenta hasta que los apagues o se acabe el combustible.";
        }
        if (StackManeuvers.afterburnersOn(s)) {
            return "Postquemadores encendidos por la orden en curso; al terminar vuelve a la marcha elegida.";
        }
        if (StackManeuvers.afterburnersWanted(s)) {
            return "Sin combustible: los postquemadores no se encienden y va a su velocidad normal.";
        }
        if (StackManeuvers.throttle(s) != s.getThrottle()) {
            return "La orden en curso fija la marcha; al terminar vuelve a la elegida.";
        }
        return null;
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
    /** Táctica del grupo para la tarjeta grande. Sin ninguna asignada todavía, la de por defecto de su clase. */
    private static BattleView.TacticView tacticView(BattleStack s, int turn, List<Tactic> ofClass) {
        Tactic active = s.getActiveTactic();
        Tactic pending = s.getPendingTactic();
        if (active == null && pending == null) {
            active = ofClass.stream().filter(Tactic::isDefaultTactic).findFirst().orElse(null);
        }
        Long activeId = active == null ? null : active.getId();
        Long pendingId = pending == null ? null : pending.getId();
        List<BattleView.TacticOption> options = ofClass.stream()
                .map(t -> new BattleView.TacticOption(t.getId(), t.getName(), t.getDescription(), t.getActivationTicks(),
                        t.getId().equals(activeId), t.getId().equals(pendingId)))
                .toList();
        int left = pending == null || s.getTacticReadyAtTurn() == null ? 0 : Math.max(0, s.getTacticReadyAtTurn() - turn);
        return new BattleView.TacticView(active == null ? null : active.getName(),
                active == null ? null : active.getDescription(), pending == null ? null : pending.getName(), left,
                options);
    }

    /** Sección del menú de la orden: la de su categoría (movimientos, misiones). */
    public static String groupLabel(OrderType t) {
        return t.getCategory() == null ? "Otras" : t.getCategory().getLabel();
    }

    private List<BattleView.OrderOption> optionsFor(BattleStack stack, BattleOrder given, List<OrderType> types,
                                                    OrderContext ctx, List<BattleStack> candidates,
                                                    List<BattleStack> strikeCandidates,
                                                    List<BattleStack> transferCandidates, ZoneGeometry geometry,
                                                    Map<Integer, String> zoneNames) {
        // Una orden dada para este turno aún no se ha ejecutado: se puede cambiar por cualquier otra (sale marcada).
        // Lo que está en ejecución (misión, efecto, artillería pendiente) solo se cancela con la retirada.
        boolean busy = stack.getStatus() != StackStatus.IN_POSITION;
        // La artillería que espera su andanada y el grupo que ejecuta una orden con efecto solo pueden cancelarla con
        // la retirada, como un grupo en misión.
        boolean barrage = StackManeuvers.barragePending(stack, ctx.currentTurn())
                || StackManeuvers.effectActive(stack, ctx.currentTurn());
        List<BattleView.OrderOption> result = new ArrayList<>();
        for (OrderType type : types) {
            boolean fallBack = type.getBehavior() == OrderBehavior.FALL_BACK;
            boolean withdraw = type.getBehavior() == OrderBehavior.WITHDRAW;
            // En misión (o ejecutando una orden) solo cabe la retirada.
            if ((busy || barrage) && !withdraw) {
                continue;
            }
            boolean reinforce = type.getBehavior() == OrderBehavior.REINFORCE;
            boolean strike = type.getBehavior() == OrderBehavior.STRIKE;
            boolean transfer = type.getBehavior() == OrderBehavior.ENERGY_TRANSFER;
            String targetKind = reinforce ? "ALLY" : strike ? "ENEMY" : fallBack ? "ZONE" : transfer ? "ALLY_ZONE"
                    : StackManeuvers.hasDestinationChoice(type) ? destinationKind(type) : null;
            boolean hold = type.getBehavior() == OrderBehavior.HOLD;
            // las órdenes van con el grupo entero (para una parte, antes se divide)
            List<Integer> percents = List.of(BattleRules.WHOLE_GROUP_PERCENT);
            int percent = BattleRules.WHOLE_GROUP_PERCENT;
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
                        percents, given != null ? type.getId().equals(given.getOrderType().getId()) : hold, scale,
                        orderFacts(type), groupLabel(type),
                        speedOptions(stack, type, geometry)));
                continue;
            }
            String reason = rejection.get().getMessage();
            if (rejection.get() == OrderRejection.ON_COOLDOWN) {
                int from = ctx.availableFromTurn(stack.getId(), type.getId());
                int left = from - ctx.currentTurn();
                reason = from == StackManeuvers.COOLDOWN_AFTER_MISSION
                        ? "En enfriamiento: empieza a contar cuando el grupo termine de retirarse."
                        : "En enfriamiento: disponible en " + BattleRules.ut(left) + ".";
            } else if (reinforce && target == null) {
                reason = "No hay otro grupo de la misma clase en esta zona, en posición y sin órdenes.";
            } else if (strike && target == null) {
                reason = "No hay ningún grupo enemigo con la posición fijada.";
            } else if (transfer && target == null) {
                reason = "No hay otro grupo propio en esta zona.";
            } else if (rejection.get() == OrderRejection.NOT_ENOUGH_COMMAND) {
                reason = "Faltan puntos de mando: cuesta " + type.getCommandPointCost() + " y hay "
                        + stack.getSide().getCommandPoints() + ".";
            } else if (rejection.get() == OrderRejection.NOT_HIDDEN) {
                reason = "Visible: el enemigo ve este grupo. El bombardeo solo sale con la exposición en «Furtivo».";
            } else if (rejection.get() == OrderRejection.LOW_FUEL) {
                reason = "Combustible: necesita " + Math.round(Reconnaissance.MIN_FUEL) + " % y le queda "
                        + Math.round(stack.getFuel()) + " %.";
            } else if (rejection.get() == OrderRejection.DETECTED) {
                reason = "Detectado: el enemigo tiene fijada la posición del grupo. Espera a que la exposición baje"
                        + " de «Posición fijada».";
            } else if (rejection.get() == OrderRejection.WEAPON_RELOADING) {
                int left = stack.getSlot2ReadyAtTurn() - ctx.currentTurn();
                String weapon = loadouts.findByShipClassId(stack.getShipClass().getId()).stream()
                        .filter(l -> l.getSlot() == 2).map(l -> l.getWeapon().getName()).findFirst()
                        .orElse("Arma de distancia");
                reason = weapon + " recargando: disponible en " + BattleRules.ut(left) + ".";
            }
            result.add(new BattleView.OrderOption(type.getId(), type.getName(), false, reason, hint, targetKind,
                    percents, false, scale, orderFacts(type), groupLabel(type),
                    speedOptions(stack, type, geometry)));
        }
        return result;
    }

    /**
     * Marchas del viaje que se pueden elegir (órdenes con speedChoice, el avance), con los turnos que tardaría y su efecto
     * en la firma. Marcada, la de crucero (80 %).
     */
    private static List<BattleView.SpeedOption> speedOptions(BattleStack stack, OrderType type, ZoneGeometry geometry) {
        if (!type.isSpeedChoice()) {
            return List.of();
        }
        int destination = BattleRules.destinationZone(stack.getSide().getSideRole(), stack.getZoneIndex(),
                type.getZoneOffset());
        List<BattleView.SpeedOption> result = new ArrayList<>();
        for (int choice : StackManeuvers.SPEED_CHOICES) {
            String travel = BattleRules.isValidZone(destination) && geometry != null
                    ? " · " + turnsLabel(geometry.travelTurnsFrom(StackManeuvers.position(stack, geometry), destination,
                            StackManeuvers.missionSpeed(stack, type, choice)))
                    : "";
            String label = choice == StackManeuvers.AFTERBURNER_CHOICE
                    ? "Postquemadores" + travel + " (firma ×" + decimal(stack.getShipClass().getAfterburnerSignature()) + ")"
                    : StackManeuvers.throttleName(choice) + " " + choice + " %" + travel + (choice == StackManeuvers.CRUISE_THROTTLE ? ""
                            : " (firma ×" + decimal(StackManeuvers.throttleSignatureFactor(choice)) + ")");
            result.add(new BattleView.SpeedOption(choice, label, choice == StackManeuvers.CRUISE_THROTTLE));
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
            case BARRAGE -> "Espera a que su arma de distancia esté lista y abre fuego con ella esa UT; su arma de"
                    + " corta distancia no dispara salvo para devolver el fuego. Mientras espera va al 75 % de marcha,"
                    + " delata menos y el enemigo pierde antes la inteligencia. Solo puede retirarse." + cd;
            case ENERGY_TRANSFER -> "Pasa hasta el 25 % de su escudo máximo a otro grupo propio de su zona o a 1"
                    + " zona (lo que no le cabe se queda). El grupo que la recibe puede seguir con sus órdenes." + cost + cd;
            case EFFECT -> switch (type.getCode()) {
                case "DRAW_FIRE" -> "Durante " + duration + " va al 100 % de marcha (más agilidad y más firma) y la cadencia de sus armas"
                        + " sube (×0,5 entre disparos)."
                        + cost + cd;
                case "ATTACK_ORDER" -> "Durante " + duration + " todos los grupos del bando aciertan más." + cost + cd;
                case "EVASION_ORDER" -> "Durante " + duration + " todos los grupos del bando esquivan más (maniobrabilidad"
                        + " ×1,5) y las bahías de servicio de las naves de apoyo reparan el doble de veces." + cost + cd;
                case "QUICK_DEFENSE" -> "Durante " + duration + " sus armas disparan a los grupos enemigos más"
                        + " cercanos, fija los blancos antes (×1,5), sus sensores ganan potencia (×1,25) y sus antiaéreos"
                        + " derriban misiles con más probabilidad (×1,2)." + cost + cd;
                case "HIGH_POWER_SCAN" -> "Durante " + duration + " sus sensores ganan potencia (×1,5) a todas las"
                        + " distancias y alcance (×1,3): ve más y más lejos. A cambio, se le ve más (firma ×1,15)." + cost + cd;
                default -> "Efecto durante " + duration + "." + cost + cd;
            };
            default -> null;
        };
    }

    /** Fichas de la misión de reconocimiento: requisitos, controles y estados (Reconnaissance). */
    private static List<BattleView.Fact> reconnaissanceFacts(OrderType type) {
        List<BattleView.Fact> f = new ArrayList<>();
        f.add(new BattleView.Fact("Naves", "grupo entero", "Para mandar solo una parte, antes divide el grupo."));
        f.add(new BattleView.Fact("Requisitos", "exposición en «" + IntelLevel.STEALTH.label() + "» y "
                + Math.round(Reconnaissance.MIN_FUEL) + " % de combustible",
                "El enemigo no debe verlo y necesita combustible para escapar si lo atacan. Debe estar en espera de órdenes."));
        f.add(new BattleView.Fact("Zona objetivo", "la suya o hacia delante, hasta el primer contacto enemigo",
                "Cuentan los contactos que ves, los recordados y los fantasmas. Sin contactos delante, hasta el final."));
        f.add(new BattleView.Fact("En destino", turnsLabel(type.getDurationTurns()),
                "Sus sensores escuchan: ven como activos a potencia baja, sin emitir."));
        f.add(new BattleView.Fact("Controles", "marcha " + type.getThrottle() + " %, sensores en pasivo a potencia"
                + " baja, armas bloqueadas", "Los fija la misión hasta que termina; las bengalas defienden siempre."));
        f.add(new BattleView.Fact("Si lo detectan", "con «" + Reconnaissance.CANCEL_LEVEL.label() + "» se cancela",
                "Vuelve a su origen al " + StackManeuvers.CANCELLED_THROTTLE + " % de marcha, con todo bloqueado."));
        f.add(new BattleView.Fact("Si le disparan", "responde esa UT y se retira",
                "Retirada: a la zona anterior a su origen, con postquemadores y maniobras de emergencia, solo bengalas."
                        + " Volviendo de una misión cumplida, solo enciende postquemadores y maniobras."));
        f.add(new BattleView.Fact("Enfriamiento", turnsLabel(type.getCooldownTurns()) + ", desde que termina", null));
        return f;
    }

    /** Qué hará la orden: destino y duración. */
    private static String orderHint(BattleStack stack, OrderType type, int turn, ZoneGeometry geometry,
                                    Map<Integer, String> zoneNames) {
        if (type.getBehavior() == OrderBehavior.HOLD) {
            return "Se queda en su zona y combate.";
        }
        if ("PATROL".equals(type.getCode())) {
            return "Misión de relleno, sin modificaciones: patrulla donde está durante " + type.getDurationTurns()
                    + " UT y combate con normalidad. Se cancela con la Retirada.";
        }
        if (type.getBehavior() == OrderBehavior.REINFORCE) {
            return "Se une a otro grupo de su clase en esta zona: suman naves, casco y escudo.";
        }
        if (type.getBehavior() == OrderBehavior.FALL_BACK) {
            return "Retrocede a la zona elegida a velocidad normal, combatiendo. No se puede cancelar.";
        }
        if (type.getBehavior() == OrderBehavior.WITHDRAW && StackManeuvers.effectActive(stack, turn)) {
            int zone = StackManeuvers.defaultRetreatZone(stack);
            int travel = geometry.travelTurnsFrom(StackManeuvers.position(stack, geometry), zone, StackManeuvers.withdrawSpeed(stack));
            String name = stack.getEffectOrder() != null ? stack.getEffectOrder().getName() : "la orden";
            return "Cancela " + name + " y se retira a " + shortName(zoneNames.getOrDefault(zone, "Zona " + zone))
                    + " (" + turnsLabel(travel) + "), con los postquemadores (más rápido y más firma), sin disparar y con más evasión. No se puede cancelar.";
        }
        if (type.getBehavior() == OrderBehavior.WITHDRAW && StackManeuvers.barragePending(stack, turn)) {
            int zone = StackManeuvers.defaultRetreatZone(stack);
            int travel = geometry.travelTurnsFrom(StackManeuvers.position(stack, geometry), zone, StackManeuvers.withdrawSpeed(stack));
            return "Cancela la artillería y se retira a " + shortName(zoneNames.getOrDefault(zone, "Zona " + zone))
                    + " (" + turnsLabel(travel) + "), con los postquemadores (más rápido y más firma), sin disparar y con más evasión. No se puede cancelar.";
        }
        String tactical = tacticalHint(type);
        if (tactical != null) {
            return tactical;
        }
        if (type.getBehavior() == OrderBehavior.WITHDRAW) {
            int zone = StackManeuvers.defaultRetreatZone(stack);
            int travel = StackManeuvers.retreatTurns(stack, zone, turn, geometry);
            return "Cancela la misión y vuelve a " + shortName(zoneNames.getOrDefault(zone, "Zona " + zone))
                    + " (" + turnsLabel(travel) + "), con los postquemadores (más rápido y más firma), sin disparar y con más evasión. No se puede cancelar.";
        }
        if (type.isModifiersOnStation() && "AIR_SUPERIORITY".equals(type.getCode())) {
            return "Viaja al 100 % de marcha a la zona objetivo (de la suya a 2 adelante), combatiendo por el camino."
                    + " Al llegar, solo esa UT, la potencia de sus sensores y su adquisición suben ×1,5. Después vuelve"
                    + " a su zona con los postquemadores, combatiendo y sin las bonificaciones.";
        }
        if (type.isModifiersOnStation()) {
            return "Viaja a la zona objetivo (la suya o la siguiente), combatiendo por el camino. Al llegar, solo esa"
                    + " UT, su cañón de asalto pasa del 35 % al 70 % de eficacia a 1 zona, a cambio de esquivar menos"
                    + " (evasión ×0,8) y delatarse más al disparar el cañón (×1,5). Después vuelve a su zona sin ellas.";
        }
        if (Reconnaissance.is(type)) {
            return "Vuela sin dejarse ver a la zona objetivo (marcha " + type.getThrottle() + " %, sensores en pasivo,"
                    + " armas bloqueadas), escucha allí " + turnsLabel(type.getDurationTurns()) + " y vuelve. Si el"
                    + " enemigo llega a «" + Reconnaissance.CANCEL_LEVEL.label() + "» sobre él, cancela y vuelve; si le"
                    + " disparan, responde esa UT y se retira.";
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
        int travel = geometry.travelTurnsFrom(StackManeuvers.position(stack, geometry), destination, StackManeuvers.missionSpeed(stack, type));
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
                                                                    OrderContext ctx, ZoneGeometry geometry,
                                                                    Map<Integer, String> zoneNames) {
        List<BattleView.TargetOption> result = new ArrayList<>();
        List<Integer> zones = OrderValidator.destinations(stack, type, ctx);   // el reconocimiento, hasta el 1.er contacto
        // El fuego de apoyo sale marcado a la zona más lejana que permite (la vecina); el resto, a la más cercana.
        boolean aim = type.isModifiersOnStation();
        Integer preferred = aim && !zones.isEmpty() ? zones.get(zones.size() - 1) : null;
        for (int zone : zones) {
            String name = shortName(zoneNames.getOrDefault(zone, "Zona " + zone));
            String label;
            if (zone == stack.getZoneIndex()) {
                label = name + " · su zona, sin viaje";
            } else {
                int travel = geometry.travelTurnsFrom(StackManeuvers.position(stack, geometry), zone, StackManeuvers.missionSpeed(stack, type));
                label = name + " · " + turnsLabel(travel) + " de viaje";
            }
            result.add(new BattleView.TargetOption((long) zone, label, destinationKind(type),
                    preferred != null && zone == preferred));
        }
        return result;
    }

    private static String turnsLabel(int turns) {
        return BattleRules.ut(turns);
    }

    // ---------- Grupos enemigos según la inteligencia ----------

    /**
     * Ficha de un grupo enemigo visible con lo que permite su inteligencia (IntelLevel) y, por herencia, lo que se
     * recuerda de él (contact): Contacto, la firma total aproximada; Posicionando, el tamaño y la firma; Analizando,
     * las naves (aproximadas hasta Evaluando) y la velocidad; Escaneando, la clase; Evaluando, casco y escudo;
     * Completado, el enfriamiento de sus armas. La clase recordada se mantiene; las naves, el casco y el escudo salen como
     * último dato, con su edad.
     */
    private BattleView.UnitCard enemyCard(BattleStack e, String name, double info, double offset, int turn,
                                          BattleContact contact, int lastResolved) {
        IntelLevel level = IntelLevel.of(info);
        boolean classKnown = level.atLeast(IntelLevel.SCANNING) || (contact != null && contact.getKnownClass() != null);
        boolean sizeKnown = level.atLeast(IntelLevel.POSITIONING) || (contact != null && contact.getSize() != null);
        String size = e.getShipClass().getSize() == null ? "?" : e.getShipClass().getSize().getLabel();
        String title = classKnown ? e.getShipClass().getName() : sizeKnown ? "Grupo " + size : "Contacto";

        List<String> details = new ArrayList<>();
        int[] signature = IntelFormulas.signatureRange((double) e.getShipClass().getSignature() * e.getShipCount(),
                info, offset);
        if (signature != null) {
            details.add(signature[0] == signature[1] ? "firma " + signature[0]
                    : "firma ≈ " + signature[0] + "–" + signature[1]);
        }
        int[] range = IntelFormulas.countRange(e.getShipCount(), info, offset);
        if (range != null) {
            details.add(shipsLabel(range));
            details.add("velocidad " + StackManeuvers.travelSpeed(e));
        } else if (contact != null && contact.getCountSeen() != null
                && ContactMemory.fresh(contact.getCountTurn(), lastResolved)) {
            int[] old = IntelFormulas.countRange(contact.getCountSeen(), contact.getCountInfo(), offset);
            if (old != null) {
                details.add(shipsLabel(old) + " " + ago(lastResolved, contact.getCountTurn()));
            }
        }
        boolean status = level.atLeast(IntelLevel.EVALUATING);
        if (!status && contact != null && ContactMemory.fresh(contact.getStatusTurn(), lastResolved)) {
            details.add("casco " + contact.getHullPercent() + " %, escudo " + contact.getShieldPercent() + " % "
                    + ago(lastResolved, contact.getStatusTurn()));
        }
        List<BattleView.WeaponView> weapons = level.atLeast(IntelLevel.COMPLETE) ? enemyWeapons(e, turn) : List.of();
        String icon = classKnown ? ShipIcons.insignia(e.getShipClass())
                : sizeKnown ? ShipIcons.contact(e.getShipClass()) : ShipIcons.UNKNOWN_CONTACT;
        return new BattleView.UnitCard(null, name, title, 0,
                status ? hullPercent(e) : -1, status ? shieldPercent(e) : -1,
                knowledgeLabel(info), details.isEmpty() ? null : String.join(" · ", details), true, classKnown, false,
                (int) Math.round(info), null, weapons,
                knowledge(info), icon);
    }

    /**
     * Último contacto de un grupo que se ha vuelto furtivo: donde se le vio por última vez, con lo que se recuerda de
     * él (tamaño y clase si se supieron y el último número de naves, si no ha caducado) y hace cuántos UT se perdió. Sale
     * de un BattleContact (el grupo sigue furtivo) o de un BattleGhost (el grupo reapareció con otro indicativo).
     */
    private BattleView.UnitCard ghostCard(ShipClass known, ShipSize sizeSeen, int lastSeenTurn, Integer countSeen,
                                          Double countInfo, Integer countTurn, String name, double offset,
                                          int lastResolved) {
        List<String> details = new ArrayList<>();
        int turns = Math.max(1, lastResolved - lastSeenTurn);
        details.add("Último contacto: hace " + BattleRules.ut(turns));
        if (countSeen != null && ContactMemory.fresh(countTurn, lastResolved)) {
            int[] old = IntelFormulas.countRange(countSeen, countInfo, offset);
            if (old != null) {
                details.add(shipsLabel(old) + " " + ago(lastResolved, countTurn));
            }
        }
        String icon = known != null ? ShipIcons.insignia(known)
                : sizeSeen != null ? "contacto-" + sizeSeen.name().toLowerCase(java.util.Locale.ROOT)
                : ShipIcons.UNKNOWN_CONTACT;
        String title = known != null ? known.getName() : sizeSeen != null ? "Grupo " + sizeSeen.getLabel() : "Contacto";
        return new BattleView.UnitCard(null, name, title, 0, -1, -1,
                "Contacto perdido", String.join(" · ", details), true, false, false, -1, null, List.of(),
                new BattleView.Exposure("Contacto perdido", "lost", 0, "fa-ghost"), icon);
    }

    /** Alias del indicativo de un grupo enemigo (0 si aún no hay contacto). */
    private static int aliasOf(BattleContact c) {
        return c == null ? 0 : c.getAlias();
    }

    private static String shipsLabel(int[] range) {
        return range[0] == range[1] ? range[0] + " naves" : "≈ " + range[0] + "–" + range[1] + " naves";
    }

    /** Tipo de tarjetas en una zona del mapa: rank da el orden (por tamaño y, dentro de él, por firma). */
    private record GroupKey(long rank, String label) {
    }

    private static final GroupKey GHOST_KEY = new GroupKey(Long.MAX_VALUE, "Últimos contactos");
    /** Contactos de los que aún no se sabe el tamaño: después de los grupos conocidos. */
    private static final GroupKey CONTACT_KEY = new GroupKey(Long.MAX_VALUE - 1, "Contactos");

    private static long sizeRank(ShipSize size) {
        return (size == null ? ShipSize.MEDIUM.ordinal() : size.ordinal()) * 1_000_000L;
    }

    private static GroupKey classKey(ShipClass c) {
        return new GroupKey(sizeRank(c.getSize()) + c.getSignature() * 100L + c.getId() % 100, c.getName());
    }

    /** Grupos enemigos de clase desconocida: después de las clases sabidas de su tamaño. */
    private static GroupKey sizeKey(ShipSize size) {
        return new GroupKey(sizeRank(size) + 999_999L, "Grupo " + (size == null ? "?" : size.getLabel()));
    }

    /** Agrupa y ordena las tarjetas de una zona; own: los propios suman sus naves. */
    private static List<BattleView.CardGroup> cardGroups(Map<GroupKey, List<BattleView.UnitCard>> groups, boolean own) {
        return groups.entrySet().stream()
                .sorted(Comparator.comparingLong((Map.Entry<GroupKey, List<BattleView.UnitCard>> en) -> en.getKey().rank())
                        .thenComparing(en -> en.getKey().label()))
                .map(en -> {
                    List<BattleView.UnitCard> cards = en.getValue().stream()
                            .sorted(Comparator.comparing(BattleView.UnitCard::name, GROUP_NAME_ORDER)).toList();
                    int ships = own ? cards.stream().mapToInt(BattleView.UnitCard::ships).sum() : 0;
                    return new BattleView.CardGroup(en.getKey().label(), ships, cards);
                })
                .toList();
    }

    /** Orden natural de los nombres de grupo: "CR-2" antes que "CR-10". */
    private static final Comparator<String> GROUP_NAME_ORDER = (a, b) -> {
        String pa = a.replaceAll("\\d+$", ""), pb = b.replaceAll("\\d+$", "");
        int c = pa.compareTo(pb);
        if (c != 0) {
            return c;
        }
        String na = a.substring(pa.length()), nb = b.substring(pb.length());
        if (na.isEmpty() || nb.isEmpty()) {
            return a.compareTo(b);
        }
        return Long.compare(Long.parseLong(na), Long.parseLong(nb));
    };

    /** Antigüedad de un dato recordado: "(hace 3 UT)". */
    private static String ago(int lastResolved, Integer seenTurn) {
        int turns = seenTurn == null ? 0 : Math.max(0, lastResolved - seenTurn);
        return turns == 0 ? "(esta UT)" : "(hace " + turns + " UT)";
    }

    /** Armas de un grupo enemigo con información completa: solo el tipo y los turnos que le faltan para disparar. */
    private List<BattleView.WeaponView> enemyWeapons(BattleStack e, int turn) {
        List<BattleView.WeaponView> result = new ArrayList<>();
        for (ShipClassWeapon slot : loadouts.findByShipClassId(e.getShipClass().getId())) {
            int readyAt = e.readyAt(slot.getSlot());
            result.add(new BattleView.WeaponView(slot.getSlot(), slot.getWeapon().getName(), slot.getMounts(),
                    slot.getWeapon().getCooldownTurns(), Math.max(0, readyAt - turn), null, null, null, null,
                    0, 0, slot.getWeapon().isInterceptable(), List.of(), List.of(), slot.getWeapon().isService(), -1, -1,
                    List.of(), List.of()));
        }
        result.sort(Comparator.comparingInt(BattleView.WeaponView::slot));
        return result;
    }

    /** Nivel de lo que se sabe de un grupo con esa inteligencia (lo mismo para los propios y los enemigos). */
    private static String knowledgeLabel(double info) {
        return knowledge(info).label();
    }

    private static BattleView.Exposure knowledge(double info) {
        IntelLevel l = IntelLevel.of(info);
        return new BattleView.Exposure(l.label(), l.kind(), l.rank(), l.icon());
    }

    /** Lo que el enemigo sabe de un grupo propio; sin fila todavía, nada (furtivo). */
    private static BattleView.Exposure exposure(Double enemyInfo) {
        return knowledge(enemyInfo == null ? 0 : enemyInfo);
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
     * Valor y riesgo de un reconocimiento con cada porcentaje de naves, para que el jugador elija: el valor es lo que
     * suman sus naves al objetivo de inteligencia (IntelFormulas.shipsBonus) y el riesgo, cuánto se le ve por la firma
     * del grupo (groupSignatureFactor). Vacío si la orden no es de reconocimiento (encubierta sin ataque).
     */
    private static List<String> missionScale(BattleStack stack, OrderType type, List<Integer> percents) {
        if (!type.isCovert() || type.isCovertStrike()) {
            return List.of();
        }
        List<String> result = new ArrayList<>();
        for (int p : percents) {
            int ships = BattleRules.shipsSent(stack.getShipCount(), p);
            double efficiency = IntelFormulas.shipsBonusShare(ships);
            double detection = IntelFormulas.groupSignatureFactor(stack.getShipClass().getSize(), ships);
            String value = efficiency < 0.3 ? "Muy bajo" : efficiency < 0.55 ? "Bajo" : efficiency < 0.75 ? "Medio"
                    : efficiency < 0.88 ? "Alto" : "Muy alto";
            String risk = detection < 0.6 ? "Bajo" : detection < 0.9 ? "Medio" : detection < 1.25 ? "Alto" : "Muy alto";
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

    /**
     * Munición de un arma del grupo, por nave: "cargador/tamaño · reserva" (sin contar todavía, llena).
     */
    /**
     * Lo que hace falta para mostrar la puntería de los grupos propios: los enemigos, lo que se sabe de cada uno, los
     * modificadores (adquisición y exposición) y las zonas (para la distancia).
     */
    private record Aiming(int turn, List<BattleStack> enemies, Map<Long, Double> info, StatResolver stats,
                          List<BattleZone> zones, java.util.function.Function<Long, String> names) {
        /** Distancia entre dos grupos en unidades del eje (como CombatEngine.distance). */
        int distance(BattleStack shooter, BattleStack target) {
            return Math.abs(StackManeuvers.positionAt(shooter, turn) - StackManeuvers.positionAt(target, turn));
        }

        /** Lo que sube por tick la pista del grupo sobre el blanco (como CombatEngine.trackRate, sin la incursión). */
        double rate(BattleStack shooter, BattleStack target, boolean opportunity) {
            return TrackingFormulas.trackRate(
                    stats.apply(ModifierStat.ACQUISITION, shooter, shooter.getShipClass().getTrackAcquisition()),
                    stats.apply(ModifierStat.TRACKABILITY, target, 1.0), info.getOrDefault(target.getId(), 0.0),
                    opportunity, shooter.getShipClass().getTrackOpportunityBonus(), false);
        }

        /** El arma puede seguir al blanco: la inteligencia que pide y a su alcance. */
        boolean reachable(BattleStack shooter, Weapon w, BattleStack target) {
            return target.getShipCount() > 0 && !w.isPassive()
                    && TrackingFormulas.intelEnough(info.getOrDefault(target.getId(), 0.0), w.getMinIntel())
                    && distance(shooter, target) <= w.getRangeUnits();
        }

        /** Clase del blanco si está Escaneado; si no, su tamaño (Posicionando) o "Contacto". */
        String label(BattleStack target) {
            double i = info.getOrDefault(target.getId(), 0.0);
            if (IntelLevel.reached(i, IntelLevel.SCANNING)) {
                return target.getShipClass().getName();
            }
            if (!IntelLevel.reached(i, IntelLevel.POSITIONING)) {
                return "Contacto";
            }
            return target.getShipClass().getSize() == null ? "?" : "Grupo " + target.getShipClass().getSize().getLabel();
        }
    }

    /** Ticks que le faltan a una barra para llegar a 'goal': "fijado", "1 UT", "3 UT" o "—" si no sube. */
    private static String eta(double progress, double goal, double rate) {
        int ticks = TrackingFormulas.ticksTo(progress, goal, rate);
        if (ticks == 0) {
            return "fijado";
        }
        return ticks < 0 ? "—" : BattleRules.ut(ticks);
    }

    // ---------- Tarjeta grande: contactos y pistas ----------

    /**
     * Contactos de los sensores del bando (lo mismo para todos sus grupos): los enemigos que se ven, con su
     * inteligencia, su nivel y su tarjeta, de más a menos inteligencia.
     */
    private List<BattleView.SensorContact> sensorContacts(List<BattleStack> enemies, Map<Long, Double> infoByStack,
                                                          Map<Long, BattleContact> contactByStack,
                                                          java.util.function.Function<Long, String> enemyName,
                                                          long seed, Long ownSideId, int turn, int lastResolved) {
        List<BattleView.SensorContact> list = new ArrayList<>();
        for (BattleStack e : enemies) {
            Double info = infoByStack.get(e.getId());
            if (info == null || !ContactMemory.visible(info) || e.getShipCount() <= 0) {
                continue;
            }
            String name = enemyName.apply(e.getId());
            list.add(new BattleView.SensorContact(e.getId(), name, (int) Math.round(info), knowledge(info),
                    enemyCard(e, name, info, IntelFormulas.stableOffset(seed, ownSideId, e.getId()), turn,
                            contactByStack.get(e.getId()), lastResolved), false, false));
        }
        list.sort(Comparator.comparingInt(BattleView.SensorContact::intel).reversed()
                .thenComparing(BattleView.SensorContact::name));
        return list;
    }

    /**
     * Los contactos del bando vistos desde un grupo: con su blanco prioritario marcado y los que recolecta él
     * (gathererByStack: enemigo -> grupo que recolecta su inteligencia).
     */
    static List<BattleView.SensorContact> forStack(List<BattleView.SensorContact> contacts, Long stackId,
                                                   Long priority, Map<Long, Long> gathererByStack) {
        return contacts.stream().map(k -> new BattleView.SensorContact(k.id(), k.name(), k.intel(), k.level(), k.card(),
                k.id() != null && k.id().equals(priority),
                k.id() != null && stackId != null && stackId.equals(gathererByStack.get(k.id())))).toList();
    }

    /**
     * Pistas de la computadora de tiro del grupo para la tarjeta: blanco, barra (0-100 % de la pista completa), lo que
     * le falta para el umbral más bajo de sus armas y si es el blanco prioritario.
     */
    private List<BattleView.TrackView> trackViews(BattleStack s, List<BattleAcquisition> aims, Aiming aiming) {
        List<BattleAcquisition> pool = aims.stream().filter(a -> a.getSlot() == BattleAcquisition.POOL_SLOT).toList();
        double lowest = loadouts.findByShipClassId(s.getShipClass().getId()).stream()
                .filter(w -> !w.getWeapon().isPassive())
                .mapToDouble(w -> TrackingFormulas.threshold(w.getWeapon().getLockThreshold())).min().orElse(1.0);
        List<BattleView.TrackView> result = new ArrayList<>();
        int tracks = Math.min(TrackingFormulas.MAX_TRACKS, s.getShipClass().getTrackChannels());
        for (int i = 0; i < tracks; i++) {
            TrackingChannel ch = TrackingChannel.POOL[i];
            BattleAcquisition a = poolRow(pool, ch);
            if (a == null) {
                result.add(new BattleView.TrackView(ch.getLabel(), null, null, 0, "", false));
                continue;
            }
            BattleStack t = a.getTargetStack();
            String left = a.getProgress() >= lowest ? ""
                    : eta(a.getProgress(), lowest, aiming.rate(s, t, ch == TrackingChannel.OPPORTUNITY));
            result.add(new BattleView.TrackView(ch.getLabel(), aiming.names().apply(t.getId()), aiming.label(t),
                    percentOf(a.getProgress(), 1.0), left, t.getId().equals(s.getPriorityTargetId())));
        }
        return result;
    }

    /** Barra respecto a una meta, en % (como mucho 100). */
    private static int percentOf(double progress, double goal) {
        return (int) Math.min(100, Math.round(100 * progress / goal));
    }

    /** Pista de la computadora de tiro del grupo con ese papel, o null si está libre. */
    private static BattleAcquisition poolRow(List<BattleAcquisition> pool, TrackingChannel ch) {
        return pool.stream().filter(x -> x.getChannel() == ch).findFirst().orElse(null);
    }

    /**
     * Lo que ve un arma de la computadora de tiro del grupo: cada pista, con su barra respecto al umbral del arma y lo
     * que le falta; y, si es un misil o torpedo, su fijación propia.
     */
    private static List<BattleView.ChannelView> channelViews(BattleStack s, ShipClassWeapon slot,
                                                             List<BattleAcquisition> pool,
                                                             List<BattleAcquisition> ownLocks, Aiming aiming) {
        Weapon w = slot.getWeapon();
        if (w.isService()) {
            return List.of();
        }
        double threshold = TrackingFormulas.threshold(w.getLockThreshold());
        List<BattleView.ChannelView> result = new ArrayList<>();
        int tracks = Math.min(TrackingFormulas.MAX_TRACKS, s.getShipClass().getTrackChannels());
        for (int i = 0; i < tracks; i++) {
            TrackingChannel ch = TrackingChannel.POOL[i];
            BattleAcquisition a = poolRow(pool, ch);
            if (a == null) {
                result.add(new BattleView.ChannelView(ch.getLabel(), null, null, null, 0, null));
                continue;
            }
            BattleStack t = a.getTargetStack();
            result.add(new BattleView.ChannelView(ch.getLabel(), t.getId(), aiming.names().apply(t.getId()),
                    aiming.label(t), percentOf(a.getProgress(), threshold),
                    eta(a.getProgress(), threshold, aiming.rate(s, t, ch == TrackingChannel.OPPORTUNITY))));
        }
        if (TrackingFormulas.needsWeaponLock(w.getLockTicks())) {
            BattleAcquisition lock = ownLocks.isEmpty() ? null : ownLocks.get(0);
            if (lock == null) {
                result.add(new BattleView.ChannelView(TrackingChannel.WEAPON.getLabel(), null, null, null, 0, null));
            } else {
                BattleStack t = lock.getTargetStack();
                BattleAcquisition track = pool.stream().filter(x -> x.getTargetStack() == t).findFirst().orElse(null);
                double rate = TrackingFormulas.weaponLockRate(track == null ? 0 : track.getProgress(), w.getLockTicks());
                result.add(new BattleView.ChannelView(TrackingChannel.WEAPON.getLabel(), t.getId(),
                        aiming.names().apply(t.getId()), aiming.label(t), percentOf(lock.getProgress(), 1.0),
                        eta(lock.getProgress(), 1.0, rate)));
            }
        }
        return result;
    }

    /**
     * Blancos que el arma puede seguir (la inteligencia que pide y a su alcance), del más cercano al más lejano, con la
     * pista que ya los sigue, su barra respecto al umbral del arma y lo que tardaría como prioritario; requested: es el
     * blanco prioritario que eligió el jugador.
     */
    private static List<BattleView.TargetChoice> targetChoices(BattleStack s, ShipClassWeapon slot,
                                                               List<BattleAcquisition> pool, Aiming aiming) {
        Weapon w = slot.getWeapon();
        if (w.isPassive() || s.getShipClass().getTrackChannels() <= 0) {
            return List.of();
        }
        double threshold = TrackingFormulas.threshold(w.getLockThreshold());
        List<BattleStack> options = aiming.enemies().stream()
                .filter(t -> aiming.reachable(s, w, t))
                .sorted(Comparator.comparingInt((BattleStack t) -> aiming.distance(s, t)).thenComparing(BattleStack::getId))
                .toList();
        List<BattleView.TargetChoice> result = new ArrayList<>();
        for (BattleStack t : options) {
            BattleAcquisition a = pool.stream().filter(x -> x.getTargetStack().getId().equals(t.getId()))
                    .findFirst().orElse(null);
            double progress = a == null ? 0 : a.getProgress();
            int d = aiming.distance(s, t);
            result.add(new BattleView.TargetChoice(t.getId(), aiming.names().apply(t.getId()), aiming.label(t),
                    "a " + d + " u",
                    a == null || a.getChannel() == null ? null : a.getChannel().getLabel(),
                    percentOf(progress, threshold), eta(progress, threshold, aiming.rate(s, t, false)),
                    t.getId().equals(s.getPriorityTargetId())));
        }
        return result;
    }

    /** Munición que le queda a un arma (cargador y reserva por nave) respecto a lo que lleva llena, en %. */
    private static int ammoPercent(BattleStack s, ShipClassWeapon slot) {
        Weapon w = slot.getWeapon();
        double magazine = Ammo.magazine(s, slot.getSlot());
        double reserve = Ammo.reserve(s, slot.getSlot());
        if (magazine < 0 || reserve < 0) {
            return 100;
        }
        double full = Math.max(1, w.getMagazineSize()) + Math.max(0, w.getAmmoCapacity());
        return (int) Math.max(0, Math.min(100, Math.round(100 * (magazine + reserve) / full)));
    }

    private static String ammoLabel(BattleStack s, ShipClassWeapon slot) {
        Weapon w = slot.getWeapon();
        double magazine = Ammo.magazine(s, slot.getSlot());
        double reserve = Ammo.reserve(s, slot.getSlot());
        if (magazine < 0 || reserve < 0) {
            magazine = Math.max(1, w.getMagazineSize());
            reserve = w.getAmmoCapacity();
        }
        return (int) Math.floor(magazine + 1e-9) + "/" + Math.max(1, w.getMagazineSize()) + " · "
                + (int) Math.floor(reserve + 1e-9);
    }

    /**
     * Las dos armas del grupo: cuántos turnos le faltan a cada una para volver a disparar (0 = lista) y qué hace.
     * - Recargando: disparó y aún no está lista (blanco: al que disparó).
     * - Disparando: está lista y dispara en el turno que viene (disparó el último turno o tiene un blanco fijado).
     * - Apuntando: la fijación sobre su mejor blanco aún no llega a su umbral (con el porcentaje).
     * - Sin blanco.
     * Los blancos se nombran con el indicativo enemigo (o "destruido").
     */
    private List<BattleView.WeaponView> weaponsOf(BattleStack s, int turn, List<BattleAcquisition> aims,
                                                  java.util.function.Function<Long, String> enemyName, Aiming aiming) {
        int lastTurn = turn - 1;
        List<BattleView.WeaponView> result = new ArrayList<>();
        for (ShipClassWeapon slot : loadouts.findByShipClassId(s.getShipClass().getId())) {
            // Las pistas del grupo (ranura 0) y la fijación propia del arma (su ranura: misiles y torpedos).
            List<BattleAcquisition> pool = aims.stream().filter(a -> a.getSlot() == BattleAcquisition.POOL_SLOT).toList();
            List<BattleAcquisition> ownLocks = aims.stream().filter(a -> a.getSlot() == slot.getSlot()).toList();
            WeaponAim bestAim = bestAim(s, slot, pool, ownLocks, aiming);
            int readyAt = s.readyAt(slot.getSlot());
            Long lastTarget = s.targetId(slot.getSlot());
            Integer firedTurn = s.firedTurn(slot.getSlot());
            int toReady = Math.max(0, readyAt - turn);

            String state;
            String kind;
            String target = null;
            int aimPercent = -1;
            if (Ammo.dry(s, slot.getSlot())) {
                state = "Sin munición";
                kind = "dry";
            } else if (slot.getWeapon().isService()) {
                // Bahía de servicio: no dispara; tras el combate repara o reabastece (no de viaje).
                boolean working = s.getStatus() != StackStatus.IN_TRANSIT;
                state = working ? "Repara y reabastece tras el combate" : "De viaje: sin servicio";
                kind = working ? "service" : "idle";
            } else if (slot.getWeapon().isCountermeasure()) {
                // Bengalas: no disparan; desvían los misiles que lanzan contra el grupo (Countermeasures).
                state = "Contra misiles: desvía " + Math.round(100 * slot.getWeapon().getSelfDefense()) + " %";
                kind = "flare";
            } else if (toReady > 0) {
                state = "Recargando";
                kind = "reload";
                target = lastTarget != null ? enemyName.apply(lastTarget) : null;
            } else if (firedTurn != null && firedTurn == lastTurn && lastTarget != null) {
                state = "Disparando";
                kind = "fire";
                target = enemyName.apply(lastTarget);
            } else if (bestAim != null) {
                target = enemyName.apply(bestAim.target().getId());
                if (bestAim.ready()) {
                    // Lista y con el blanco fijado: dispara en el turno que viene.
                    state = "Disparando";
                    kind = "fire";
                } else {
                    aimPercent = bestAim.percent();
                    state = (bestAim.locking() ? "Fijando " : "Apuntando ") + aimPercent + " %";
                    kind = "aim";
                }
            } else {
                state = "Sin blanco";
                kind = "idle";
            }
            result.add(new BattleView.WeaponView(slot.getSlot(), slot.getWeapon().getName(), slot.getMounts(),
                    slot.getWeapon().getCooldownTurns(), toReady, state, kind, target, ammoLabel(s, slot),
                    (int) Math.round(slot.getWeapon().getDamage()), (int) Math.round(slot.getWeapon().getPenetration()),
                    slot.getWeapon().isInterceptable(), slot.getWeapon().isService() ? List.of() : ranges(slot.getWeapon()),
                    withTracking(weaponFacts(slot.getWeapon(), slot.getMounts(), s.getShipCount()), s, slot),
                    slot.getWeapon().isService(), ammoPercent(s, slot), aimPercent,
                    aiming == null ? List.of() : channelViews(s, slot, pool, ownLocks, aiming),
                    aiming == null ? List.of() : targetChoices(s, slot, pool, aiming)));
        }
        result.sort(Comparator.comparingInt(BattleView.WeaponView::slot));
        return result;
    }

    /**
     * Cómo va un arma con su mejor blanco: ready = disparará en cuanto esté cargada (la pista llega a su umbral y, si
     * es un misil o torpedo, su fijación está completa); locking = la pista ya vale y está fijando el misil.
     */
    private record WeaponAim(BattleStack target, int percent, boolean ready, boolean locking) {
    }

    private static WeaponAim bestAim(BattleStack s, ShipClassWeapon slot, List<BattleAcquisition> pool,
                                     List<BattleAcquisition> ownLocks, Aiming aiming) {
        Weapon w = slot.getWeapon();
        double threshold = TrackingFormulas.threshold(w.getLockThreshold());
        boolean needsLock = TrackingFormulas.needsWeaponLock(w.getLockTicks());
        if (needsLock && !ownLocks.isEmpty()) {
            BattleAcquisition lock = ownLocks.get(0);
            return new WeaponAim(lock.getTargetStack(), percentOf(lock.getProgress(), 1.0),
                    TrackingFormulas.ready(lock.getProgress(), 1.0), true);
        }
        BattleAcquisition best = pool.stream()
                .filter(a -> a.getProgress() > 0)
                .filter(a -> aiming == null || aiming.reachable(s, w, a.getTargetStack()))
                .max(Comparator.comparingDouble(BattleAcquisition::getProgress)
                        .thenComparing(a -> -a.getTargetStack().getId()))
                .orElse(null);
        if (best == null) {
            return null;
        }
        boolean trackReady = TrackingFormulas.ready(best.getProgress(), threshold);
        return new WeaponAim(best.getTargetStack(), percentOf(best.getProgress(), threshold),
                trackReady && !needsLock, false);
    }

    /** Computadora de tiro del grupo: "3 pistas · adquisición 0,4". */
    private static String acquisitionLabel(ShipClass c) {
        return c.getTrackChannels() + " pistas · adquisición " + decimal(c.getTrackAcquisition());
    }

    /** Casco y escudo en números, y las características de la clase para la ventana de órdenes. */
    private static BattleView.Details details(BattleStack s, List<ShipClassWeapon> slots) {
        ShipClass c = s.getShipClass();
        long n = s.getShipCount();
        return new BattleView.Details(
                Math.round(s.getHullPool()), n * c.getHull(),
                Math.round(s.getShieldPool()), n * c.getShield(), n * c.getShieldRegen(),
                c.getArmor(), decimal(Math.round(c.getSpeed() * c.getManeuverability()) / 100.0), c.getSignature(), StackManeuvers.travelSpeed(s),
                c.getSize() == null ? "—" : c.getSize().getLabel(), acquisitionLabel(c),
                (int) Math.round(100 * Countermeasures.baseChance(slots)), (int) Math.round(c.getShieldHardness()),
                (int) Math.round(c.getSensorFocus()), (int) Math.round(c.getSensorAmplitude()),
                decimal(c.getSensorFrequency()) + " (" + Math.round(100 * c.getSensorFrequency() * IntelFormulas.FREQUENCY_SCALE) + " % por UT)", (int) Math.round(c.getSensorEmission()),
                sensorRanges(c, s.getShipCount()),
                (int) Math.floor(s.getFuel() + 1e-9), decimal(c.getFuelTankCost() * n),
                EmergencyManeuvers.available(c), s.isEmergencyManeuvers());
    }

    /** Distancias de referencia de la tabla de los sensores (unidades del eje) y su nombre. */
    private static final int[] SENSOR_REFERENCE_DISTANCES = { 0, 800, 1400, 2100 };
    private static final String[] SENSOR_REFERENCE_LABELS = { "Misma zona", "Frente a frente", "Línea a línea",
            "Retaguardias" };
    /** Firmas de grupo de referencia: caza ligero, crucero y acorazado con sus naves de referencia. */
    private static final int[] SENSOR_REFERENCE_SIGNATURES = { 120, 4800, 14600 };

    /**
     * Objetivo de inteligencia que dan los sensores del grupo, él solo, a cada distancia de referencia contra un blanco
     * pequeño, mediano y grande de firma normal (sin actividad, misiones ni modificadores).
     */
    private static List<BattleView.SensorRange> sensorRanges(ShipClass c, int ships) {
        List<BattleView.SensorRange> result = new ArrayList<>();
        double power = IntelFormulas.powerFactor(c.getSensorPower(), 1.0);   // con su potencia de serie (Normal)
        for (int i = 0; i < SENSOR_REFERENCE_DISTANCES.length; i++) {
            List<BattleView.SensorCap> caps = new ArrayList<>();
            for (int sig : SENSOR_REFERENCE_SIGNATURES) {
                IntelFormulas.Observation o = IntelFormulas.observe(SENSOR_REFERENCE_DISTANCES[i], c.getSensorFocus(),
                        IntelFormulas.poweredAmplitude(c.getSensorAmplitude(), power), 1.0, sig,
                        IntelFormulas.poweredFrequency(c.getSensorFrequency(), power), ships, 0, 1.0);
                double target = IntelFormulas.target(List.of(o), 0).target();
                caps.add(new BattleView.SensorCap((int) Math.round(target), knowledge(target).kind()));
            }
            result.add(new BattleView.SensorRange(SENSOR_REFERENCE_LABELS[i], caps));
        }
        return result;
    }

    /** Ficha completa de un arma del grupo propio. */
    /** Añade a la ficha del arma lo que necesita de la computadora de tiro del grupo: umbral de pista y fijación propia. */
    private static List<BattleView.Fact> withTracking(List<BattleView.Fact> facts, BattleStack s, ShipClassWeapon slot) {
        Weapon w = slot.getWeapon();
        if (w.isService()) {
            return facts;
        }
        List<BattleView.Fact> f = new ArrayList<>(facts);
        f.add(new BattleView.Fact("Umbral de pista", Math.round(100 * TrackingFormulas.threshold(w.getLockThreshold()))
                + " %", "Dispara a un blanco cuando la pista de la computadora de tiro del grupo sobre él llega a este"
                        + " punto. La computadora (" + acquisitionLabel(s.getShipClass()) + ") sigue a la vez una pista"
                        + " principal, una prioritaria y una de oportunidad."));
        if (TrackingFormulas.needsWeaponLock(w.getLockTicks())) {
            f.add(new BattleView.Fact("Fijación propia", decimal(w.getLockTicks()) + " UT con la pista completa",
                    "Además de la pista, el arma fija su blanco antes de cada lanzamiento: se llena antes cuanto mejor"
                            + " es la pista y se gasta al disparar."));
        }
        return f;
    }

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
            f.add(new BattleView.Fact("Resolución", decimal(w.getResolution()),
                    "Tamaño de nave (firma de serie) contra el que acierta el 75 %: con naves más pequeñas, bastante"
                            + " menos (la mitad deja el 43 %); con más grandes, hasta el 100 %."));
            f.add(new BattleView.Fact("Firma mínima", decimal(w.getMinSignature()),
                    "Firma del grupo blanco que necesita: con más firma (más naves, postquemadores, emisión) acierta"
                            + " más, hasta ×" + decimal(CombatFormulas.SIGNATURE_BONUS_MAX) + "; con menos, menos."));
            f.add(new BattleView.Fact("Proyectil", decimal(w.getProjectileSpeed()),
                    "Velocidad del proyectil: cuanto más lento, más tiempo tiene el blanco para apartarse de lejos."));
            f.add(new BattleView.Fact("Seguimiento", decimal(w.getTrackingSpeed()),
                    "Lo que sigue la montura: de cerca, un blanco ágil cruza el visor deprisa y las monturas lentas no lo"
                            + " siguen."));
            f.add(new BattleView.Fact("Distancia ideal", Math.round(CombatFormulas.DISTANCE_STEP_UNITS
                    * CombatFormulas.idealDistance(w.getProjectileSpeed(), w.getTrackingSpeed())) + " u",
                    "Donde menos esquivan sus blancos, sean cuales sean: √(proyectil / seguimiento) - 1 pasos."));
            f.add(new BattleView.Fact("Alcance máximo", w.getRangeUnits() + " u",
                    "Distancia máxima entre su grupo y el blanco, en unidades del eje (el campo mide 3000)."));
        }
        f.add(new BattleView.Fact("Inteligencia mínima", IntelLevel.of(w.getMinIntel()).display(),
                "Inteligencia sobre el blanco que necesita para seguirlo y dispararle."));
        f.add(new BattleView.Fact("Fijación", Math.round(100 * w.getLockThreshold()) + " %",
                "Barra de fijación que necesita para disparar al blanco."));
        f.add(new BattleView.Fact("Recarga", turnsLabel(w.getCooldownTurns()),
                w.getCooldownTurns() == 0 ? "Dispara en cada UT." : "UT sin disparar tras cada andanada."));
        if (w.getPreferredSize() != null) {
            f.add(new BattleView.Fact("Blanco preferido", w.getPreferredSize().getLabel(),
                    "Da más peso a los blancos de este tamaño al elegir a quién disparar."));
        }
        if (w.getInterceptCapacity() > 0) {
            f.add(new BattleView.Fact("Intercepción", Ammo.shotsPerTurn(w) + " misiles por montura y UT",
                    "Protege a los grupos de su bando a su alcance. Contra cada misil hace un intento ("
                            + Math.round(100 * CombatFormulas.INTERCEPT_ATTEMPT_CHANCE) + " %) al lanzarse y otro por"
                            + " cada UT de vuelo: cuanto más lejos se lance, más fácil derribarlo. Cada misil atendido"
                            + " ocupa un disparo, que esa UT no dispara."));
        }
        if (w.getRevealGain() > 0) {
            f.add(new BattleView.Fact("Delación", decimal(w.getRevealGain()) + " % por disparo, hasta "
                    + decimal(w.getRevealCap()), "Cada disparo acerca la inteligencia del enemigo sobre el grupo a ese "
                    + "tope ese % de lo que le falta: muchas naves disparando delatan mucho; una sola, poco."));
        }
        return f;
    }

    /** Ficha de la bahía de servicio: lo que repara, a quién y cuándo. */
    private static List<BattleView.Fact> serviceFacts(Weapon w, int mounts, int ships) {
        long total = (long) mounts * ships;
        List<BattleView.Fact> f = new ArrayList<>();
        f.add(new BattleView.Fact("Bahías", mounts + " por nave · " + total + " en el grupo", null));
        f.add(new BattleView.Fact("Reparación", "+" + decimal(w.getRepairHull()) + " casco y +"
                + decimal(w.getRepairShield()) + " escudo por bahía y UT",
                "En el grupo: +" + decimal(w.getRepairHull() * total) + " casco y +"
                        + decimal(w.getRepairShield() * total) + " escudo por UT."));
        f.add(new BattleView.Fact("A quién", "al grupo propio más dañado de su zona, él incluido",
                "Por porcentaje: el casco al que menos casco le queda y el escudo al que menos escudo; lo que sobra"
                        + " pasa al siguiente."));
        f.add(new BattleView.Fact("Cuándo", "cada UT, tras el combate",
                "Solo si la nave de apoyo y el grupo reparado están en posición (no en viaje ni en misión)."));
        f.add(new BattleView.Fact("Naves perdidas", "no las recupera",
                "Repara el casco de las naves que quedan, como mucho hasta su máximo."));
        f.add(new BattleView.Fact("Suministros", "más adelante", "También repartirá suministros cuando existan."));
        return f;
    }

    /** Datos de una orden para la ventana (y la tarjeta de muestra de la administración): naves, destino, duración, enfriamiento, coste y efectos. */
    public List<BattleView.Fact> orderFacts(OrderType type) {
        if (Reconnaissance.is(type)) {
            return reconnaissanceFacts(type);
        }
        List<BattleView.Fact> f = new ArrayList<>();
        OrderBehavior b = type.getBehavior();
        f.add(new BattleView.Fact("Naves", "grupo entero", "Para mandar solo una parte, antes divide el grupo."));
        if (b == OrderBehavior.FALL_BACK) {
            f.add(new BattleView.Fact("Destino", "zona de la retaguardia a elegir", null));
        } else if (type.isModifiersOnStation()) {
            f.add(new BattleView.Fact("Zona objetivo", type.getMaxZoneOffset() >= 2
                    ? "de su zona a " + type.getMaxZoneOffset() + " adelante, a elegir" : "su zona o la siguiente, a elegir",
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
        if (type.isSpeedChoice()) {
            f.add(new BattleView.Fact("Marcha", "a elegir: 60, 80 o 100 % o los postquemadores",
                    "Más marcha, viaje más corto y más agilidad, pero más firma (se le ve antes)."));
        }
        if (type.getThrottle() > 0) {
            f.add(new BattleView.Fact("Marcha", type.getThrottle() + " % en la ida y en destino (más velocidad y más firma)", null));
        }
        if (type.isAutoReturn()) {
            f.add(new BattleView.Fact("Regreso", StackManeuvers.stealthyReturn(type)
                    ? "vuelve sigiloso a su marcha; si lo detectan, enciende los postquemadores (más rápido, más firma)"
                    : "vuelve a su zona con los postquemadores (más rápido, más firma)", null));
        }
        if (type.isCovert()) {
            f.add(new BattleView.Fact("Encubierta", type.isCovertStrike() ? "en la ida; ataca en destino" : "no ataca",
                    type.isCovertStrike()
                            ? "En la ida no dispara salvo si lo detectan; si lo atacan, fracasa y se retira. Vuelve deprisa (×1,5), sin disparar y sin poder fracasar."
                            : "Si el enemigo le fija la posición en la ida o en destino, devuelve el fuego, fracasa y se retira. En la vuelta no fracasa: enciende los postquemadores."));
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
            case SENSORS -> "Frecuencia de los sensores";
            case ACQUISITION -> "Adquisición";
            case SHIELD_REGEN -> "Regeneración del escudo";
            case INTERCEPTION -> "Intercepción";
            case TRACKABILITY -> "Facilidad de fijación";
            case TRACKING -> "Seguimiento";
            case INFO_LOSS -> "Pérdida de inteligencia enemiga";
            case REVEAL -> "Delación al disparar";
            case REACH -> "Alcance de las armas";
            case SENSOR_RANGE -> "Tolerancia del foco de los sensores";
            case NEIGHBOR_RANGE -> "Sin uso (antigua eficacia a 1 zona)";
            case CANNON_REVEAL -> "Delación de los cañones";
            case NEAREST_TARGET -> null;   // se explica en la descripción: blancos más cercanos
            case SENSORS_SAME_ZONE -> "Frecuencia de los sensores en su zona";
            case SENSORS_NEXT_ZONE -> "Frecuencia de los sensores a 1 zona";
            case SENSORS_FAR_ZONE -> "Frecuencia de los sensores a 2 zonas";
            case FOCUS_FIRE -> "Naves con fuego focalizado";
            case CADENCE -> "Cadencia (UT entre disparos)";
            case SERVICE_CADENCE -> "Cadencia de las bahías de servicio";
            case INTEL_TARGET -> "Objetivo de inteligencia (puntos)";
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

    /** Evasión de referencia para la tabla de esquive del arma (un destructor a crucero tiene 1,7; un crucero, 0,4). */
    private static final double REFERENCE_AGILITY = 1.0;

    /**
     * Esquive del arma cada RANGE_TABLE_STEP unidades, de 0 a RANGE_TABLE_MAX, contra un blanco de agilidad
     * REFERENCE_AGILITY; -1 fuera de alcance. Los misiles solo marcan hasta dónde llegan.
     */
    private static List<BattleView.RangeCell> ranges(Weapon w) {
        List<BattleView.RangeCell> cells = new ArrayList<>();
        for (int d = 0; d <= RANGE_TABLE_MAX; d += RANGE_TABLE_STEP) {
            int value = d > w.getRangeUnits() ? -1 : (int) Math.round(100 * CombatFormulas.dodgeFactor(
                    REFERENCE_AGILITY, CombatFormulas.distanceSteps(d), w.getProjectileSpeed(), w.getTrackingSpeed()));
            cells.add(new BattleView.RangeCell(d, value));
        }
        return cells;
    }

    /** Distancias (unidades) de la tabla de alcances de la ventana. */
    private static final int RANGE_TABLE_STEP = 400;
    private static final int RANGE_TABLE_MAX = 1600;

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
        if (s.getMissionPhase() == MissionPhase.CANCELLED) {
            return "cancelled";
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
            return "Artillería: andanada en la UT " + s.getBarrageTurn();
        }
        if (s.getEffectUntilTurn() != null && s.getStatus() == StackStatus.IN_POSITION) {
            String name = s.getEffectOrder() != null ? s.getEffectOrder().getName() : "Orden";
            return name + ": hasta la UT " + s.getEffectUntilTurn();
        }
        String base = switch (statusKind(s)) {
            case "position" -> "En posición";
            case "mission" -> "En misión";
            case "returning" -> "Volviendo";
            case "fallback" -> "Replegándose";
            case "retreat" -> "En retirada";
            case "cancelled" -> "Misión cancelada";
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
            case OUTBOUND -> "en camino, llega en la UT " + s.getArrivesAtTurn();
            case ON_STATION -> "en destino hasta la UT " + (s.getReturnAtTurn() != null ? s.getReturnAtTurn() - 1 : s.getArrivesAtTurn());
            case RETURNING -> (s.getMissionOrder() == null ? "" : "de vuelta, ") + "llega en la UT " + s.getArrivesAtTurn();
            case CANCELLED -> "vuelve a su origen, llega en la UT " + s.getArrivesAtTurn();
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
