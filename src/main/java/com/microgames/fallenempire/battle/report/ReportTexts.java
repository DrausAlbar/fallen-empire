package com.microgames.fallenempire.battle.report;

import com.microgames.fallenempire.battle.entities.BattleEndReason;
import com.microgames.fallenempire.battle.entities.SideRole;
import com.microgames.fallenempire.battle.orders.OrderRejection;

/** Textos comunes del informe. */
final class ReportTexts {

    private ReportTexts() {
    }

    /** "1 nave", "3 naves". */
    static String ships(int n) {
        return n + (n == 1 ? " nave" : " naves");
    }

    /** Un grupo con su clase si se conoce: "K07 (Crucero)". */
    static String withClass(String name, String className) {
        return className == null ? name : name + " (" + className + ")";
    }

    static String rejection(String code) {
        try {
            return OrderRejection.valueOf(code).getMessage();
        } catch (IllegalArgumentException e) {
            return code;
        }
    }

    static String endReason(BattleEndReason reason) {
        return switch (reason) {
            case GOAL_ACHIEVED -> "objetivo cumplido";
            case MORALE -> "moral agotada";
            case ANNIHILATION -> "aniquilación";
            case SUPPLIES -> "sin suministros";
            case TURN_LIMIT -> "límite de tiempo";
        };
    }

    /** Final de la batalla para quien lee: "La batalla ha terminado (aniquilación): victoria." */
    static String result(BattleEndReason reason, SideRole winner, SideRole viewer) {
        String outcome = winner == null ? "empate" : (winner == viewer ? "victoria" : "derrota");
        return "La batalla ha terminado (" + endReason(reason) + "): " + outcome + ".";
    }
}
