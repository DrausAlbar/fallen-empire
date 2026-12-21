package com.microgames.fallenempire.battle.mechanics.ammo;

import com.microgames.fallenempire.battle.entities.BattleStack;
import com.microgames.fallenempire.battle.entities.Weapon;

/**
 * Munición de las armas de un grupo, por nave (todas las naves del grupo disparan a la vez, así que se guarda la media):
 * el cargador (disparos seguidos) y la reserva. Cada disparo del arma gasta 1 del cargador; al vaciarse, se recarga
 * desde la reserva y el arma pasa cooldownTurns turnos sin disparar. Mientras queda cargador, entre disparo y disparo
 * espera su cadencia. Sin cargador ni reserva, el arma no dispara. La reserva se repone con suministros
 * (Resupply).
 */
public final class Ammo {

    public static final double EPS = 1e-9;

    private Ammo() {
    }

    public static double magazine(BattleStack s, int slot) {
        return s.magazine(slot);
    }

    public static double reserve(BattleStack s, int slot) {
        return s.ammo(slot);
    }

    public static void setMagazine(BattleStack s, int slot, double v) {
        s.setMagazine(slot, v);
    }

    public static void setReserve(BattleStack s, int slot, double v) {
        s.setAmmo(slot, v);
    }

    /** Sin contar todavía (grupo nuevo): cargador lleno y reserva completa. */
    public static void init(BattleStack s, int slot, Weapon w) {
        if (magazine(s, slot) < 0 || reserve(s, slot) < 0) {
            setMagazine(s, slot, Math.max(1, w.getMagazineSize()));
            setReserve(s, slot, Math.max(0, w.getAmmoCapacity()));
        }
    }

    /**
     * Munición que le falta por nave y que se puede reponer: la reserva hasta su capacidad o, en un arma sin reserva
     * (bengalas), el cargador hasta lleno.
     */
    public static double missing(BattleStack s, int slot, Weapon w) {
        if (w.getAmmoCapacity() > 0) {
            return Math.max(0, w.getAmmoCapacity() - Math.max(0, reserve(s, slot)));
        }
        return Math.max(0, Math.max(1, w.getMagazineSize()) - Math.max(0, magazine(s, slot)));
    }

    /** Repone munición por nave: a la reserva o, sin reserva, al cargador. */
    public static void refill(BattleStack s, int slot, Weapon w, double add) {
        if (w.getAmmoCapacity() > 0) {
            setReserve(s, slot, Math.max(0, reserve(s, slot)) + add);
        } else {
            setMagazine(s, slot, Math.max(0, magazine(s, slot)) + add);
        }
    }

    /** Queda algo en el cargador. */
    public static boolean loaded(BattleStack s, int slot) {
        return magazine(s, slot) > EPS;
    }

    /** Sin cargador ni reserva: el arma ya no dispara (hasta que la repongan). */
    public static boolean dry(BattleStack s, int slot) {
        return magazine(s, slot) >= 0 && magazine(s, slot) <= EPS && reserve(s, slot) <= EPS;
    }

    /** Gasta munición del cargador (por nave). */
    public static void consume(BattleStack s, int slot, double perShip) {
        setMagazine(s, slot, Math.max(0, magazine(s, slot) - perShip));
    }

    /** Disparos por turno según la cadencia: con cadencia menor que 1, varios (0,5 = 2); si no, uno. */
    public static int shotsPerTurn(Weapon w) {
        return shotsPerTurn(w.getCadence());
    }

    /** Decimales con los que se cuenta la cadencia (con modificadores puede quedar 0,30000001...). */
    public static final int CADENCE_DECIMALS = 2;

    /** La cadencia redondeada a CADENCE_DECIMALS, nunca negativa: evita los errores de las cuentas con decimales. */
    public static double normalizedCadence(double c) {
        double scale = Math.pow(10, CADENCE_DECIMALS);
        return Math.max(0, Math.round(c * scale) / scale);
    }

    /**
     * Disparos por tick con una cadencia dada (la del arma con sus modificadores): con cadencia menor que 1, los que
     * caben enteros (hacia abajo: 0,3 → 3, 0,4 → 2); si no, uno.
     */
    public static int shotsPerTurn(double cadence) {
        double c = normalizedCadence(cadence);
        return c > EPS && c < 1 ? Math.max(1, (int) Math.floor(1 / c + EPS)) : 1;
    }

    /**
     * Ticks hasta el siguiente disparo con cargador: la cadencia redondeada hacia arriba (1,5 → 2: nunca da más disparos
     * de los que toca), como mínimo el tick siguiente.
     */
    public static int interval(Weapon w) {
        return interval(w.getCadence());
    }

    public static int interval(double cadence) {
        return Math.max(1, (int) Math.ceil(normalizedCadence(cadence) - EPS));
    }

    /**
     * Disparos por turno sostenidos (sin quedarse sin reserva): un cargador entero dividido entre lo que dura su ciclo.
     * Con cadencia menor que 1 dispara varias veces por turno y vacía el cargador en ⌈cargador / disparos por turno⌉
     * turnos; si no, uno cada intervalo, (cargador - 1) × intervalo turnos. Después, la recarga: cooldownTurns turnos
     * sin disparar (vuelve a disparar el turno cooldownTurns + 1 tras vaciarse).
     */
    public static double sustainedShotsPerTurn(Weapon w) {
        int magazine = Math.max(1, w.getMagazineSize());
        int cooldown = Math.max(0, w.getCooldownTurns());
        double cadence = normalizedCadence(w.getCadence());
        if (cadence > EPS && cadence < 1) {
            int perTurn = shotsPerTurn(cadence);
            return magazine / (double) ((magazine + perTurn - 1) / perTurn + cooldown);
        }
        return magazine / (double) ((magazine - 1) * interval(cadence) + cooldown + 1);
    }

    /**
     * Cargador vacío: se llena desde la reserva y el arma pasa su tiempo de recarga sin disparar (desde el turno
     * siguiente al de vaciarse). Devuelve el turno en que vuelve a estar lista, o el que tenía si no hacía falta.
     */
    public static int reload(BattleStack s, int slot, Weapon w, int turn, int readyAt) {
        if (magazine(s, slot) > EPS || reserve(s, slot) <= EPS) {
            return readyAt;
        }
        double take = Math.min(Math.max(1, w.getMagazineSize()), reserve(s, slot));
        setMagazine(s, slot, take);
        setReserve(s, slot, reserve(s, slot) - take);
        return Math.max(readyAt, turn + w.getCooldownTurns() + 1);
    }
}
