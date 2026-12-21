package com.microgames.fallenempire.battle.mechanics.gunnery;

import java.util.ArrayList;
import java.util.List;

import com.microgames.fallenempire.battle.combat.CombatCatalog;
import com.microgames.fallenempire.battle.combat.CombatLinks;
import com.microgames.fallenempire.battle.combat.CombatState;
import com.microgames.fallenempire.battle.combat.StatResolver;
import com.microgames.fallenempire.battle.combat.TrackingFormulas;
import com.microgames.fallenempire.battle.entities.BattleAcquisition;
import com.microgames.fallenempire.battle.entities.BattleStack;
import com.microgames.fallenempire.battle.entities.ShipClassWeapon;
import com.microgames.fallenempire.battle.entities.TrackingChannel;
import com.microgames.fallenempire.battle.entities.Weapon;
import com.microgames.fallenempire.battle.missions.MissionRegistry;
import com.microgames.fallenempire.battle.mechanics.engagement.Engagement;
import com.microgames.fallenempire.battle.mechanics.engagement.HitModel;
import com.microgames.fallenempire.battle.mechanics.tracking.TrackingPhase;

/** A quién dispara cada arma: los blancos que puede atacar (canAttack) y la elección entre ellos (pickTarget). */
public final class TargetSelection {

    private TargetSelection() {
    }

    /**
     * Blanco de un disparo, entre los que el arma puede atacar (canAttack):
     *  1. la pista principal del grupo, salvo que otro blanco espere TrackingFormulas.FIRE_SWITCH_MARGIN veces más
     *     daño;
     *  2. el de más daño esperado (empate: el más cercano).
     */
    static BattleStack pickTarget(CombatState st, CombatCatalog cat, StatResolver stats, CombatLinks links,
                                   BattleStack shooter, ShipClassWeapon slot) {
        List<BattleStack> options = new ArrayList<>();
        for (BattleStack t : st.stacksOf(st.enemyOf(shooter.getSide()))) {
            if (canAttack(st, cat, stats, links, shooter, slot, t)) {
                options.add(t);
            }
        }
        if (options.isEmpty()) {
            return null;
        }
        BattleStack objective = strikeObjective(shooter, options);
        if (objective != null) {
            return objective;   // la misión que lo pide (el bombardeo al atacar) dispara a su objetivo si puede
        }
        BattleStack best = mostDamage(st, cat, stats, links, shooter, slot, options);
        BattleStack principal = principalTarget(links, shooter);
        if (principal != null && principal != best && options.contains(principal)
                && !TrackingFormulas.worthSwitching(HitModel.expectedDamage(st, cat, stats, links, shooter, slot, principal),
                        HitModel.expectedDamage(st, cat, stats, links, shooter, slot, best),
                        TrackingFormulas.FIRE_SWITCH_MARGIN)) {
            return principal;
        }
        return best;
    }

    /**
     * Objetivo de la misión cuando esta dispara primero a él (Mission.firesAtObjective: el bombardeo al atacar), si
     * el arma puede dispararle (está entre sus opciones: pista lista y a su alcance); si no, null y elige como siempre.
     */
    private static BattleStack strikeObjective(BattleStack shooter, List<BattleStack> options) {
        if (!MissionRegistry.of(shooter).firesAtObjective(shooter) || shooter.getMissionTargetId() == null) {
            return null;
        }
        return options.stream().filter(t -> t.getId().equals(shooter.getMissionTargetId())).findFirst().orElse(null);
    }

    /** El de más daño esperado del arma (empate: el más cercano, luego el de menor id); null si no hay ninguno. */
    static BattleStack mostDamage(CombatState st, CombatCatalog cat, StatResolver stats, CombatLinks links,
                                   BattleStack shooter, ShipClassWeapon slot, List<BattleStack> options) {
        BattleStack best = null;
        double bestScore = -1;
        int bestDistance = Integer.MAX_VALUE;
        for (BattleStack t : options) {
            double score = HitModel.expectedDamage(st, cat, stats, links, shooter, slot, t);
            int d = Engagement.distance(st, shooter, t);
            if (score > bestScore + 1e-12 || (Math.abs(score - bestScore) <= 1e-12 && d < bestDistance)) {
                best = t;
                bestScore = score;
                bestDistance = d;
            }
        }
        return best;
    }

    /** Blanco de la pista principal de la computadora de tiro del grupo, o null. */
    private static BattleStack principalTarget(CombatLinks links, BattleStack shooter) {
        return links.rowsOf(shooter, BattleAcquisition.POOL_SLOT).stream()
                .filter(a -> a.getChannel() == TrackingChannel.PRINCIPAL)
                .map(BattleAcquisition::getTargetStack).findFirst().orElse(null);
    }

    /** El arma puede atacar al grupo: un canal de su computadora lo sigue con la barra en su umbral y le alcanza. */
    static boolean canAttack(CombatState st, CombatCatalog cat, StatResolver stats, CombatLinks links,
                                     BattleStack shooter, ShipClassWeapon slot, BattleStack t) {
        Weapon w = slot.getWeapon();
        if (!Engagement.trackable(st, cat, stats, links, shooter, w, t)) {
            return false;
        }
        if (!TrackingPhase.trackReady(st, cat, stats, links, shooter, w, t)) {
            return false;
        }
        if (!TrackingFormulas.needsWeaponLock(w.getLockTicks())) {
            return true;
        }
        BattleAcquisition lock = links.acquisitionOrNull(shooter, slot.getSlot(), t);
        return lock != null && TrackingFormulas.ready(lock.getProgress(), 1.0);
    }
}
