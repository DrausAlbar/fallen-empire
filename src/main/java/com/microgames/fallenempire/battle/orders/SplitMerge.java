package com.microgames.fallenempire.battle.orders;

import com.microgames.fallenempire.battle.mechanics.propulsion.Fuel;
import com.microgames.fallenempire.battle.entities.BattleStack;
import com.microgames.fallenempire.battle.entities.StackStatus;
import com.microgames.fallenempire.battle.rules.GroupNames;

/**
 * Dividir y unir grupos: el hijo nace con su parte de naves, casco, escudo, munición y combustible; al unir, se
 * suman, y la munición y el combustible por nave quedan en la media ponderada. Pura.
 */
public final class SplitMerge {

    private SplitMerge() {
    }

    // ---------- Dividir y unir ----------

    /** Separa 'sent' naves del padre. El hijo nace libre, en la misma zona, con la parte proporcional de casco y escudo. */
    public static BattleStack split(BattleStack parent, int sent) {
        int total = parent.getShipCount();
        if (sent <= 0 || sent >= total) {
            throw new IllegalArgumentException("No se puede dividir " + total + " naves enviando " + sent);
        }
        double ratio = (double) sent / total;
        double hull = parent.getHullPool() * ratio;
        double shield = parent.getShieldPool() * ratio;

        BattleStack child = new BattleStack();
        child.setSide(parent.getSide());
        child.setShipClass(parent.getShipClass());
        child.setZoneIndex(parent.getZoneIndex());
        child.setPosition(parent.getPosition());
        child.setActiveTactic(parent.getActiveTactic());          // la parte que se separa sigue con su táctica
        child.setPendingTactic(parent.getPendingTactic());
        child.setTacticReadyAtTurn(parent.getTacticReadyAtTurn());
        child.setStatus(StackStatus.IN_POSITION);
        child.setShipCount(sent);
        child.setHullPool(hull);
        child.setShieldPool(shield);
        child.setSpeedFactor(parent.getSpeedFactor());
        child.setThrottle(parent.getThrottle());   // la parte que se separa sigue a la marcha elegida
        child.setMorale(parent.getMorale());
        child.setFuel(parent.getFuel());   // el combustible es por nave: la parte que se separa lleva el mismo
        child.setEmergencyManeuvers(parent.isEmergencyManeuvers());
        child.setAfterburners(parent.isAfterburners());
        child.setSensorMode(parent.getSensorMode());   // y al modo de sus sensores
        child.setSensorPower(parent.getSensorPower());   // y a su potencia
        child.setSensorSweep(parent.getSensorSweep());   // y a su barrido
        for (int n = 1; n <= BattleStack.SLOTS; n++) {
            child.setReadyAt(n, parent.readyAt(n));
            child.setTargetId(n, parent.targetId(n));
            child.setFiredTurn(n, parent.firedTurn(n));
            child.setMagazine(n, parent.magazine(n));
            child.setAmmo(n, parent.ammo(n));
        }
        // La munición es por nave: la parte que se separa lleva la misma.
        GroupNames.assign(child);   // la parte que se separa recibe un nombre nuevo
        child.setDefaultOrder(parent.getDefaultOrder());

        parent.setShipCount(total - sent);
        parent.setHullPool(parent.getHullPool() - hull);
        parent.setShieldPool(parent.getShieldPool() - shield);
        return child;
    }

    /** Suma el aportante al receptor (el borrado del aportante lo hace el servicio). */
    public static void merge(BattleStack receptor, BattleStack contributor) {
        // Munición por nave: la media ponderada por las naves de cada uno (antes de sumarlas).
        int a = receptor.getShipCount();
        int b = contributor.getShipCount();
        for (int n = 1; n <= BattleStack.SLOTS; n++) {
            receptor.setMagazine(n, mergedAmmo(receptor.magazine(n), a, contributor.magazine(n), b));
            receptor.setAmmo(n, mergedAmmo(receptor.ammo(n), a, contributor.ammo(n), b));
        }
        receptor.setFuel(Fuel.merged(receptor.getFuel(), a, contributor.getFuel(), b));
        receptor.setShipCount(receptor.getShipCount() + contributor.getShipCount());
        receptor.setHullPool(receptor.getHullPool() + contributor.getHullPool());
        receptor.setShieldPool(receptor.getShieldPool() + contributor.getShieldPool());
        for (int n = 1; n <= BattleStack.SLOTS; n++) {
            receptor.setReadyAt(n, Math.max(receptor.readyAt(n), contributor.readyAt(n)));
        }
    }

    /** Media de munición por nave; -1 (sin contar todavía) cuenta como lleno: se queda el valor del otro. */
    static double mergedAmmo(double x, int a, double y, int b) {
        if (x < 0 || y < 0) {
            return x < 0 ? y : x;
        }
        return a + b <= 0 ? x : (x * a + y * b) / (a + b);
    }

}
