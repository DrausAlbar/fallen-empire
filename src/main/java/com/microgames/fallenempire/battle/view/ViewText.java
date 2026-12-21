package com.microgames.fallenempire.battle.view;

import java.util.Locale;

import com.microgames.fallenempire.battle.rules.BattleRules;

/** Formato de números y duraciones de la vista de batalla. */
public final class ViewText {

    private ViewText() {
    }

    /** Duración para el jugador, en UT. */
    public static String turnsLabel(int turns) {
        return BattleRules.ut(turns);
    }

    /** Número con hasta dos decimales y coma decimal (1,5; 0,25; 120). */
    public static String decimal(double v) {
        if (Math.abs(v - Math.rint(v)) < 1e-9) {
            return String.valueOf((long) Math.rint(v));
        }
        String s = String.format(Locale.ROOT, "%.2f", v);
        s = s.replaceAll("0+$", "").replaceAll("\\.$", "");
        return s.replace('.', ',');
    }
}
