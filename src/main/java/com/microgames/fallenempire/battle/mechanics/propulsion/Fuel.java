package com.microgames.fallenempire.battle.mechanics.propulsion;

import com.microgames.fallenempire.battle.entities.BattleSide;
import com.microgames.fallenempire.battle.entities.BattleStack;

/**
 * Combustible de los propulsores de un grupo, en % por nave (0-100; todas las naves gastan a la vez, así que se
 * guarda la media). Se gasta BURN_PER_TICK por tick con los postquemadores encendidos (Afterburners.afterburnersOn)
 * y EmergencyManeuvers.FUEL_PER_TICK con las maniobras de emergencia (se suman). A 0, los postquemadores no se
 * encienden (el grupo viaja a su velocidad normal) y las maniobras de emergencia se apagan. Lo recargan las bahías de servicio
 * (ServicePhase): a los grupos que reparan o reabastecen y, si no tienen nada que hacer, a los que les falte.
 * Llenar el depósito de una nave cuesta su empuje total / 100 en suministros (ShipClass.fuelTankCost). Puro.
 */
public final class Fuel {

    /** Depósito lleno, en %. */
    public static final double FULL = 100;
    /** % de combustible que se gasta por tick con los postquemadores encendidos. */
    public static final double BURN_PER_TICK = 2;
    /** Suministros por punto de empuje que cuesta llenar el depósito: 100 de empuje, 1 de coste. */
    public static final double COST_PER_THRUST = 1.0 / 100;

    public static final double EPS = 1e-9;

    private Fuel() {
    }

    /** Suministros que cuesta llenar el depósito de una nave con ese empuje total (caza ligero 300 → 3). */
    public static double tankCost(double thrust) {
        return Math.max(0, thrust) * COST_PER_THRUST;
    }

    /** Le queda combustible para encender los postquemadores. */
    public static boolean hasFuel(BattleStack s) {
        return s.getFuel() > EPS;
    }

    /** % que le falta para llenar el depósito. */
    public static double missing(BattleStack s) {
        return Math.max(0, FULL - s.getFuel());
    }

    /** Gasta ese % de combustible. Devuelve true si se acaba con este gasto. */
    public static boolean burn(BattleStack s, double amount) {
        if (amount <= 0) {
            return false;
        }
        boolean had = hasFuel(s);
        s.setFuel(Math.max(0, s.getFuel() - amount));
        return had && !hasFuel(s);
    }

    /** Suministros que cuesta un punto (1 %) de combustible para todo el grupo. */
    public static double costPerPoint(BattleStack s) {
        return s.getShipClass().getFuelTankCost() * s.getShipCount() / FULL;
    }

    /**
     * Recarga el grupo con lo que permitan el presupuesto y los suministros del bando, que se descuentan.
     * Devuelve { % recargado, suministros gastados }.
     */
    public static double[] refill(BattleStack s, BattleSide side, double budget) {
        double missing = missing(s);
        if (missing <= EPS) {
            return new double[2];
        }
        double perPoint = costPerPoint(s);
        double available = Math.max(0, Math.min(budget, side.getSupplies()));
        double add = perPoint > 0 ? Math.min(missing, available / perPoint) : missing;
        if (add <= EPS) {
            return new double[2];
        }
        double cost = add * perPoint;
        s.setFuel(Math.min(FULL, s.getFuel() + add));
        side.setSupplies(Math.max(0, side.getSupplies() - cost));
        return new double[] { add, cost };
    }

    /** Combustible por nave al unir dos grupos: la media ponderada por sus naves. */
    public static double merged(double x, int a, double y, int b) {
        return a + b <= 0 ? x : (x * a + y * b) / (a + b);
    }
}
