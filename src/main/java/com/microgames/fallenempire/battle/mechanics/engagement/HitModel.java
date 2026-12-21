package com.microgames.fallenempire.battle.mechanics.engagement;

import com.microgames.fallenempire.battle.mechanics.movement.Throttle;
import com.microgames.fallenempire.battle.combat.CombatCatalog;
import com.microgames.fallenempire.battle.combat.CombatFormulas;
import com.microgames.fallenempire.battle.combat.CombatLinks;
import com.microgames.fallenempire.battle.combat.CombatState;
import com.microgames.fallenempire.battle.combat.EmergencyManeuvers;
import com.microgames.fallenempire.battle.combat.StatResolver;
import com.microgames.fallenempire.battle.combat.TargetEstimate;
import com.microgames.fallenempire.battle.combat.TrackingFormulas;
import com.microgames.fallenempire.battle.entities.BattleStack;
import com.microgames.fallenempire.battle.entities.ModifierStat;
import com.microgames.fallenempire.battle.entities.ShipClassWeapon;
import com.microgames.fallenempire.battle.entities.Weapon;
import com.microgames.fallenempire.battle.mechanics.signature.Signatures;

/**
 * Lo que se espera de un disparo: probabilidad de impacto (con la evasión del blanco), daño efectivo de un impacto
 * sobre la nave media estimada y daño esperado de una andanada. El rastreo lo usa para valorar blancos y el disparo,
 * para elegirlos y tirar los dados.
 */
public final class HitModel {

    private HitModel() {
    }

    public static double hitChance(CombatCatalog cat, StatResolver stats, CombatLinks links, BattleStack shooter,
                                   Weapon w, BattleStack target, int distance) {
        // Un misil que no han detenido el antiaéreo ni la defensa propia del blanco impacta (casi) seguro.
        if (w.isInterceptable()) {
            return CombatFormulas.MISSILE_HIT_CHANCE;
        }
        return CombatFormulas.hitChance(
                CombatFormulas.sizeFactor(target.getShipClass().getSignature(), w.getResolution()),
                CombatFormulas.signatureBonus(Signatures.impactSignature(stats, target), w.getMinSignature()),
                CombatFormulas.intelAccuracyFactor(links.intel(shooter.getSide(), target)),
                CombatFormulas.dodgeFactor(evasion(stats, target), CombatFormulas.distanceSteps(distance),
                        w.getProjectileSpeed(), stats.apply(ModifierStat.TRACKING, shooter, w.getTrackingSpeed())),
                stats.apply(ModifierStat.ACCURACY, shooter, 1.0));
    }

    /**
     * Daño efectivo de un impacto del arma sobre la nave media del blanco tal como la computadora la estima
     * (TargetEstimate: escudo, dureza y blindaje), con el paso al casco: lo que quita entre escudo y casco
     * (CombatFormulas.impact).
     */
    public static double impactValue(StatResolver stats, BattleStack shooter, Weapon w, BattleStack target,
                                     TargetEstimate e) {
        double pen = stats.apply(ModifierStat.PENETRATION, shooter, w.getPenetration());
        return CombatFormulas.impact(stats.apply(ModifierStat.DAMAGE, shooter, w.getDamage()), pen, e.hardness(),
                e.shieldPerShip(), e.maxShield(), CombatFormulas.armorFactor(pen, e.armor()), Double.MAX_VALUE).total();
    }

    /**
     * Evasión del grupo (lo que esquiva): su velocidad actual (marcha o postquemadores, con los modificadores de
     * velocidad) / 100 × maniobrabilidad (con las maniobras de emergencia, EmergencyManeuvers), con el modificador de
     * evasión.
     */
    public static double evasion(StatResolver stats, BattleStack s) {
        double speed = stats.apply(ModifierStat.SPEED, s, Throttle.currentSpeed(s));
        return stats.apply(ModifierStat.EVASION, s,
                CombatFormulas.evasion(speed, EmergencyManeuvers.maneuverability(s)));
    }

    /**
     * Daño esperado de una andanada del arma contra el blanco: disparos × impacto × daño efectivo de un impacto sobre
     * su nave media (escudo con su dureza, paso al casco y blindaje: impactValue), por el peso del tamaño preferido del
     * arma, por la prioridad de su clase si se conoce (TrackingFormulas.classPriority) y casi nada si apenas se le acierta
     * (focusWeight). No mira lo que disparan las demás armas: el daño de sobra lo reparten el fuego concentrado y el
     * disperso.
     */
    public static double expectedDamage(CombatState st, CombatCatalog cat, StatResolver stats, CombatLinks links,
                                        BattleStack shooter, ShipClassWeapon slot, BattleStack t) {
        Weapon w = slot.getWeapon();
        int distance = Engagement.distance(st, shooter, t);
        double hit = hitChance(cat, stats, links, shooter, w, t, distance);
        double intel = links.intel(shooter.getSide(), t);
        TargetEstimate estimate = TargetEstimate.of(t, intel, cat);
        double useful = Math.min(estimate.lifeLeft(),   // más daño del que le queda no sirve (un grupo de 1 nave)
                (double) slot.getMounts() * shooter.getShipCount() * hit * impactValue(stats, shooter, w, t, estimate));
        double score = useful * TrackingFormulas.focusWeight(hit)
                * TrackingFormulas.classPriority(t.getShipClass().getTargetPriority(), intel);
        if (w.getPreferredSize() != null && w.getPreferredSize() == t.getShipClass().getSize()) {
            score *= CombatFormulas.PREFERRED_TARGET_WEIGHT;   // prioridad de objetivo del arma
        }
        return score;
    }
}
