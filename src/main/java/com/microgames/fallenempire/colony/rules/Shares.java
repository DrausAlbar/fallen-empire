package com.microgames.fallenempire.colony.rules;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

/** Lectura y escritura de los textos "CODIGO=valor;CODIGO=valor" de los edificios (reparto y avance de lotes). */
public final class Shares {

    private Shares() {
    }

    public static Map<String, Double> parse(String text) {
        Map<String, Double> out = new LinkedHashMap<>();
        if (text == null || text.isBlank()) {
            return out;
        }
        for (String part : text.split(";")) {
            String[] kv = part.split("=", 2);
            if (kv.length == 2) {
                try {
                    out.put(kv[0].strip(), Double.parseDouble(kv[1].strip()));
                } catch (NumberFormatException e) {
                    // un valor roto se ignora
                }
            }
        }
        return out;
    }

    public static String format(Map<String, Double> values) {
        return values.entrySet().stream().filter(e -> e.getValue() != 0)
                .map(e -> e.getKey() + "=" + String.format(Locale.ROOT, "%.4f", e.getValue())
                        .replaceAll("0+$", "").replaceAll("\\.$", ""))
                .collect(Collectors.joining(";"));
    }

    /**
     * Fracción de la producción de cada receta: lo escrito, normalizado a 1, solo para las recetas que existen; sin
     * nada escrito (o todo a 0), a partes iguales.
     */
    public static Map<String, Double> fractions(String allocation, List<String> recipeCodes) {
        Map<String, Double> written = parse(allocation);
        Map<String, Double> out = new LinkedHashMap<>();
        double total = 0;
        for (String code : recipeCodes) {
            double v = Math.max(0, written.getOrDefault(code, 0.0));
            out.put(code, v);
            total += v;
        }
        if (total <= 0) {
            out.replaceAll((k, v) -> recipeCodes.isEmpty() ? 0 : 1.0 / recipeCodes.size());
            return out;
        }
        double t = total;
        out.replaceAll((k, v) -> v / t);
        return out;
    }
}