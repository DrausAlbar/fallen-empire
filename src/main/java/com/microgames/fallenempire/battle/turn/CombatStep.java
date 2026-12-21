package com.microgames.fallenempire.battle.turn;

import java.util.Map;

import org.springframework.stereotype.Component;

import com.microgames.fallenempire.battle.combat.CombatCatalog;
import com.microgames.fallenempire.battle.combat.CombatEngine;
import com.microgames.fallenempire.battle.combat.CombatState;
import com.microgames.fallenempire.battle.report.RoundReportWriter;
import com.microgames.fallenempire.battle.repository.BattleAcquisitionRepository;
import com.microgames.fallenempire.battle.repository.BattleActiveModifierRepository;
import com.microgames.fallenempire.battle.repository.BattleVisibilityRepository;
import com.microgames.fallenempire.battle.repository.ShipClassWeaponRepository;
import com.microgames.fallenempire.battle.services.BattleTacticService;

/**
 * Combate (CombatEngine, puro) sobre el estado leído de la BD; después apunta lo que cada bando sabe de cada grupo
 * enemigo (contactos y fantasmas) y toma lo que el informe necesita antes de guardar el combate (la visibilidad de los
 * destruidos se borra al guardar).
 */
@Component
public class CombatStep implements TurnStep {

    private final ShipClassWeaponRepository loadouts;
    private final BattleVisibilityRepository visibilities;
    private final BattleAcquisitionRepository acquisitions;
    private final BattleActiveModifierRepository modifiers;
    private final BattleTacticService tactics;
    private final CombatEngine engine;
    private final CombatPersistence combatPersistence;

    public CombatStep(ShipClassWeaponRepository loadouts, BattleVisibilityRepository visibilities,
                      BattleAcquisitionRepository acquisitions, BattleActiveModifierRepository modifiers,
                      BattleTacticService tactics, CombatEngine engine, CombatPersistence combatPersistence) {
        this.loadouts = loadouts;
        this.visibilities = visibilities;
        this.acquisitions = acquisitions;
        this.modifiers = modifiers;
        this.tactics = tactics;
        this.engine = engine;
        this.combatPersistence = combatPersistence;
    }

    @Override
    public void run(TurnContext ctx) {
        CombatCatalog catalog = new CombatCatalog(loadouts.findAll());
        ctx.state = new CombatState(ctx.turn, ctx.battle.getStrategyEveryTurns(), ctx.battleSides, ctx.liveStacks,
                visibilities.findByObserverSideBattleId(ctx.battleId),
                acquisitions.findByAttackerStackSideBattleId(ctx.battleId),
                tactics.withTactics(modifiers.findBySideBattleId(ctx.battleId), ctx.liveStacks),
                ctx.battle.getObjective());
        ctx.report = engine.resolve(ctx.state, catalog, ctx.rng);
        Map<String, Integer> aliases = combatPersistence.recordContacts(ctx.battleId, ctx.state, ctx.turn);
        ctx.snapshot = RoundReportWriter.snapshot(ctx.battle.getSeed(), ctx.battleSides, ctx.beforeOrders,
                ctx.liveStacks, ctx.shipsBefore, ctx.state, aliases);
        ctx.allLoadouts = loadouts.findAll();
    }
}
