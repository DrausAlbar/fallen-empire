package com.microgames.fallenempire.battle.turn;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.springframework.stereotype.Component;

import com.microgames.fallenempire.battle.entities.BattleStack;
import com.microgames.fallenempire.battle.maneuvers.OrderExecutionService;
import com.microgames.fallenempire.battle.mechanics.propulsion.Afterburners;
import com.microgames.fallenempire.battle.repository.BattleActiveModifierRepository;

/**
 * Secuelas de las misiones tras el combate, sobre los supervivientes y en este orden: fracasadas (se retiran),
 * canceladas al detectarlas (vuelven a su origen), reconocimientos detectados en la vuelta (postquemadores), bombardeos
 * detectados en la ida, resultado del torpedo, combustible del tick, avance de las misiones y caducidad de los
 * modificadores.
 */
@Component
public class MissionAftermathStep implements TurnStep {

    private final OrderExecutionService execution;
    private final BattleActiveModifierRepository modifiers;

    public MissionAftermathStep(OrderExecutionService execution, BattleActiveModifierRepository modifiers) {
        this.execution = execution;
        this.modifiers = modifiers;
    }

    @Override
    public void run(TurnContext ctx) {
        int turn = ctx.turn;
        List<BattleStack> survivors = ctx.survivors;
        ctx.maneuvers.addAll(execution.failMissions(only(survivors, ctx.report.failedMissionStackIds()), turn,
                ctx.geometry));
        ctx.maneuvers.addAll(execution.cancelMissions(only(survivors, ctx.report.cancelledMissionStackIds()), turn,
                ctx.geometry));
        only(survivors, ctx.report.afterburnerReturnStackIds())
                .forEach(s -> Afterburners.igniteAfterburners(s, turn, ctx.geometry));
        ctx.maneuvers.addAll(execution.detectMissions(only(survivors, ctx.report.detectedMissionStackIds()), turn,
                ctx.geometry));
        ctx.maneuvers.addAll(execution.strikeResults(survivors, new HashSet<>(ctx.report.struckMissionStackIds())));
        survivors.forEach(s -> Afterburners.burnFuel(s, turn, ctx.geometry));
        ctx.maneuvers.addAll(execution.advanceMissions(survivors, turn + 1, ctx.geometry));
        modifiers.deleteBySideBattleIdAndExpiresAtTurnLessThan(ctx.battleId, turn + 1);
    }

    /** Los supervivientes cuyos ids están en la lista del informe del combate. */
    private static List<BattleStack> only(List<BattleStack> survivors, List<Long> ids) {
        Set<Long> wanted = new HashSet<>(ids);
        return survivors.stream().filter(s -> wanted.contains(s.getId())).toList();
    }
}
