package com.microgames.fallenempire.battle.combat;

import com.microgames.fallenempire.battle.entities.BattleStack;
import com.microgames.fallenempire.battle.entities.Weapon;

/**
 * Munición de las armas de un grupo, por nave (todas las naves del grupo disparan a la vez, así que se guarda la media):
 * el cargador (disparos seguidos) y la reserva. Cada disparo del arma gasta 1 del cargador; al vaciarse, se recarga
 * desde la reserva y el arma pasa cooldownTurns turnos sin disparar. Mientras queda cargador, entre disparo y disparo
 * espera su cadencia. Sin cargador ni reserva, el arma no dispara. La reserva se repone con suministros
 * (CombatEngine.resupply).
 */
public final class Ammo {

    static final double EPS = 1e-9;

    private Ammo() {
    }

    public static double magazine(BattleStack s, int slot) {
        return slot == 1 ? s.getSlot1Magazine() : s.getSlot2Magazine();
    }

    public static double reserve(BattleStack s, int slot) {
        return slot == 1 ? s.getSlot1Ammo() : s.getSlot2Ammo();
    }

    public static void setMagazine(BattleStack s, int slot, double v) {
        if (slot == 1) {
            s.setSlot1Magazine(v);
        } else {
            s.setSlot2Magazine(v);
        }
    }

    public static void setReserve(BattleStack s, int slot, double v) {
        if (slot == 1) {
            s.setSlot1Ammo(v);
        } else {
            s.setSlot2Ammo(v);
        }
    }

    /** Sin contar todavía (grupo nuevo): cargador lleno y reserva completa. */
    public static void init(BattleStack s, int slot, Weapon w) {
        if (magazine(s, slot) < 0 || reserve(s, slot) < 0) {
            setMagazine(s, slot, Math.max(1, w.getMagazineSize()));
            setReserve(s, slot, Math.max(0, w.getAmmoCapacity()));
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

    /** Disparos por turno con una cadencia dada (la del arma con sus modificadores). */
    public static int shotsPerTurn(double c) {
        return c > EPS && c < 1 ? Math.max(1, (int) Math.floor(1 / c + EPS)) : 1;
    }

    /** Turnos hasta el siguiente disparo con cargador: la cadencia redondeada, como mínimo el turno siguiente. */
    public static int interval(Weapon w) {
        return interval(w.getCadence());
    }

    public static int interval(double cadence) {
        return Math.max(1, (int) Math.round(cadence));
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
