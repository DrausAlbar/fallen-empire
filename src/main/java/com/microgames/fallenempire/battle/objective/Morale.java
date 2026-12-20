package com.microgames.fallenempire.battle.objective;

import com.microgames.fallenempire.battle.entities.BattleSide;

/** Moral del bando (BattleSide.morale, 0-100): bajarla y saber si se ha agotado. */
public final class Morale {

    private Morale() {
    }

    /** Resta moral sin bajar de 0; devuelve la que ha perdido de verdad. */
    public static double lose(BattleSide side, double amount) {
        double before = side.getMorale();
        side.setMorale(Math.max(0, before - Math.max(0, amount)));
        return before - side.getMorale();
    }

    /** Sin moral: el bando pierde la batalla. */
    public static boolean broken(BattleSide side) {
        return side.getMorale() <= 0;
    }
}
