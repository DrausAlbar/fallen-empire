package com.microgames.fallenempire.warfare.rules;

import java.util.List;
import java.util.Random;

/**
 * Una ronda de combate automático (docs/plan-colonias.md 7.2), pura: todos los grupos disparan a la vez, en
 * ROUND_STEPS pasos; en cada paso cada arma reparte su fuego entre los grupos hostiles según su peso como blanco
 * (firma × naves), con su probabilidad de impacto, y el daño de todos se aplica a la vez sobre escudo, blindaje y
 * casco. Los escudos se llenan al empezar cada ronda; el daño al casco que no basta para destruir una nave se guarda.
 * El único azar es la suerte de cada grupo en cada paso (LUCK_SPREAD), sacada siempre en el orden de la lista: quien
 * llama la ordena (flota y clase).
 */
public final class AutoCombat {

    private AutoCombat() {
    }

    /** Resuelve una ronda: cambia las naves y el daño de cada grupo, y deja sus bajas y su daño causado. */
    public static void round(List<CombatStack> stacks, Random rng) {
        round(stacks, rng, Hostility.ALL);
    }

    /** Una ronda en la que solo se disparan los grupos hostiles entre sí. */
    public static void round(List<CombatStack> stacks, Random rng, Hostility hostility) {
        int n = stacks.size();
        double[] maxShield = new double[n];
        double[] shieldLeft = new double[n];
        for (int i = 0; i < n; i++) {
            CombatStack s = stacks.get(i);
            s.startRound();
            maxShield[i] = s.count() * Math.max(0, s.ship().shield());
            shieldLeft[i] = maxShield[i];
        }
        for (int step = 0; step < AutoCombatFormulas.ROUND_STEPS; step++) {
            double[] incoming = new double[n];
            double[] penetration = new double[n];
            for (int i = 0; i < n; i++) {
                double luck = 1 + (rng.nextDouble() * 2 - 1) * AutoCombatFormulas.LUCK_SPREAD;
                CombatStack s = stacks.get(i);
                if (s.alive() && !s.holdFire()) {
                    fire(stacks, i, luck, incoming, penetration, hostility);
                }
            }
            for (int j = 0; j < n; j++) {
                if (incoming[j] <= 0) {
                    continue;
                }
                CombatStack t = stacks.get(j);
                AutoCombatFormulas.Hit h = AutoCombatFormulas.hit(incoming[j], penetration[j] / incoming[j],
                        t.ship().shieldHardness(), t.ship().armor(), shieldLeft[j], maxShield[j]);
                shieldLeft[j] -= h.shield();
                t.takeHullDamage(h.hull());
                shieldLeft[j] = Math.min(shieldLeft[j], t.count() * Math.max(0, t.ship().shield()));
            }
        }
    }

    /** El fuego de un grupo en un paso, sumado al daño que recibirá cada blanco. */
    private static void fire(List<CombatStack> stacks, int i, double luck, double[] incoming, double[] penetration,
                             Hostility hostility) {
        CombatStack s = stacks.get(i);
        for (CombatGun gun : s.ship().guns()) {
            if (gun.damage() <= 0 || gun.shotsPerTick() <= 0) {
                continue;
            }
            double total = 0;
            for (CombatStack t : stacks) {
                if (target(s, t, hostility)) {
                    total += AutoCombatFormulas.targetWeight(gun, t.ship(), t.count());
                }
            }
            if (total <= 0) {
                continue;
            }
            double shots = s.count() * gun.shotsPerTick() * AutoCombatFormulas.stepTicks() * luck;
            for (int j = 0; j < stacks.size(); j++) {
                CombatStack t = stacks.get(j);
                if (!target(s, t, hostility)) {
                    continue;
                }
                double share = shots * AutoCombatFormulas.targetWeight(gun, t.ship(), t.count()) / total;
                double damage = share * AutoCombatFormulas.hitChance(gun, t.ship(), t.count()) * gun.damage()
                        * t.exposure();
                incoming[j] += damage;
                penetration[j] += damage * gun.penetration();
                s.addDealt(damage);
            }
        }
    }

    private static boolean target(CombatStack shooter, CombatStack t, Hostility hostility) {
        return t.alive() && hostility.hostile(shooter.ownerId(), t.ownerId());
    }

    /** Si queda combate: algún grupo armado con un grupo hostil delante. */
    public static boolean canFight(List<CombatStack> stacks) {
        return canFight(stacks, Hostility.ALL);
    }

    public static boolean canFight(List<CombatStack> stacks, Hostility hostility) {
        for (CombatStack s : stacks) {
            if (!s.alive() || !s.ship().armed()) {
                continue;
            }
            for (CombatStack t : stacks) {
                if (target(s, t, hostility)) {
                    return true;
                }
            }
        }
        return false;
    }

    /** Combate hasta el final, sin retiradas (la simulación de la herramienta): devuelve las rondas que duró. */
    public static int fight(List<CombatStack> stacks, Random rng, int maxRounds) {
        int rounds = 0;
        while (rounds < maxRounds && canFight(stacks)) {
            round(stacks, rng);
            rounds++;
        }
        return rounds;
    }
}
