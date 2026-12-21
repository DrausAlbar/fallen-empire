package com.microgames.fallenempire.battle.services;

import com.microgames.fallenempire.battle.mechanics.movement.Movement;
import com.microgames.fallenempire.battle.mechanics.propulsion.Afterburners;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.microgames.fallenempire.battle.rules.BattleRules;
import com.microgames.fallenempire.battle.objective.ObjectiveTexts;
import com.microgames.fallenempire.battle.report.BattleTurnLogData;
import com.microgames.fallenempire.battle.combat.Ammo;
import com.microgames.fallenempire.battle.combat.CombatCatalog;
import com.microgames.fallenempire.battle.config.ShipValue;
import com.microgames.fallenempire.battle.report.ReportStack;
import com.microgames.fallenempire.battle.report.RoundReport;
import com.microgames.fallenempire.battle.report.RoundReportBuilder;
import com.microgames.fallenempire.battle.report.RoundReportJson;
import com.microgames.fallenempire.battle.report.TickInput;
import com.microgames.fallenempire.battle.combat.CombatEngine;
import com.microgames.fallenempire.battle.combat.CombatState;
import com.microgames.fallenempire.battle.combat.StatResolver;
import com.microgames.fallenempire.battle.combat.TurnReport;
import com.microgames.fallenempire.battle.entities.Battle;
import com.microgames.fallenempire.battle.entities.BattleAcquisition;
import com.microgames.fallenempire.battle.entities.BattleCooldown;
import com.microgames.fallenempire.battle.entities.BattleOrder;
import com.microgames.fallenempire.battle.entities.BattleSide;
import com.microgames.fallenempire.battle.entities.ShipClassWeapon;
import com.microgames.fallenempire.battle.rules.GroupNames;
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
import com.microgames.fallenempire.battle.entities.ModifierStat;
import com.microgames.fallenempire.battle.entities.OrderBehavior;
import com.microgames.fallenempire.battle.entities.OrderType;
import com.microgames.fallenempire.battle.entities.SideRole;
import com.microgames.fallenempire.battle.maneuvers.ManeuverEvent;
import com.microgames.fallenempire.battle.maneuvers.OrderExecutionService;
import com.microgames.fallenempire.battle.maneuvers.OrderExecutionService.Assignment;
import com.microgames.fallenempire.battle.rules.ZoneGeometry;
import com.microgames.fallenempire.battle.orders.KnownContacts;
import com.microgames.fallenempire.battle.orders.OrderContext;
import com.microgames.fallenempire.battle.orders.OrderResolver;
import com.microgames.fallenempire.battle.orders.ResolvedOrder;
import com.microgames.fallenempire.battle.repository.BattleAcquisitionRepository;
import com.microgames.fallenempire.battle.repository.BattleActiveModifierRepository;
import com.microgames.fallenempire.battle.repository.BattleCooldownRepository;
import com.microgames.fallenempire.battle.repository.BattleOrderRepository;
import com.microgames.fallenempire.battle.repository.BattleRepository;
import com.microgames.fallenempire.battle.repository.BattleSideRepository;
import com.microgames.fallenempire.battle.repository.BattleStackRepository;
import com.microgames.fallenempire.battle.repository.BattleTurnLogRepository;
import com.microgames.fallenempire.battle.repository.BattleVisibilityRepository;
import com.microgames.fallenempire.battle.repository.BattleZoneRepository;
import com.microgames.fallenempire.battle.repository.OrderTypeRepository;
import com.microgames.fallenempire.battle.repository.ShipClassWeaponRepository;
import com.microgames.fallenempire.util.SimpleJson;

/**
 * Resuelve los turnos de batalla que ya tocan. Lo llama GameTickProcessor, que ya tiene la partida bloqueada,
 * así que dos ticks nunca resuelven la misma batalla a la vez.
 *
 * Un turno, en este orden:
 *   1. órdenes efectivas de cada grupo (pedida -> predeterminada -> azar válido -> HOLD)
 *   2. refuerzos  3. divisiones y misiones nuevas
 *   4. combate (visibilidad, adquisición, disparo, daño, recursos, fin)
 *   5. guardar cambios y borrar grupos destruidos
 *   6. avanzar misiones (llegadas, vueltas, cooldowns) y caducar modificadores
 *   7. avanzar el reloj de la batalla y guardar el informe (JSON completo + resumen de texto por bando)
 */
@Service
public class BattleTurnService {

    private static final int MAX_CATCH_UP_TURNS = 50;   // tope por tick si el servidor estuvo parado
    private static final String HOLD_CODE = "HOLD";

    private final BattleRepository battles;
    private final BattleSideRepository sides;
    private final BattleStackRepository stacks;
    private final BattleOrderRepository orders;
    private final BattleCooldownRepository cooldowns;
    private final BattleVisibilityRepository visibilities;
    private final BattleAcquisitionRepository acquisitions;
    private final BattleActiveModifierRepository modifiers;
    private final BattleTurnLogRepository logs;
    private final BattleZoneRepository zones;
    private final ShipClassWeaponRepository loadouts;
    private final OrderTypeRepository orderTypes;
    private final OrderResolver resolver;
    private final OrderExecutionService execution;
    private final CombatEngine engine;
    private final BattleStrategyService strategies;
    private final BattleContactRepository contacts;
    private final BattleTacticService tactics;
    private final BattleGhostRepository ghosts;

    public BattleTurnService(BattleRepository battles, BattleSideRepository sides, BattleStackRepository stacks,
                             BattleOrderRepository orders, BattleCooldownRepository cooldowns,
                             BattleVisibilityRepository visibilities, BattleAcquisitionRepository acquisitions,
                             BattleActiveModifierRepository modifiers, BattleTurnLogRepository logs,
                             BattleZoneRepository zones, ShipClassWeaponRepository loadouts,
                             OrderTypeRepository orderTypes,
                             OrderResolver resolver, OrderExecutionService execution, CombatEngine engine,
                             BattleStrategyService strategies, BattleContactRepository contacts,
                             BattleTacticService tactics, BattleGhostRepository ghosts) {
        this.tactics = tactics;
        this.ghosts = ghosts;
        this.strategies = strategies;
        this.contacts = contacts;
        this.battles = battles;
        this.sides = sides;
        this.stacks = stacks;
        this.orders = orders;
        this.cooldowns = cooldowns;
        this.visibilities = visibilities;
        this.acquisitions = acquisitions;
        this.modifiers = modifiers;
        this.logs = logs;
        this.zones = zones;
        this.loadouts = loadouts;
        this.orderTypes = orderTypes;
        this.resolver = resolver;
        this.execution = execution;
        this.engine = engine;
    }

    /** Resuelve todos los turnos vencidos de las batallas activas de una partida. */
    @Transactional
    public void resolveDueTurns(Long gameId, long gameSeconds) {
        for (Battle battle : battles.findByGameIdAndStatus(gameId, BattleStatus.ACTIVE)) {
            if (BattleService.waitingStart(sides.findByBattleId(battle.getId()))) {
                continue;   // pantalla previa: aún falta que alguien pulse "Empezar"
            }
            int resolved = 0;
            while (battle.getStatus() == BattleStatus.ACTIVE
                    && gameSeconds >= battle.getNextTurnAtGameSeconds()
                    && resolved < MAX_CATCH_UP_TURNS) {
                resolveTurn(battle);
                resolved++;
            }
        }
    }

    private void resolveTurn(Battle battle) {
        Long battleId = battle.getId();
        int turn = battle.getTurnNumber() + 1;
        long turnGameSeconds = battle.getNextTurnAtGameSeconds();
        // Mismo estado + misma semilla = mismo resultado; un único generador para órdenes y combate.
        Random rng = new Random(battle.getSeed() * 1_000_003L + turn);

        List<BattleSide> battleSides = sides.findByBattleId(battleId).stream()
                .sorted(Comparator.comparing(BattleSide::getId)).toList();
        List<BattleZone> zoneList = zones.findAllByOrderByAxisIndex();

        // 0. Estrategias: al empezar cada ciclo se aplica la elegida (o se mantiene la actual).
        if (battle.getStrategyEveryTurns() != BattleRules.TICKS_PER_PHASE) {
            battle.setStrategyEveryTurns(BattleRules.TICKS_PER_PHASE);   // la estrategia se elige por fase
        }
        if (BattleRules.STRATEGIES_ENABLED) {
            strategies.startCycles(battleSides, turn, battle.getStrategyEveryTurns());
        }

        // Velocidad de cada grupo con sus modificadores (estrategias): la usan los viajes de las órdenes.
        // Tácticas: se activan las que ya tocan (y la de por defecto en los grupos sin ninguna).
        List<BattleStack> beforeOrders = stacks.findBySideBattleId(battleId);
        tactics.activateDue(beforeOrders, turn);
        StatResolver speedStats = new StatResolver(
                tactics.withTactics(modifiers.findBySideBattleId(battleId), beforeOrders), turn);
        for (BattleStack s : beforeOrders) {
            s.setSpeedFactor(speedStats.apply(ModifierStat.SPEED, s, 1.0));
        }

        // 1-3. Órdenes
        List<BattleTurnLogData.OrderLine> orderLines = new ArrayList<>();
        List<Assignment> assignments = resolveOrders(battleId, battleSides, beforeOrders,
                turn, rng, orderLines);
        ZoneGeometry geometry = ZoneGeometry.STANDARD;
        List<ManeuverEvent> maneuvers = new ArrayList<>();
        maneuvers.addAll(execution.applyReinforcements(assignments));
        maneuvers.addAll(execution.applyOrders(assignments, turn, geometry));

        // Las divisiones y refuerzos cambiaron los grupos: se vuelven a leer.
        List<BattleStack> liveStacks = stacks.findBySideBattleId(battleId);

        // Datos mínimos de los grupos para redactar el resumen (se toman antes de borrar los destruidos).
        // Naves de cada grupo antes del combate (para el resumen: las que le quedan).
        Map<Long, Integer> shipsBefore = new HashMap<>();
        for (BattleStack s : liveStacks) {
            shipsBefore.put(s.getId(), s.getShipCount());
        }

        // 4. Combate
        CombatCatalog catalog = new CombatCatalog(loadouts.findAll());
        CombatState state = new CombatState(turn, battle.getStrategyEveryTurns(), battleSides, liveStacks,
                visibilities.findByObserverSideBattleId(battleId),
                acquisitions.findByAttackerStackSideBattleId(battleId),
                tactics.withTactics(modifiers.findBySideBattleId(battleId), liveStacks), battle.getObjective());
        TurnReport report = engine.resolve(state, catalog, rng);
        Map<String, Integer> aliases = recordContacts(battleId, state, turn);

        // Datos de cada grupo para el informe que cambian después del combate: lo que sabe de él el enemigo al terminar
        // el combate, el indicativo con el que lo ve y la misión que llevaba al empezar el UT.
        Map<Long, Double> infoSeenByEnemy = new HashMap<>();
        for (BattleVisibility v : state.visibilities()) {
            infoSeenByEnemy.put(v.getTargetStack().getId(), v.getIntel());
        }
        Map<Long, String> callsigns = new HashMap<>();
        for (BattleStack s : liveStacks) {
            long observerSideId = battleSides.stream().filter(sd -> !sd.getId().equals(s.getSide().getId()))
                    .findFirst().map(BattleSide::getId).orElse(0L);
            callsigns.put(s.getId(), GroupNames.enemy(battle.getSeed(), observerSideId, s.getId(),
                    aliases.getOrDefault(contactKey(observerSideId, s.getId()), 0)));
        }
        Map<Long, String> missionNames = new HashMap<>();
        for (BattleStack s : beforeOrders) {
            if (s.getMissionOrder() != null) {
                missionNames.put(s.getId(), s.getMissionOrder().getName());
            }
        }
        for (BattleStack s : liveStacks) {
            if (s.getMissionOrder() != null) {
                missionNames.putIfAbsent(s.getId(), s.getMissionOrder().getName());
            }
        }
        List<ShipClassWeapon> allLoadouts = loadouts.findAll();

        // 5. Guardar y limpiar
        Set<Long> deadIds = persistCombat(state);

        // 6. Misiones fracasadas (reconocimientos atacados): se repliegan. Después, avanzar misiones (los destruidos ya no cuentan)
        //    y caducar modificadores.
        List<BattleStack> survivors = liveStacks.stream().filter(s -> !deadIds.contains(s.getId())).toList();
        Set<Long> failedIds = new HashSet<>(report.failedMissionStackIds());
        maneuvers.addAll(execution.failMissions(
                survivors.stream().filter(s -> failedIds.contains(s.getId())).toList(), turn, geometry));
        // Misiones canceladas al detectarlas (reconocimiento): vuelven a su origen.
        Set<Long> cancelledIds = new HashSet<>(report.cancelledMissionStackIds());
        maneuvers.addAll(execution.cancelMissions(
                survivors.stream().filter(s -> cancelledIds.contains(s.getId())).toList(), turn, geometry));
        // Reconocimientos detectados en la vuelta: no fracasan, encienden los postquemadores.
        Set<Long> afterburnerIds = new HashSet<>(report.afterburnerReturnStackIds());
        survivors.stream().filter(s -> afterburnerIds.contains(s.getId()))
                .forEach(s -> Afterburners.igniteAfterburners(s, turn, geometry));
        // Bombardeos detectados en la ida: marcha 100 y combaten (salvo el torpedo).
        Set<Long> detectedIds = new HashSet<>(report.detectedMissionStackIds());
        maneuvers.addAll(execution.detectMissions(
                survivors.stream().filter(s -> detectedIds.contains(s.getId())).toList(), turn, geometry));
        // Bombardeos que atacaban: cumplidos si lanzaron el torpedo a su objetivo (antes de emprender la vuelta).
        maneuvers.addAll(execution.strikeResults(survivors, new HashSet<>(report.struckMissionStackIds())));
        // Combustible del tick con los postquemadores encendidos; al acabarse, siguen a su velocidad normal.
        survivors.forEach(s -> Afterburners.burnFuel(s, turn, geometry));
        maneuvers.addAll(execution.advanceMissions(survivors, turn + 1, geometry));
        modifiers.deleteBySideBattleIdAndExpiresAtTurnLessThan(battleId, turn + 1);

        // 7. Reloj de la batalla e informe
        battle.setTurnNumber(turn);
        battle.setNextTurnAtGameSeconds(turnGameSeconds + battle.getTurnDurationSeconds());
        if (report.finished()) {
            battle.setStatus(BattleStatus.FINISHED);
            battle.setEndReason(report.endReason());
            battle.setWinnerRole(report.winner());
        }
        battles.save(battle);

        BattleTurnLogData data = new BattleTurnLogData(turn, turnGameSeconds, orderLines, maneuvers, report);
        Map<String, String> orderNames = new HashMap<>();
        for (OrderType t : orderTypes.findAll()) {
            orderNames.put(t.getCode(), t.getName());
        }
        Map<String, String> weaponNames = new HashMap<>();
        Set<String> missileCodes = new HashSet<>();
        for (ShipClassWeapon w : allLoadouts) {
            weaponNames.put(w.getWeapon().getCode(), w.getWeapon().getName());
            if (w.getWeapon().isInterceptable()) {
                missileCodes.add(w.getWeapon().getCode());
            }
        }

        // El informe es por ronda: cada tick se suma al de su ronda (turnNumber del registro = número de ronda). En el
        // primer tick de una ronda se parte de lo que dejó la anterior (pérdidas de la batalla y avisos vigentes).
        int round = BattleRules.roundOfTick(turn);
        TickInput tick = new TickInput(turn, round,
                reportStacks(liveStacks, shipsBefore, infoSeenByEnemy, callsigns, missionNames, allLoadouts),
                orderLines, maneuvers, report, orderNames, weaponNames, missileCodes);
        BattleTurnLog row = logs.findByBattleIdAndTurnNumber(battle.getId(), round).orElse(null);
        BattleTurnLog previousRow = row != null ? null
                : logs.findByBattleIdAndTurnNumber(battle.getId(), round - 1).orElse(null);
        if (row == null) {
            row = new BattleTurnLog();
            row.setBattle(battle);
            row.setTurnNumber(round);
        }
        for (SideRole role : SideRole.values()) {
            RoundReport current = RoundReportJson.read(row.summaryFor(role));
            RoundReport previous = previousRow == null ? null : RoundReportJson.read(previousRow.summaryFor(role));
            RoundReport next = RoundReportBuilder.add(current,
                    previous == null ? RoundReport.Carry.EMPTY : previous.carry(), tick, role,
                    ObjectiveTexts.zoneName(battle.getObjective(), zoneList, role));
            if (role == SideRole.ATTACKER) {
                row.setSummaryAttacker(RoundReportJson.write(next));
            } else {
                row.setSummaryDefender(RoundReportJson.write(next));
            }
        }
        row.setGameSeconds(turnGameSeconds);
        row.setSummary(SimpleJson.toJson(data));   // datos en bruto: los del último tick de la ronda
        logs.save(row);
    }

    /**
     * Lo que el informe necesita de cada grupo al terminar el UT (los destruidos siguen en memoria con 0 naves): naves
     * antes y después, lo que sabe de él el enemigo, casco, combustible y armas con la reserva vacía o sin munición.
     */
    private static Map<Long, ReportStack> reportStacks(List<BattleStack> liveStacks, Map<Long, Integer> shipsBefore,
                                                       Map<Long, Double> infoSeenByEnemy, Map<Long, String> callsigns,
                                                       Map<Long, String> missionNames,
                                                       List<ShipClassWeapon> allLoadouts) {
        Map<Long, List<ShipClassWeapon>> loadoutByClass = new HashMap<>();
        for (ShipClassWeapon w : allLoadouts) {
            loadoutByClass.computeIfAbsent(w.getShipClass().getId(), k -> new ArrayList<>()).add(w);
        }
        Map<Long, ReportStack> result = new HashMap<>();
        for (BattleStack s : liveStacks) {
            int ships = Math.max(0, s.getShipCount());
            double maxHull = (double) ships * s.getShipClass().getHull();
            List<String> reserveEmpty = new ArrayList<>();
            List<String> dry = new ArrayList<>();
            for (ShipClassWeapon w : loadoutByClass.getOrDefault(s.getShipClass().getId(), List.of())) {
                int n = w.getSlot();
                if (Ammo.dry(s, n)) {
                    dry.add(w.getWeapon().getCode());
                } else if (w.getWeapon().getAmmoCapacity() > 0 && Ammo.reserve(s, n) >= 0
                        && Ammo.reserve(s, n) <= 1e-9) {
                    reserveEmpty.add(w.getWeapon().getCode());
                }
            }
            result.put(s.getId(), new ReportStack(s.getId(), s.getSide().getSideRole(), s.getShipClass().getName(),
                    GroupNames.own(s), callsigns.get(s.getId()), shipsBefore.getOrDefault(s.getId(), ships), ships,
                    infoSeenByEnemy.getOrDefault(s.getId(), 0.0), missionNames.get(s.getId()),
                    ShipValue.of(s.getShipClass()), maxHull <= 0 ? 0 : Math.min(1, s.getHullPool() / maxHull),
                    s.getFuel(), reserveEmpty, dry));
        }
        return result;
    }

    // ---------- Órdenes ----------

    private List<Assignment> resolveOrders(Long battleId, List<BattleSide> battleSides, List<BattleStack> allStacks,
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

    // ---------- Persistencia del combate ----------

    /**
     * Herencia de información: cada bando apunta lo que sabe ahora de cada grupo enemigo que no es furtivo
     * (ContactMemory). Si un grupo reaparece tras ser furtivo, su último contacto pasa a fantasma y él sale con otro
     * indicativo y sin memoria. Los últimos datos caducados se borran y los fantasmas viejos también. Los grupos
     * destruidos dejan de tener contacto y fantasmas: su destrucción se ve. Devuelve el alias de cada contacto
     * ("bando observador:grupo") para los indicativos del registro.
     */
    private Map<String, Integer> recordContacts(Long battleId, CombatState state, int turn) {
        Set<Long> deadIds = new HashSet<>();
        state.destroyedStacks().forEach(s -> deadIds.add(s.getId()));
        Map<String, BattleContact> byKey = new HashMap<>();
        List<BattleContact> all = contacts.findByObserverSideBattleId(battleId);
        for (BattleContact c : all) {
            byKey.put(contactKey(c.getObserverSide().getId(), c.getTargetStackId()), c);
        }
        List<BattleContact> changed = new ArrayList<>();
        List<BattleGhost> newGhosts = new ArrayList<>();
        for (BattleVisibility v : state.visibilities()) {
            BattleStack target = v.getTargetStack();
            if (deadIds.contains(target.getId()) || !ContactMemory.visible(v.getIntel())) {
                continue;
            }
            String key = contactKey(v.getObserverSide().getId(), target.getId());
            BattleContact c = byKey.get(key);
            if (c == null) {
                c = new BattleContact();
                c.setObserverSide(v.getObserverSide());
                c.setTargetStackId(target.getId());
                byKey.put(key, c);
            } else if (ContactMemory.reappears(c, turn)) {
                if (ContactMemory.ghostAlive(c.getLastSeenTurn(), turn)) {
                    newGhosts.add(ContactMemory.toGhost(c));
                }
                ContactMemory.forget(c);
            }
            ContactMemory.record(c, target, v.getIntel(), Movement.zoneAt(target, turn), turn);
            changed.add(c);
        }
        for (BattleContact c : all) {
            if (ContactMemory.expire(c, turn) && !changed.contains(c)) {
                changed.add(c);
            }
        }
        contacts.saveAll(changed);
        if (!deadIds.isEmpty()) {
            contacts.deleteAll(all.stream().filter(c -> deadIds.contains(c.getTargetStackId())).toList());
        }
        updateGhosts(battleId, newGhosts, deadIds, turn);
        Map<String, Integer> aliases = new HashMap<>();
        byKey.forEach((key, c) -> aliases.put(key, c.getAlias()));
        return aliases;
    }

    /** Guarda los fantasmas nuevos y borra los que ya no salen en el mapa o cuyo grupo ha sido destruido. */
    private void updateGhosts(Long battleId, List<BattleGhost> newGhosts, Set<Long> deadIds, int turn) {
        List<BattleGhost> gone = ghosts.findByObserverSideBattleId(battleId).stream()
                .filter(g -> deadIds.contains(g.getTargetStackId()) || !ContactMemory.ghostAlive(g.getLastSeenTurn(), turn))
                .toList();
        ghosts.deleteAll(gone);
        ghosts.saveAll(newGhosts.stream().filter(g -> !deadIds.contains(g.getTargetStackId())).toList());
    }

    private static String contactKey(Long observerSideId, Long targetStackId) {
        return observerSideId + ":" + targetStackId;
    }

    /** Guarda filas nuevas, borra lo que cuelga de los grupos destruidos y elimina los grupos. Devuelve sus ids. */
    private Set<Long> persistCombat(CombatState state) {
        Set<Long> deadIds = new HashSet<>();
        for (BattleStack s : state.destroyedStacks()) {
            deadIds.add(s.getId());
        }

        if (!deadIds.isEmpty()) {
            List<BattleVisibility> deadVisibility = state.visibilities().stream()
                    .filter(v -> deadIds.contains(v.getTargetStack().getId())).toList();
            visibilities.deleteAll(deadVisibility.stream().filter(v -> v.getId() != null).toList());
            state.visibilities().removeAll(deadVisibility);

            List<BattleAcquisition> deadAcquisition = state.acquisitions().stream()
                    .filter(a -> deadIds.contains(a.getAttackerStack().getId())
                            || deadIds.contains(a.getTargetStack().getId())).toList();
            acquisitions.deleteAll(deadAcquisition.stream().filter(a -> a.getId() != null).toList());
            state.acquisitions().removeAll(deadAcquisition);

            cooldowns.deleteAll(cooldowns.findByStackIdIn(deadIds));
        }

        // blancos que han dejado de seguir los canales: su fijación se pierde
        acquisitions.deleteAll(state.droppedAcquisitions().stream().filter(a -> a.getId() != null).toList());
        visibilities.saveAll(state.visibilities());
        acquisitions.saveAll(state.acquisitions());
        stacks.deleteAll(state.destroyedStacks());
        return deadIds;
    }
}
