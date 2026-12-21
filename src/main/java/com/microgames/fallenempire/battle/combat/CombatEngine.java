package com.microgames.fallenempire.battle.combat;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.random.RandomGenerator;

import org.springframework.stereotype.Component;
import com.microgames.fallenempire.battle.entities.BattleSide;
import com.microgames.fallenempire.battle.entities.BattleStack;
import com.microgames.fallenempire.battle.mechanics.ammo.AmmoPhase;
import com.microgames.fallenempire.battle.mechanics.command.CommandPoints;
import com.microgames.fallenempire.battle.mechanics.damage.DamagePhase;
import com.microgames.fallenempire.battle.mechanics.damage.ShieldRegeneration;
import com.microgames.fallenempire.battle.mechanics.gunnery.AttackMarks;
import com.microgames.fallenempire.battle.mechanics.gunnery.FirePhase;
import com.microgames.fallenempire.battle.mechanics.gunnery.Volley;
import com.microgames.fallenempire.battle.mechanics.intel.IntelPhase;
import com.microgames.fallenempire.battle.mechanics.service.ServicePhase;
import com.microgames.fallenempire.battle.mechanics.tracking.TrackingPhase;
import com.microgames.fallenempire.battle.missions.MissionOutcomes;
import com.microgames.fallenempire.battle.objective.ObjectiveControl;
import com.microgames.fallenempire.battle.objective.ObjectiveReport;
import com.microgames.fallenempire.battle.objective.end.BattleEnd;

/**
 * Resuelve el combate de un tick. No toca la BD: trabaja sobre las entidades de CombatState (el servicio las guarda
 * después). El azar sale solo del RandomGenerator recibido, así que misma semilla + mismo estado = mismo resultado.
 * <p>
 * Solo junta las fases, en este orden (cada una vive en su mecánica y comparte el CombatContext del tick):
 * <ol>
 *   <li>munición de los grupos nuevos (AmmoPhase.init);</li>
 *   <li>inteligencia de cada bando sobre cada grupo enemigo (IntelPhase);</li>
 *   <li>rastreo: pistas de la computadora de tiro y fijación de misiles (TrackingPhase);</li>
 *   <li>disparo simultáneo con el estado de inicio de tick, defensa antimisil y lo que delatan los disparos
 *       (FirePhase, MissileDefense, FirePulse);</li>
 *   <li>daño con naves virtuales y bajas (DamagePhase);</li>
 *   <li>fin de tick: escudos y puntos de mando (postTurn), servicio de las bahías (ServicePhase) y recarga
 *       (AmmoPhase.reload);</li>
 *   <li>objetivo y moral (ObjectiveControl) y fin de batalla (BattleEnd);</li>
 *   <li>grupos atacados (AttackMarks) y lo que eso decide sobre las misiones (MissionOutcomes);</li>
 *   <li>informe del tick (TurnReportAssembler).</li>
 * </ol>
 */
@Component
public class CombatEngine {

    public TurnReport resolve(CombatState st, CombatCatalog cat, RandomGenerator rng) {
        CombatContext ctx = CombatContext.of(st, cat, rng);
        AmmoPhase.init(ctx);

        IntelPhase.run(ctx);
        TrackingPhase.run(ctx);

        List<Volley> volleys = FirePhase.run(ctx);
        // por andanada: daño al escudo, al casco, casco a través del escudo y lo que paró el blindaje
        List<double[]> dealt = new ArrayList<>();
        List<TurnReport.StackLoss> losses = DamagePhase.run(ctx, volleys, dealt);

        postTurn(ctx);
        List<TurnReport.RepairReport> repairs = ServicePhase.run(ctx);
        List<TurnReport.AmmoWarning> outOfAmmo = AmmoPhase.reload(ctx);
        ObjectiveReport objective = ObjectiveControl.resolve(st);
        BattleEnd.Outcome outcome = BattleEnd.check(ctx);

        Set<Long> attacked = AttackMarks.mark(volleys, st.turn());
        MissionOutcomes missions = MissionOutcomes.evaluate(st, ctx.links(), attacked, volleys);
        return TurnReportAssembler.assemble(st, volleys, dealt, losses, repairs, outOfAmmo, objective, outcome,
                missions);
    }

    /** Fin de tick: cada bando regenera los escudos de sus grupos y, al cerrar la ronda, gana puntos de mando. */
    private void postTurn(CombatContext ctx) {
        CombatState st = ctx.st();
        StatResolver stats = ctx.stats();
        for (BattleSide side : st.sides()) {
            for (BattleStack s : st.stacksOf(side)) {
                ShieldRegeneration.regenerate(stats, s, st.turn());
            }
            CommandPoints.roundIncome(st, side);
        }
    }
}
