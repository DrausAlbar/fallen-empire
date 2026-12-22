package com.microgames.fallenempire.warfare.rules;

/**
 * Naves de una clase de una flota en un combate automático (docs/plan-colonias.md 7.2). {@code damage} es el daño al
 * casco que aún no basta para destruir otra nave (se guarda entre rondas). Un grupo que se retira antes de la ronda no
 * dispara ({@code holdFire}) y recibe RETREAT_EXPOSURE del fuego que le toca.
 */
public final class CombatStack {

    private final long fleetId;
    private final long ownerId;
    private final CombatShip ship;
    private int count;
    private double damage;
    private boolean holdFire;
    private int lost;
    private double dealt;

    public CombatStack(long fleetId, long ownerId, CombatShip ship, int count, double damage) {
        this.fleetId = fleetId;
        this.ownerId = ownerId;
        this.ship = ship;
        this.count = Math.max(0, count);
        this.damage = Math.max(0, damage);
    }

    /** Parte del fuego que le toca y recibe. */
    public double exposure() {
        return holdFire ? AutoCombatFormulas.RETREAT_EXPOSURE : 1.0;
    }

    public boolean alive() {
        return count > 0;
    }

    /** Valor de las naves que le quedan. */
    public double value() {
        return count * ship.value();
    }

    /** Suma daño al casco y quita las naves que caen; devuelve cuántas. */
    int takeHullDamage(double amount) {
        if (count <= 0 || amount <= 0) {
            return 0;
        }
        double hull = Math.max(1, ship.hull());
        damage += amount;
        int down = (int) Math.min(count, Math.floor(damage / hull + 1e-9));
        count -= down;
        damage = count == 0 ? 0 : Math.max(0, damage - down * hull);
        lost += down;
        return down;
    }

    void addDealt(double amount) {
        dealt += amount;
    }

    void startRound() {
        lost = 0;
        dealt = 0;
    }

    public long fleetId() { return fleetId; }
    public long ownerId() { return ownerId; }
    public CombatShip ship() { return ship; }
    public int count() { return count; }
    public double damage() { return damage; }
    public boolean holdFire() { return holdFire; }
    public void setHoldFire(boolean holdFire) { this.holdFire = holdFire; }
    /** Naves perdidas en la última ronda. */
    public int lost() { return lost; }
    /** Daño causado en la última ronda (a escudos y cascos). */
    public double dealt() { return dealt; }
}
