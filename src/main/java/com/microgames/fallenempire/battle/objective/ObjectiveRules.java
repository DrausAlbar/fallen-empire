package com.microgames.fallenempire.battle.objective;

import com.microgames.fallenempire.battle.rules.BattleRules;

/**
 * Objetivo de la batalla: una zona (en la Partida normal, Tierra de nadie).
 * <ul>
 *   <li>La controla el bando que tiene en ella más firma de grupos parados durante captureTicks ticks seguidos
 *       (ZoneControl, Capture). El control se mantiene aunque la zona se vacíe, hasta que el rival la toma.</li>
 *   <li>Al cerrar cada ronda, el bando que no la controla pierde moraleLossPerRound de moral (MoraleDrain).</li>
 *   <li>Un bando con la moral a 0 pierde la batalla (Morale.broken, BattleEndReason.MORALE).</li>
 * </ul>
 * Los valores de cada batalla vienen de su tipo de partida (ObjectiveSettings); estas constantes son los de la
 * Partida normal.
 */
public final class ObjectiveRules {

    /** Zona del objetivo en la Partida normal: Tierra de nadie, la central del eje (NO_MANS_LAND). */
    public static final int OBJECTIVE_ZONE = (BattleRules.FIRST_ZONE + BattleRules.LAST_ZONE) / 2;

    /** Ticks seguidos con más firma en la zona para tomar el control en la Partida normal: una ronda. */
    public static final int CAPTURE_TICKS = BattleRules.TICKS_PER_ROUND;

    /** Moral con la que empieza cada bando en la Partida normal. */
    public static final double START_MORALE = 100;

    /** Moral que pierde, al cerrar cada ronda, el bando sin el objetivo si el rival lo tiene (Partida normal). */
    public static final double MORALE_LOSS_PER_ROUND = 10;

    private ObjectiveRules() {
    }

    /** El tick cierra una ronda (el último de sus TICKS_PER_ROUND). */
    public static boolean closesRound(int tick) {
        return tick > 0 && tick % BattleRules.TICKS_PER_ROUND == 0;
    }
}
