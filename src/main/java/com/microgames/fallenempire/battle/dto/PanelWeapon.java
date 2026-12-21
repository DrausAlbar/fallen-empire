package com.microgames.fallenempire.battle.dto;

/**
 * Un arma en la tarjeta grande. kind: weapon (dispara), service (bahía de servicio) o flare (bengalas: no disparan,
 * desvían misiles); role: su papel en texto. stateKind da el color (fire, reload, aim, idle, dry, service, flare).
 * track: la pista a la que dispara (null si ninguna). info: una línea para las que no disparan. Munición por nave
 * (Ammo): magazine de magazineSize en el cargador y reserve de reserveMax en la reserva (reserveMax 0: sin reserva,
 * como las bengalas). reloadTicks: lo que tarda en rellenar el cargador al vaciarse (Weapon.cooldownTurns);
 * turnsToReady: lo que le queda de esa recarga. cadence: ticks entre disparo y disparo (Weapon.cadence).
 */
public record PanelWeapon(int slot, String name, int mounts, String kind, String role, String state,
                          String stateKind, String target, int turnsToReady, String track, String info,
                          int magazine, int magazineSize, int reserve, int reserveMax, int reloadTicks,
                          double cadence) {

    /** Lleva munición que mostrar (las bahías de servicio no). */
    public boolean hasAmmo() {
        return !"service".equals(kind) && magazineSize > 0;
    }

    /** Munición que le queda en %: la reserva si la tiene; si no, el cargador. */
    public int ammoPercent() {
        if (!hasAmmo()) {
            return -1;
        }
        return reserveMax > 0 ? percentOf(reserve, reserveMax) : percentOf(magazine, magazineSize);
    }

    /** Color de la munición: ok, mid (menos del 30 %), low (menos del 10 %) o empty. */
    public String ammoLevel() {
        int p = ammoPercent();
        return p <= 0 && magazine <= 0 ? "empty" : p < 10 ? "low" : p < 30 ? "mid" : "ok";
    }

    /** La cadencia en texto: "2 por UT" (menor que 1), "1 por UT" o "1 cada 3 UT" (Ammo.shotsPerTurn). */
    public String cadenceLabel() {
        return cadenceLabel(cadence);
    }

    public static String cadenceLabel(double cadence) {
        double c = Math.max(0, Math.round(cadence * 100) / 100.0);
        if (c > 0 && c < 1) {
            return Math.max(1, (int) Math.floor(1 / c + 1e-9)) + " por UT";
        }
        if (c <= 1) {
            return "1 por UT";
        }
        String ticks = c == Math.rint(c) ? String.valueOf((long) c) : String.valueOf(c).replace('.', ',');
        return "1 cada " + ticks + " UT";
    }

    private static int percentOf(int value, int max) {
        return max <= 0 ? 0 : (int) Math.round(100.0 * Math.max(0, Math.min(value, max)) / max);
    }
}
