package com.microgames.fallenempire.battle.services;

import com.microgames.fallenempire.battle.mechanics.propulsion.Afterburners;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.microgames.fallenempire.battle.rules.BattleRules;
import com.microgames.fallenempire.battle.report.BattleTurnLogData;
import com.microgames.fallenempire.battle.combat.CombatCatalog;
import com.microgames.fallenempire.battle.report.RoundReportWriter;
import com.microgames.fallenempire.battle.turn.CombatPersistence;
import com.microgames.fallenempire.battle.turn.OrderPhase;
import com.microgames.fallenempire.battle.combat.CombatEngine;
import com.microgames.fallenempire.battle.combat.CombatState;
import com.microgames.fallenempire.battle.combat.StatResolver;
import com.microgames.fallenempire.battle.combat.TurnReport;
import com.microgames.fallenempire.battle.entities.Battle;
import com.microgames.fallenempire.battle.entities.BattleSide;
import com.microgames.fallenempire.battle.entities.ShipClassWeapon;
import com.microgames.fallenempire.battle.entities.BattleStack;
import com.microgames.fallenempire.battle.entities.BattleStatus;
import com.microgames.fallenempire.battle.entities.BattleZone;
import com.microgames.fallenempire.battle.entities.ModifierStat;
import com.microgames.fallenempire.battle.maneuvers.ManeuverEvent;
import com.microgames.fallenempire.battle.maneuvers.OrderExecutionService;
import com.microgames.fallenempire.battle.maneuvers.OrderExecutionService.Assignment;
import com.microgames.fallenempire.battle.rules.ZoneGeometry;
import com.microgames.fallenempire.battle.repository.BattleAcquisitionRepository;
import com.microgames.fallenempire.battle.repository.BattleActiveModifierRepository;
import com.microgames.fallenempire.battle.repository.BattleRepository;
import com.microgames.fallenempire.battle.repository.BattleSideRepository;
import com.microgames.fallenempire.battle.repository.BattleStackRepository;
import com.microgames.fallenempire.battle.repository.BattleVisibilityRepository;
import com.microgames.fallenempire.battle.repository.BattleZoneRepository;
import com.microgames.fallenempire.battle.repository.ShipClassWeaponRepository;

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

    private final BattleRepository battles;
    private final BattleSideRepository sides;
    private final BattleStackRepository stacks;
    private final BattleVisibilityRepository visibilities;
    private final BattleAcquisitionRepository acquisitions;
    private final BattleActiveModifierRepository modifiers;
    private final BattleZoneRepository zones;
    private final ShipClassWeaponRepository loadouts;
    private final BattleStrategyService strategies;
    private final BattleTacticService tactics;
    private final OrderPhase orderPhase;
    private final OrderExecutionService execution;
    private final CombatEngine engine;
    private final CombatPersistence combatPersistence;
    private final RoundReportWriter reportWriter;

    public BattleTurnService(BattleRepository battles, BattleSideRepository sides, BattleStackRepository stacks,
                             BattleVisibilityRepository visibilities, BattleAcquisitionRepository acquisitions,
                             BattleActiveModifierRepository modifiers, BattleZoneRepository zones,
                             ShipClassWeaponRepository loadouts, BattleStrategyService strategies,
                             BattleTacticService tactics, OrderPhase orderPhase, OrderExecutionService execution,
                             CombatEngine engine, CombatPersistence combatPersistence,
                             RoundReportWriter reportWriter) {
        this.battles = battles;
        this.sides = sides;
        this.stacks = stacks;
        this.visibilities = visibilities;
        this.acquisitions = acquisitions;
        this.modifiers = modifiers;
        this.zones = zones;
        this.loadouts = loadouts;
        this.strategies = strategies;
        this.tactics = tactics;
        this.orderPhase = orderPhase;
        this.execution = execution;
        this.engine = engine;
        this.combatPersistence = combatPersistence;
        this.reportWriter = reportWriter;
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
        List<Assignment> assignments = orderPhase.resolve(battleId, battleSides, beforeOrders,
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
        Map<String, Integer> aliases = combatPersistence.recordContacts(battleId, state, turn);
        // Lo que el informe necesita de los grupos y cambia al guardar el combate (visibilidad de los destruidos).
        RoundReportWriter.Snapshot snapshot = RoundReportWriter.snapshot(battle.getSeed(), battleSides, beforeOrders,
                liveStacks, shipsBefore, state, aliases);
        List<ShipClassWeapon> allLoadouts = loadouts.findAll();

        // 5. Guardar y limpiar
        Set<Long> deadIds = combatPersistence.persist(state);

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

        reportWriter.write(battle, turn, turnGameSeconds, zoneList, snapshot, liveStacks, allLoadouts, orderLines,
                maneuvers, report);
    }
}
