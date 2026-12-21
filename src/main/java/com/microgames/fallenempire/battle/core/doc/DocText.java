package com.microgames.fallenempire.battle.core.doc;

import java.util.List;
import java.util.Locale;

/** Piezas para escribir las fichas de mecánicas (DocSection): números con coma, porcentajes, reglas y secciones. */
public final class DocText {

    private DocText() {
    }

    /** Número con hasta dos decimales y coma decimal. */
    public static String num(double v) {
        if (Math.abs(v - Math.rint(v)) < 1e-9) {
            return String.valueOf((long) Math.rint(v));
        }
        return String.format(Locale.ROOT, "%.2f", v).replaceAll("0+$", "").replaceAll("\\.$", "").replace('.', ',');
    }

    /** Fracción como porcentaje con un decimal como mucho (0,125 → "12,5 %"). */
    public static String pct(double fraction) {
        return num(Math.round(fraction * 1000) / 10.0) + " %";
    }

    public static DocSection section(String id, String icon, String title, String text, List<DocRule> rules,
                                     List<String> steps) {
        return new DocSection(id, icon, title, text, rules, steps == null ? List.of() : steps);
    }

    public static DocRule rule(String name, String value, String note) {
        return new DocRule(name, value, note);
    }
}
