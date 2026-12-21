package com.microgames.fallenempire.battle.mechanics.missiles;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.random.RandomGenerator;

import com.microgames.fallenempire.battle.combat.ActiveCombat;
import com.microgames.fallenempire.battle.mechanics.ammo.Ammo;
import com.microgames.fallenempire.battle.combat.CombatCatalog;
import com.microgames.fallenempire.battle.combat.CombatFormulas;
import com.microgames.fallenempire.battle.combat.CombatState;
import com.microgames.fallenempire.battle.combat.StatResolver;
import com.microgames.fallenempire.battle.entities.BattleStack;
import com.microgames.fallenempire.battle.entities.ShipClassWeapon;
import com.microgames.fallenempire.battle.entities.SideRole;

/**
 * Defensa contra misiles: los antiaéreos de la escolta del blanco (los más avanzados primero) y, después, las bengalas
 * del propio blanco. Las dos rinden más cuanto más lejos se lanzó el misil.
 */
public final class MissileDefense {

    /** Qué paró un misil antes de llegar: nada, los antiaéreos de la escolta o las bengalas del blanco. */
    public enum MissileStop { NONE, ANTI_AIR, FLARES }

    private MissileDefense() {
    }

    /**
     * Grupos que defienden al blanco de un misil: los propios con antiaéreo cuyo alcance llega hasta el blanco
     * (distancia entre posiciones), del más avanzado hacia el enemigo al más retrasado.
     */
    public static List<BattleStack> escortsOf(CombatState st, CombatCatalog cat, BattleStack target) {
        SideRole role = target.getSide().getSideRole();
        int targetPosition = st.positionOf(target);
        List<BattleStack> escorts = new ArrayList<>();
        for (BattleStack x : st.stacksOf(target.getSide())) {
            ShipClassWeapon aa = interceptSlot(cat, x);
            if (aa != null && x.getShipCount() > 0
                    && Math.abs(st.positionOf(x) - targetPosition) <= aa.getWeapon().getRangeUnits()) {
                escorts.add(x);
            }
        }
        // hacia el enemigo: el atacante avanza subiendo la posición y el defensor bajándola
        int toward = role == SideRole.ATTACKER ? -1 : 1;
        escorts.sort(Comparator.comparingInt((BattleStack x) -> toward * st.positionOf(x))
                .thenComparing(BattleStack::getId));
        return escorts;
    }

    /** Ranura del antiaéreo del grupo (la primera que intercepta: Weapon.interceptCapacity > 0), o null. */
    private static ShipClassWeapon interceptSlot(CombatCatalog cat, BattleStack x) {
        for (ShipClassWeapon slot : cat.loadout(x.getShipClass().getId())) {
            if (slot.getWeapon().getInterceptCapacity() > 0) {
                return slot;
            }
        }
        return null;
    }

    /**
     * Misiles por tick que puede atender un grupo con sus antiaéreos: los disparos por tick de su cadencia × monturas ×
     * naves. El antiaéreo de cadencia 0,5 atiende 2 misiles por montura.
     */
    private static double baseInterceptCapacity(CombatCatalog cat, BattleStack x) {
        double total = 0;
        for (ShipClassWeapon slot : cat.loadout(x.getShipClass().getId())) {
            if (slot.getWeapon().getInterceptCapacity() > 0) {
                int perTick = Ammo.shotsPerTurn(slot.getWeapon().getCadence());
                total += perTick * (double) slot.getMounts() * x.getShipCount();
            }
        }
        return total;
    }

    /**
     * Un misil cae antes de llegar: cada grupo de escolta con capacidad libre lo atiende (gasta 1 de su capacidad y 1
     * munición de una montura, que ya no dispara ese tick) y le hace un intento por tick de su vuelo simulado
     * (CombatFormulas.interceptAttempts), cada uno con INTERCEPT_ATTEMPT_CHANCE; si pasa, el blanco aún
     * puede desviarlo con sus bengalas. Devuelve qué lo paró (para el informe).
     */
    public static MissileStop missileStopped(CombatState st, CombatCatalog cat, StatResolver stats, List<BattleStack> escorts,
                                   Map<Long, Double> interceptLeft, Map<Long, Long> interceptsMade,
                                   int shooterPosition, double missileSpeed, BattleStack target,
                                   ShipClassWeapon flares, double selfDefense, RandomGenerator rng) {
        for (BattleStack escort : escorts) {
            ShipClassWeapon aa = interceptSlot(cat, escort);
            if (aa == null || !Ammo.loaded(escort, aa.getSlot())) {
                continue;   // su antiaéreo no tiene munición en el cargador
            }
            double left = interceptLeft.computeIfAbsent(escort.getId(),
                    k -> baseInterceptCapacity(cat, escort));
            if (left < 1 - 1e-9) {
                continue;
            }
            interceptLeft.put(escort.getId(), left - 1);
            interceptsMade.merge(escort.getId(), 1L, Long::sum);
            ActiveCombat.mark(escort, st.turn());   // el antiaéreo "dispara" al misil
            // Atender un misil es el disparo de una montura: 1 munición, haga los intentos que haga (todas las monturas
            // de todas las naves gastan 1 por nave, como una andanada).
            Ammo.consume(escort, aa.getSlot(), 1.0 / Math.max(1, (double) escort.getShipCount() * aa.getMounts()));
            double chance = CombatFormulas.antiAirStopChance(CombatFormulas.INTERCEPT_ATTEMPT_CHANCE,
                    Math.abs(shooterPosition - st.positionOf(escort)), missileSpeed);
            if (rng.nextDouble() < chance) {
                return MissileStop.ANTI_AIR;
            }
        }
        return flared(st, target, flares, selfDefense, rng) ? MissileStop.FLARES : MissileStop.NONE;
    }

    /**
     * Bengalas del blanco: si le quedan, cada misil lanzado contra él gasta 1 bengala de una nave y se desvía con su
     * probabilidad (ya con la distancia y la velocidad del misil). Sin bengalas, nada lo para.
     */
    private static boolean flared(CombatState st, BattleStack target, ShipClassWeapon flares, double chance,
                                  RandomGenerator rng) {
        if (flares == null || chance <= 0 || !Ammo.loaded(target, flares.getSlot())) {
            return false;
        }
        Ammo.consume(target, flares.getSlot(), 1.0 / Math.max(1, target.getShipCount()));
        ActiveCombat.mark(target, st.turn());
        return rng.nextDouble() < chance;
    }
}
