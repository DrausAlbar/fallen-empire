package com.microgames.fallenempire.battle.services;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.microgames.fallenempire.battle.combat.InfoFormulas;
import com.microgames.fallenempire.battle.dto.BattleView;
import com.microgames.fallenempire.battle.entities.Battle;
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
import com.microgames.fallenempire.battle.entities.ShipClassWeapon;
import com.microgames.fallenempire.battle.entities.SideRole;
import com.microgames.fallenempire.battle.entities.StackStatus;
import com.microgames.fallenempire.battle.maneuvers.StackManeuvers;
import com.microgames.fallenempire.battle.maneuvers.ZoneGeometry;
import com.microgames.fallenempire.battle.orders.OrderContext;
import com.microgames.fallenempire.battle.orders.OrderRejection;
import com.microgames.fallenempire.battle.orders.OrderValidator;
import com.microgames.fallenempire.battle.repository.BattleOrderRepository;
import com.microgames.fallenempire.battle.repository.BattleSideRepository;
import com.microgames.fallenempire.battle.repository.BattleStackRepository;
import com.microgames.fallenempire.battle.repository.BattleTurnLogRepository;
import com.microgames.fallenempire.battle.repository.BattleVisibilityRepository;
import com.microgames.fallenempire.battle.repository.BattleZoneRepository;
import com.microgames.fallenempire.battle.repository.OrderTypeRepository;
import com.microgames.fallenempire.battle.repository.ShipClassWeaponRepository;
import com.microgames.fallenempire.battle.rules.BattleRules;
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

    public BattleViewService(GameRepository games, BattleSideRepository sides, BattleStackRepository stacks,
                             BattleOrderRepository orders, BattleVisibilityRepository visibilities,
                             BattleZoneRepository zones, OrderTypeRepository orderTypes,
                             BattleTurnLogRepository logs, BattleOrderService orderService,
                             OrderValidator validator, ShipClassWeaponRepository loadouts) {
        this.loadouts = loadouts;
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

    /** Vacío si el usuario no tiene ninguna batalla en la partida. */
    @Transactional(readOnly = true)
    public Optional<BattleView> getView(Long gameId, Long userId, boolean staff) {
        Optional<BattleSide> found = sides.findFirstByBattleGameIdAndUserIdOrderByBattleIdDesc(gameId, userId);
        if (found.isEmpty()) {
            return Optional.empty();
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
        List<BattleStack> enemyStacks = all.stream()
                .filter(s -> s.getSide().getId().equals(enemySide.getId()))
                .sorted(Comparator.comparing(BattleStack::getId)).toList();

        int turn = battle.getTurnNumber() + 1;
        boolean active = battle.getStatus() == BattleStatus.ACTIVE;
        long deadline = orderService.secondsToDeadline(game, battle, Instant.now());
        boolean ordersOpen = active && deadline > 0;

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

        List<BattleZone> zoneList = zones.findAllByOrderByAxisIndex();
        Map<Integer, String> zoneNames = new HashMap<>();
        for (BattleZone z : zoneList) {
            zoneNames.put(z.getAxisIndex(), z.getName());
        }

        // ---------- Grupos propios con sus órdenes ----------
        List<OrderType> types = ordersOpen
                ? orderTypes.findAll().stream().filter(OrderType::isPlayerSelectable)
                        .sorted(Comparator.comparing(OrderType::getId)).toList()
                : List.of();
        OrderContext ctx = ordersOpen ? orderService.buildContext(turn, ownSide, ownStacks, given.values()) : null;
        ZoneGeometry geometry = new ZoneGeometry(zoneList);

        // Objetivos de incursión: grupos enemigos con la posición fijada (nivel ≥ 1), descritos según lo que se sabe.
        List<BattleStack> strikeCandidates = ordersOpen
                ? enemyStacks.stream().filter(e -> ctx.enemyLevel(e.getId()) >= 1).toList()
                : List.of();
        List<BattleView.TargetOption> strikeTargets = new ArrayList<>();
        for (BattleStack e : strikeCandidates) {
            BattleView.UnitCard card = enemyCard(e, infoByStack.getOrDefault(e.getId(), 0.0),
                    InfoFormulas.stableOffset(battle.getSeed(), ownSide.getId(), e.getId()));
            String zone = shortName(zoneNames.getOrDefault(e.getZoneIndex(), "Zona " + e.getZoneIndex()));
            String label = card.title() + " en " + zone + (card.detail() != null ? " (" + card.detail() + ")" : "");
            strikeTargets.add(new BattleView.TargetOption(e.getId(), label, "ENEMY"));
        }

        // Refuerzos pedidos este turno: grupo que recibe -> grupo que se une. Los dos quedan ocupados.
        Map<Long, Long> reinforcedBy = new HashMap<>();
        for (BattleOrder o : given.values()) {
            if (o.getOrderType().getBehavior() == OrderBehavior.REINFORCE && o.getTargetStack() != null) {
                reinforcedBy.put(o.getTargetStack().getId(), o.getStack().getId());
            }
        }
        List<BattleView.StackView> stackViews = new ArrayList<>();
        for (BattleStack s : ownStacks) {
            BattleOrder g = given.get(s.getId());
            List<BattleStack> candidates = ordersOpen ? reinforceCandidates(s, ownStacks, ctx) : List.of();
            List<BattleView.OrderOption> options = ordersOpen
                    && !reinforcedBy.containsKey(s.getId())
                    ? optionsFor(s, g, types, ctx, candidates, strikeCandidates, geometry, zoneNames)
                    : List.of();
            List<BattleView.TargetOption> targets = new ArrayList<>();
            for (BattleStack c : candidates) {
                targets.add(new BattleView.TargetOption(c.getId(),
                        "Grupo #" + c.getId() + " (" + c.getShipCount() + " naves)", "ALLY"));
            }
            targets.addAll(strikeTargets);
            if (ordersOpen) {
                targets.addAll(retreatTargets(s, turn, geometry, zoneNames));
            }
            stackViews.add(new BattleView.StackView(
                    s.getId(),
                    s.getShipClass().getName(),
                    zoneNames.getOrDefault(s.getZoneIndex(), "Zona " + s.getZoneIndex()),
                    s.getShipCount(),
                    hullPercent(s),
                    shieldPercent(s),
                    statusLabel(s),
                    statusKind(s),
                    missionLabel(s),
                    weaponsOf(s, turn),
                    givenOrderLabel(s, g, reinforcedBy, zoneNames),
                    options,
                    targets));
        }

        // ---------- Gráfico de zonas: rectángulos propios y contactos enemigos ----------
        List<BattleView.ZoneView> zoneViews = new ArrayList<>();
        for (BattleZone z : zoneList) {
            List<BattleView.UnitCard> ownCards = new ArrayList<>();
            for (BattleStack s : ownStacks) {
                if (s.getZoneIndex() == z.getAxisIndex()) {
                    ownCards.add(new BattleView.UnitCard(s.getId(), s.getShipClass().getName(), s.getShipCount(),
                            hullPercent(s), shieldPercent(s), statusLabel(s), missionLabel(s),
                            false, true, given.containsKey(s.getId()), -1, statusKind(s)));
                }
            }
            List<BattleView.UnitCard> enemyCards = new ArrayList<>();
            for (BattleStack e : enemyStacks) {
                Double info = infoByStack.get(e.getId());
                if (e.getZoneIndex() == z.getAxisIndex() && info != null && info > 0) {
                    enemyCards.add(enemyCard(e, info,
                            InfoFormulas.stableOffset(battle.getSeed(), ownSide.getId(), e.getId())));
                }
            }
            zoneViews.add(new BattleView.ZoneView(shortName(z.getName()), ownCards, enemyCards));
        }
        // El eje es absoluto: el defensor lo ve de su reserva a la enemiga, es decir, al revés.
        if (ownSide.getSideRole() == SideRole.DEFENDER) {
            Collections.reverse(zoneViews);
        }

        // ---------- Indicadores ----------
        int ownShips = ownStacks.stream().mapToInt(BattleStack::getShipCount).sum();
        int detectedGroups = 0;
        int detectedShips = 0;
        int undetected = 0;
        for (BattleStack e : enemyStacks) {
            if (InfoFormulas.level(infoByStack.getOrDefault(e.getId(), 0.0)) >= 1) {
                detectedGroups++;
                detectedShips += e.getShipCount();
            } else if (!infoByStack.containsKey(e.getId())) {
                undetected++;   // todavía sin calcular (antes del primer turno)
            }
        }

        String resultLabel = null;
        String endReasonLabel = null;
        if (!active) {
            if (battle.getWinnerRole() == null) {
                resultLabel = "Empate";
            } else {
                resultLabel = battle.getWinnerRole() == ownSide.getSideRole() ? "Victoria" : "Derrota";
            }
            endReasonLabel = battle.getEndReason() == null ? null : switch (battle.getEndReason()) {
                case GOAL_ACHIEVED -> "Objetivo cumplido";
                case MORALE -> "Moral agotada";
                case ANNIHILATION -> "Aniquilación";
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
            List<String> lines = text == null || text.isBlank()
                    ? List.of("Sin resumen disponible para este turno.")
                    : Arrays.asList(text.split("\n"));
            reports.add(new BattleView.ReportLine(l.getTurnNumber(), lines, staff ? l.getSummary() : null));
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
                game.getSpeedFactor(),
                new BattleView.SideStats((int) Math.round(ownSide.getMorale()), (int) Math.round(ownSide.getSupplies()),
                        ownSide.getCommandPoints(), ownShips),
                enemyIndicator(detectedGroups, detectedShips, ownShips),
                detectedGroups,
                undetected,
                zoneViews,
                stackViews,
                reports));
    }

    /**
     * Texto de la orden de este turno. Un refuerzo ocupa a los dos grupos: el que se une muestra a quién refuerza y el
     * que lo recibe, de quién (no admite otras órdenes).
     */
    private static String givenOrderLabel(BattleStack s, BattleOrder g, Map<Long, Long> reinforcedBy,
                                          Map<Integer, String> zoneNames) {
        Long reinforcer = reinforcedBy.get(s.getId());
        if (reinforcer != null) {
            return "Recibe refuerzos del grupo #" + reinforcer;
        }
        if (g == null) {
            return null;
        }
        String label = g.getOrderType().getName() + " (" + g.getCommitmentPercent() + " %)";
        if (g.getOrderType().getBehavior() == OrderBehavior.REINFORCE && g.getTargetStack() != null) {
            return label + " al grupo #" + g.getTargetStack().getId();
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

    /** Motivos por los que una orden no aparece en el menú: no la puede ejecutar ese grupo o desde esa zona. */
    private static final Set<OrderRejection> HIDDEN = EnumSet.of(OrderRejection.STACK_BUSY,
            OrderRejection.CLASS_NOT_ALLOWED, OrderRejection.ORIGIN_DEPTH, OrderRejection.INVALID_DESTINATION,
            OrderRejection.RETREAT_ZONE_INVALID, OrderRejection.NOT_SELECTABLE);

    /**
     * Menú de órdenes del grupo: solo las que esa clase puede ejecutar desde su zona. Las que no se pueden dar ahora
     * (enfriamiento, tope de grupos...) aparecen desactivadas con el motivo. Un grupo ocupado solo ve el repliegue,
     * si su misión aún se puede cancelar; replegándose o de vuelta, nada.
     */
    private List<BattleView.OrderOption> optionsFor(BattleStack stack, BattleOrder given, List<OrderType> types,
                                                    OrderContext ctx, List<BattleStack> candidates,
                                                    List<BattleStack> strikeCandidates, ZoneGeometry geometry,
                                                    Map<Integer, String> zoneNames) {
        // Una vez dada la orden solo se puede sustituir por el repliegue (y si ya es repliegue, no hay nada que hacer).
        if (given != null && given.getOrderType().getBehavior() == OrderBehavior.FALL_BACK) {
            return List.of();
        }
        boolean busy = stack.getStatus() != StackStatus.IN_POSITION;
        List<BattleView.OrderOption> result = new ArrayList<>();
        for (OrderType type : types) {
            boolean fallBack = type.getBehavior() == OrderBehavior.FALL_BACK;
            if ((given != null || busy) && !fallBack) {
                continue;
            }
            boolean reinforce = type.getBehavior() == OrderBehavior.REINFORCE;
            boolean strike = type.getBehavior() == OrderBehavior.STRIKE;
            String targetKind = reinforce ? "ALLY" : strike ? "ENEMY" : fallBack ? "ZONE" : null;
            boolean hold = type.getBehavior() == OrderBehavior.HOLD;
            List<Integer> percents = reinforce || busy || hold
                    ? List.of(100)
                    : Arrays.stream(BattleRules.COMMITMENT_OPTIONS)
                            .filter(p -> p <= type.getCommitmentPercent()).boxed().collect(Collectors.toList());
            if (percents.isEmpty()) {
                continue;
            }
            int percent = percents.get(percents.size() - 1);
            List<BattleStack> pool = reinforce ? candidates : strike ? strikeCandidates : List.of();
            BattleStack target = pool.isEmpty() ? null : pool.get(0);

            Optional<OrderRejection> rejection = validator.validate(stack, type, percent, target, ctx);
            if (rejection.isPresent() && (HIDDEN.contains(rejection.get()) || !reachable(stack, type))) {
                continue;
            }
            String hint = orderHint(stack, type, ctx.currentTurn(), geometry, zoneNames);
            if (rejection.isEmpty()) {
                result.add(new BattleView.OrderOption(type.getId(), type.getName(), true, null, hint, targetKind,
                        percents));
                continue;
            }
            String reason = rejection.get().getMessage();
            if (rejection.get() == OrderRejection.ON_COOLDOWN) {
                int left = ctx.availableFromTurn(stack.getId(), type.getId()) - ctx.currentTurn();
                reason = "En enfriamiento: disponible en " + left + (left == 1 ? " turno." : " turnos.");
            } else if (reinforce && target == null) {
                reason = "No hay otro grupo de la misma clase en esta zona, en posición y sin órdenes.";
            } else if (strike && target == null) {
                reason = "No hay ningún grupo enemigo con la posición fijada.";
            }
            result.add(new BattleView.OrderOption(type.getId(), type.getName(), false, reason, hint, targetKind,
                    percents));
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
            return StackManeuvers.canCancelMission(stack)
                    ? "Cancela la misión y se retira a la zona elegida. No se puede cancelar."
                    : "Se retira a la zona elegida, con más evasión y sin disparar. No se puede cancelar.";
        }
        if (type.getZoneOffset() == 0 || type.getBehavior() == OrderBehavior.STRIKE) {
            return null;
        }
        int destination = BattleRules.destinationZone(stack.getSide().getSideRole(), stack.getZoneIndex(),
                type.getZoneOffset());
        if (!BattleRules.isValidZone(destination)) {
            return null;
        }
        int travel = geometry.travelTurns(stack.getZoneIndex(), destination, stack.getShipClass().getSpeed());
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
            int travel = StackManeuvers.retreatTurns(stack, zone, turn, geometry);
            String label = shortName(zoneNames.getOrDefault(zone, "Zona " + zone)) + " · " + turnsLabel(travel);
            result.add(new BattleView.TargetOption((long) zone, label, "ZONE"));
        }
        return result;
    }

    private static String turnsLabel(int turns) {
        return turns + (turns == 1 ? " turno" : " turnos");
    }

    // ---------- Grupos enemigos según la información ----------

    /**
     * Suelo: solo tamaño. Posición: número aproximado. Identificado: clase y rango más estrecho.
     * Número exacto desde EXACT_COUNT_INFO y estado de casco y escudo desde FULL_INFO.
     */
    private static BattleView.UnitCard enemyCard(BattleStack e, double info, double offset) {
        int level = InfoFormulas.level(info);
        String size = e.getShipClass().getSize() == null ? "?" : e.getShipClass().getSize().getLabel();
        String title = level >= 2 ? e.getShipClass().getName() : "Grupo " + size;

        String shipsLabel = null;
        int[] range = InfoFormulas.countRange(e.getShipCount(), info, offset);
        if (range != null) {
            shipsLabel = range[0] == range[1]
                    ? range[0] + " naves"
                    : "≈ " + range[0] + "–" + range[1] + " naves";
        }
        String knowledge;
        if (info >= InfoFormulas.FULL_INFO) {
            knowledge = "Información completa";
        } else if (level >= 2) {
            knowledge = "Identificado";
        } else if (level == 1) {
            knowledge = "Posición fijada";
        } else {
            knowledge = "Solo contacto";
        }
        boolean full = info >= InfoFormulas.FULL_INFO;
        return new BattleView.UnitCard(null, title, 0,
                full ? hullPercent(e) : -1, full ? shieldPercent(e) : -1,
                knowledge, shipsLabel, true, level >= 2, false, (int) Math.round(info), null);
    }

    // ---------- Etiquetas ----------

    /** "Reserva (atacante)" -> "Reserva": en el gráfico las zonas se nombran por su posición, no por bando. */
    private static String shortName(String zoneName) {
        return zoneName.replaceAll("\\s*\\(.*\\)", "").trim();
    }

    /** Las dos armas del grupo y cuántos turnos le faltan a cada una para volver a disparar (0 = lista). */
    private List<BattleView.WeaponView> weaponsOf(BattleStack s, int turn) {
        List<BattleView.WeaponView> result = new ArrayList<>();
        for (ShipClassWeapon slot : loadouts.findByShipClassId(s.getShipClass().getId())) {
            int readyAt = slot.getSlot() == 1 ? s.getSlot1ReadyAtTurn() : s.getSlot2ReadyAtTurn();
            result.add(new BattleView.WeaponView(slot.getSlot(), slot.getWeapon().getName(), slot.getMounts(),
                    slot.getWeapon().getCooldownTurns(), Math.max(0, readyAt - turn)));
        }
        result.sort(Comparator.comparingInt(BattleView.WeaponView::slot));
        return result;
    }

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
     * volviendo (regreso normal de una misión) o replegándose (repliegue o retirada).
     */
    private static String statusKind(BattleStack s) {
        if (s.getStatus() == StackStatus.RETREATING) {
            return "retreat";
        }
        if (s.getMissionPhase() == MissionPhase.RETURNING) {
            return s.getMissionOrder() == null ? "retreat" : "returning";
        }
        return switch (s.getStatus()) {
            case IN_POSITION -> "position";
            case ON_MISSION -> "mission";
            default -> "transit";
        };
    }

    private static String statusLabel(BattleStack s) {
        return switch (statusKind(s)) {
            case "position" -> "En posición";
            case "mission" -> "En misión";
            case "returning" -> "Volviendo";
            case "retreat" -> s.getStatus() == StackStatus.RETREATING ? "Retirándose" : "Replegándose";
            default -> "En tránsito";
        };
    }

    private static String missionLabel(BattleStack s) {
        return switch (s.getMissionPhase()) {
            case NONE -> null;
            case OUTBOUND -> s.getMissionOrder() == null ? null
                    : s.getMissionOrder().getName() + " (en camino, llega en el turno " + s.getArrivesAtTurn() + ")";
            case ON_STATION -> s.getMissionOrder() == null ? null
                    : s.getMissionOrder().getName() + " (en destino)";
            case RETURNING -> s.getMissionOrder() == null
                    ? "Replegándose (llega en el turno " + s.getArrivesAtTurn() + ")"
                    : s.getMissionOrder().getName() + " (de vuelta, llega en el turno " + s.getArrivesAtTurn() + ")";
        };
    }

    /** Valoración genérica de lo detectado frente a la flota propia, sin cifras. */
    private static String enemyIndicator(int detectedGroups, int detectedShips, int ownShips) {
        if (detectedGroups == 0) {
            return "Sin contactos enemigos detectados.";
        }
        double ratio = ownShips <= 0 ? 99 : (double) detectedShips / ownShips;
        String text;
        if (ratio < 0.5) {
            text = "Lo detectado es claramente menor que tu flota";
        } else if (ratio < 0.9) {
            text = "Lo detectado es menor que tu flota";
        } else if (ratio <= 1.1) {
            text = "Fuerzas igualadas según lo detectado";
        } else if (ratio <= 2.0) {
            text = "Lo detectado supera a tu flota";
        } else {
            text = "Lo detectado supera claramente a tu flota";
        }
        return text + " (puede haber enemigos sin detectar).";
    }
}
