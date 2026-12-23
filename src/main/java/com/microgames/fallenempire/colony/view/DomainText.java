package com.microgames.fallenempire.colony.view;

import com.microgames.fallenempire.economy.catalog.ResourceUnit;

/**
 * Textos de cifras de la web de colonias: números con el separador de miles de la norma española (desde 10 000, con
 * espacio duro; "8900" va junto), cuentas con su singular o plural y la abreviatura de cada unidad. Puras.
 */
public final class DomainText {

    /** A partir de cuántas cifras se separan los miles (la norma deja juntos los números de cuatro cifras). */
    static final int GROUP_FROM_DIGITS = 5;
    /** Espacio duro: el número no se parte al final de una línea. */
    static final char THOUSANDS = '\u00A0';

    private DomainText() {
    }

    /** 12400 → "12 400"; 8900 → "8900"; −15300 → "−15 300". */
    public static String number(long value) {
        String digits = Long.toString(Math.abs(value));
        StringBuilder out = new StringBuilder();
        if (digits.length() < GROUP_FROM_DIGITS) {
            out.append(digits);
        } else {
            int first = digits.length() % 3 == 0 ? 3 : digits.length() % 3;
            out.append(digits, 0, first);
            for (int i = first; i < digits.length(); i += 3) {
                out.append(THOUSANDS).append(digits, i, i + 3);
            }
        }
        return value < 0 ? "−" + out : out.toString();
    }

    /** Número con signo: "+12", "−3", "0". */
    public static String signed(long value) {
        return value > 0 ? "+" + number(value) : number(value);
    }

    /** "1 colonia", "3 colonias", "0 colonias". */
    public static String count(long value, String singular, String plural) {
        return number(value) + " " + (value == 1 ? singular : plural);
    }

    /** Abreviatura de la unidad tras una cantidad: t, u o pt. */
    public static String unit(ResourceUnit unit) {
        if (unit == null) {
            return "u";
        }
        return switch (unit) {
            case TON -> "t";
            case UNIT -> "u";
            case POINT -> "pt";
        };
    }
}
