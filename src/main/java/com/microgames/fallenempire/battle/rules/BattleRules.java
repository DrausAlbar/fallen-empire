package com.microgames.fallenempire.battle.rules;

import com.microgames.fallenempire.battle.entities.SideRole;

/** Reglas fijas de la batalla y funciones auxiliares puras (sin BD). */
public final class BattleRules {

    /** Porcentajes de la flota de un grupo que se pueden comprometer en una orden. */
    public static final int[] COMMITMENT_OPTIONS = { 25, 50, 75, 100 };

    /** Tope de grupos por bando: evita subdividir sin fin. */
    public static final int MAX_GROUPS_PER_SIDE = 30;

    /** Turnos que dura como mucho una batalla: al resolver el último se decide por el casco que queda. */
    public static final int MAX_TURNS = 100;

    /**
     * Al llegar a MAX_TURNS gana quien conserve al menos 3 de casco por cada 2 del rival (TURN_LIMIT_HULL_RATIO);
     * si no, empate. Victoria provisional, hasta que haya objetivos.
     */
    public static final double TURN_LIMIT_HULL_RATIO = 1.5;

    public static final int FIRST_ZONE = 0;
    public static final int LAST_ZONE = 8;

    private BattleRules() {
    }

    public static boolean isCommitmentOption(int percent) {
        for (int option : COMMITMENT_OPTIONS) {
            if (option == percent) {
                return true;
            }
        }
        return false;
    }

    /** Mayor opción de porcentaje que no supera el máximo; 0 si el máximo es menor que la opción mínima. */
    public static int largestOptionAtMost(int maxPercent) {
        for (int i = COMMITMENT_OPTIONS.length - 1; i >= 0; i--) {
            if (COMMITMENT_OPTIONS[i] <= maxPercent) {
                return COMMITMENT_OPTIONS[i];
            }
        }
        return 0;
    }

    /** Naves que ejecutan la orden: redondeo hacia arriba, mínimo 1, nunca más que el grupo. */
    public static int shipsSent(int shipCount, int percent) {
        int sent = (shipCount * percent + 99) / 100;
        return Math.max(1, Math.min(shipCount, sent));
    }

    /** Profundidad relativa al propio bando: 0 = tu reserva ... 8 = reserva enemiga. */
    public static int depth(SideRole role, int zoneIndex) {
        return role == SideRole.ATTACKER ? zoneIndex : LAST_ZONE - zoneIndex;
    }

    /** zoneOffset positivo = hacia el enemigo: sube el índice para el atacante y lo baja para el defensor. */
    public static int destinationZone(SideRole role, int originZone, int zoneOffset) {
        return role == SideRole.ATTACKER ? originZone + zoneOffset : originZone - zoneOffset;
    }

    public static boolean isValidZone(int zoneIndex) {
        return zoneIndex >= FIRST_ZONE && zoneIndex <= LAST_ZONE;
    }
}
