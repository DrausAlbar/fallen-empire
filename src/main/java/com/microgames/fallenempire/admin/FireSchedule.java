package com.microgames.fallenempire.admin;

import com.microgames.fallenempire.battle.mechanics.ammo.Ammo;
import com.microgames.fallenempire.battle.entities.Weapon;

/**
 * Ciclo de disparo de una montura para los simuladores de la herramienta, tick a tick, como Ammo en el motor: empieza
 * con el cargador lleno; con cadencia menor que 1 dispara varias veces por tick y si no, una cada intervalo; al vaciar
 * el cargador se llena desde la reserva y pasa su recarga sin disparar. Los misiles (fijación propia, lockTicks) tienen
 * que volver a fijar tras cada lanzamiento: el siguiente, como pronto, a ⌈lockTicks⌉ ticks. Sin cargador ni reserva ya
 * no dispara. Supone la pista del grupo lista. Tiene estado: una instancia por montura y simulación.
 */
final class FireSchedule {

    /** Reserva sin fin (el simulador de un arma). */
    static final double ENDLESS = Double.POSITIVE_INFINITY;

    private final int magazine;
    private final int cooldown;
    private final int perTick;
    private final int interval;
    private final int lockGap;
    private int loaded;
    private double reserve;
    private int nextTick;

    FireSchedule(Weapon w, double reserve) {
        this.magazine = Math.max(1, w.getMagazineSize());
        this.cooldown = Math.max(0, w.getCooldownTurns());
        this.perTick = Ammo.shotsPerTurn(w);
        this.interval = perTick > 1 ? 1 : Ammo.interval(w);
        this.lockGap = w.getLockTicks() > 0 ? (int) Math.ceil(w.getLockTicks() - 1e-9) : 0;
        this.loaded = magazine;
        this.reserve = Math.max(0, reserve);
        this.nextTick = 0;
    }

    /** Con la reserva de serie del arma (Weapon.ammoCapacity). */
    static FireSchedule withAmmo(Weapon w) {
        return new FireSchedule(w, w.getAmmoCapacity());
    }

    /** Con reserva sin fin. */
    static FireSchedule endless(Weapon w) {
        return new FireSchedule(w, ENDLESS);
    }

    /** Disparos de la montura en este tick (los ticks se piden en orden, de uno en uno). */
    int fire(int tick) {
        if (dry() || tick < nextTick) {
            return 0;
        }
        int fired = Math.min(perTick, loaded);
        loaded -= fired;
        if (loaded == 0) {
            reload();
            nextTick = tick + Math.max(cooldown + 1, lockGap);
        } else {
            nextTick = tick + Math.max(interval, lockGap);
        }
        return fired;
    }

    /** Sin cargador ni reserva: ya no dispara. */
    boolean dry() {
        return loaded == 0;
    }

    /** Cargador vacío: se llena desde la reserva (lo que quede). */
    private void reload() {
        double take = Math.min(magazine, reserve);
        loaded = (int) Math.floor(take + 1e-9);
        reserve -= take;
    }
}
