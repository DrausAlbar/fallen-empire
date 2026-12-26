package com.microgames.fallenempire.warfare.rules;

import com.microgames.fallenempire.game.rules.ImperialCalendar;

/**
 * Paz al empezar y protección de novato (docs/plan-colonias.md 7.6), si la protección de la partida las da
 * ({@link ProtectionPolicy#shields()}). Un imperio protegido no abre encuentros ni es atacado, no intercepta ni es
 * interceptado, y sus colonias no se pueden asediar. Durante la paz nadie combate ni asedia. El novato pierde su
 * protección al declarar un asedio. Puras.
 */
public final class ShieldRules {

    public static final String PEACE = "Periodo de paz: aún no se puede asediar.";
    public static final String TARGET_SHIELDED = "Ese Dominio está bajo protección de novato.";

    private ShieldRules() {
    }

    /** Segundo de juego en que acaba la paz del principio. */
    public static long peaceEnds(int peaceCycles) {
        return Math.max(0, peaceCycles) * ImperialCalendar.CYCLE_SECONDS;
    }

    /** Si la partida está en su paz del principio. */
    public static boolean peace(ProtectionPolicy policy, long now, int peaceCycles) {
        return policy.shields() && now < peaceEnds(peaceCycles);
    }

    /** Si un imperio está protegido ahora: por la paz o por su protección de novato. */
    public static boolean shielded(ProtectionPolicy policy, long now, int peaceCycles, long protectedUntil) {
        return peace(policy, now, peaceCycles) || (policy.shields() && now < protectedUntil);
    }
}