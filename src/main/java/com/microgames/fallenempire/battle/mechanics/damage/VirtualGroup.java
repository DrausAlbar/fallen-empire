package com.microgames.fallenempire.battle.mechanics.damage;

import java.util.random.RandomGenerator;

import com.microgames.fallenempire.battle.combat.CombatFormulas;
import com.microgames.fallenempire.battle.entities.BattleStack;

/** Naves de un grupo durante la fase de daño (solo en memoria; no se guardan). */
final class VirtualGroup {
    private final BattleStack stack;
    private final double[] shield;
    private final double[] hull;
    private final int[] alive;     // índices de las naves vivas (se quitan intercambiando con la última)
    private int aliveCount;
    private int focused = -1;      // nave en el punto de mira del fuego focalizado
    private final double hardness;  // dureza del escudo de la clase
    private final double maxShield; // escudo máximo por nave: el escudo desgastado es menos duro

    VirtualGroup(BattleStack stack) {
        this.stack = stack;
        this.hardness = stack.getShipClass().getShieldHardness();
        this.maxShield = stack.getShipClass().getShield();
        int n = stack.getShipCount();
        shield = new double[n];
        hull = new double[n];
        alive = new int[n];
        double avgShield = n > 0 ? stack.getShieldPool() / n : 0;
        double avgHull = n > 0 ? stack.getHullPool() / n : 0;
        for (int i = 0; i < n; i++) {
            shield[i] = avgShield;
            hull[i] = avgHull;
            alive[i] = i;
        }
        aliveCount = n;
    }

    int aliveCount() {
        return aliveCount;
    }

    /** La nave en el punto de mira; si no hay (o cayó), la siguiente viva. */
    int focused() {
        if (focused < 0 || hull[focused] <= 1e-9) {
            focused = alive[0];
        }
        return focused;
    }

    int randomAlive(RandomGenerator rng) {
        int pick = Math.min(aliveCount - 1, (int) (rng.nextDouble() * aliveCount));
        return alive[pick];
    }

    /**
     * Aplica un impacto (o un paquete) a una nave; si su casco llega a 0, cae y el daño sobrante se pierde.
     * Suma en dealt lo causado: [0] escudo, [1] casco, [2] la parte del casco que pasó a través del escudo
     * (penetración, con la nave aún con escudo) y [3] lo que paró el blindaje.
     */
    void hit(int ship, double damage, double penetration, double armorFactor, double[] dealt) {
        if (hull[ship] <= 1e-9) {
            return;
        }
        CombatFormulas.Impact r = CombatFormulas.impact(damage, penetration, hardness, shield[ship], maxShield,
                armorFactor, hull[ship]);
        shield[ship] -= r.shield();
        hull[ship] -= r.hull();
        dealt[0] += r.shield();
        dealt[1] += r.hull();
        dealt[2] += r.penetrated();
        dealt[3] += r.armor();
        if (hull[ship] <= 1e-9) {
            hull[ship] = 0;
            shield[ship] = 0;
            for (int i = 0; i < aliveCount; i++) {
                if (alive[i] == ship) {
                    alive[i] = alive[aliveCount - 1];
                    aliveCount--;
                    break;
                }
            }
        }
    }

    /** Las naves vivas vuelven a ser el grupo: número de naves, casco total y escudo total. */
    void collapse() {
        double h = 0;
        double s = 0;
        for (int i = 0; i < aliveCount; i++) {
            h += hull[alive[i]];
            s += shield[alive[i]];
        }
        stack.setShipCount(aliveCount);
        stack.setHullPool(aliveCount == 0 ? 0 : h);
        stack.setShieldPool(aliveCount == 0 ? 0 : s);
    }
}
