package com.microgames.fallenempire.fleet.rules;

import java.time.Duration;
import java.time.Instant;

import com.microgames.fallenempire.game.rules.ImperialCalendar;

/**
 * Jugador inactivo (docs/plan-colonias.md 9.4, P13): tras {@link #INACTIVE_AFTER_CYCLES} ciclos de juego sin abrir la
 * partida, sus flotas pasan a la postura {@link #DEFENSIVE}. Si vuelve, deja de estar inactivo (las posturas se quedan
 * como estén). Si no vuelve, pasará a pirata (fase 10). Puras.
 */
public final class InactivityRules {

    public static final int INACTIVE_AFTER_CYCLES = 2;
    public static final FleetStance DEFENSIVE = FleetStance.RETREAT;

    private InactivityRules() {
    }

    /**
     * Segundo de juego de un instante real, contando hacia atrás desde el último ajuste del reloj si es anterior
     * (Game.currentGameSeconds no retrocede). Nunca antes de 0; null cuenta como 0.
     */
    public static long gameSecondsAt(long clockGameSeconds, Instant clockRealAt, double speedFactor, Instant at) {
        if (at == null || clockRealAt == null) {
            return 0;
        }
        long millis = Duration.between(clockRealAt, at).toMillis();
        return Math.max(0, clockGameSeconds + (long) (millis / 1000.0 * speedFactor));
    }

    public static boolean inactive(long nowGameSeconds, long lastSeenGameSeconds) {
        return nowGameSeconds - lastSeenGameSeconds >= INACTIVE_AFTER_CYCLES * ImperialCalendar.CYCLE_SECONDS;
    }
}