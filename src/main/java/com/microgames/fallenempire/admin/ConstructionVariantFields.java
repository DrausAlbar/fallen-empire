package com.microgames.fallenempire.admin;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.microgames.fallenempire.colony.catalog.ConstructionModifier;
import com.microgames.fallenempire.colony.catalog.ModifierEffect;

/**
 * Los campos de variante de una construcción en la herramienta (docs/diseno-distritos.md 5): dónde no va,
 * si lo que genera depende del sol, si trabaja al aire libre, si gasta las reservas de infraestructura, lo que suma a su distrito, coproducto de extracción, recurso del entorno y modificadores. Lee y valida el formulario; los campos
 * que el formulario no trae (marcas {@code solarShown}, {@code openAirShown}, {@code usesReservesShown}, {@code modifiersShown}) se dejan como estaban.
 */
final class ConstructionVariantFields {

    static final double MAX_COPRODUCT_RATIO = 10;
    static final int MAX_DISTRICT_PRODUCTION = 200;
    static final String SOLAR_SHOWN = "solarShown";
    static final String OPEN_AIR_SHOWN = "openAirShown";
    static final String USES_RESERVES_SHOWN = "usesReservesShown";
    static final String MODIFIERS_SHOWN = "modifiersShown";

    private ConstructionVariantFields() {
    }

    /** Los valores leídos; {@code modifiers} es nulo si el formulario no los trae (no se tocan). */
    record Values(String excludedZones, Boolean solar, Boolean openAir, Boolean usesReserves, String coproduct, double coproductRatio, String ambientResource,
                  Integer districtProduction, List<ConstructionModifier> modifiers) {
    }

    /** Clave de un modificador en el formulario y en la fila: {@code EFECTO_ZONA}. */
    static String key(ModifierEffect effect, String zone) {
        return effect.name() + "_" + zone;
    }

    /** Los modificadores de una construcción, por clave, para la fila de la página. */
    static Map<String, Integer> byKey(Collection<ConstructionModifier> modifiers) {
        Map<String, Integer> out = new LinkedHashMap<>();
        modifiers.forEach(m -> out.put(key(m.getEffect(), m.getZoneCode()), m.getPercent()));
        return out;
    }

    static Values read(String code, Map<String, String> form, List<String> zones, Set<String> goods,
                       String requiredZones, boolean extraction, List<String> errors) {
        String excluded = String.join(",", zones.stream().filter(z -> form.containsKey("exzone_" + z)).toList());
        List<String> required = List.of(requiredZones.split(","));
        if (zones.stream().anyMatch(z -> form.containsKey("exzone_" + z) && required.contains(z))) {
            errors.add("Un clima, una característica o un terreno no puede ser a la vez requerido y excluido.");
        }
        Boolean solar = form.containsKey(SOLAR_SHOWN) ? checked(form.get("solar")) : null;
        Boolean openAir = form.containsKey(OPEN_AIR_SHOWN) ? checked(form.get("openAir")) : null;
        Boolean usesReserves = form.containsKey(USES_RESERVES_SHOWN) ? checked(form.get("usesReserves")) : null;
        String coproduct = form.getOrDefault("extractionCoproduct", "").trim();
        double ratio = 0;
        if (!coproduct.isEmpty()) {
            if (!goods.contains(coproduct)) {
                errors.add("El coproducto de extracción debe ser una mercancía del catálogo.");
            }
            if (!extraction) {
                errors.add("Solo las de extracción llevan coproducto de extracción.");
            }
            ratio = ratio(form.getOrDefault("extractionCoproductRatio", ""), errors);
        }
        String ambient = ambientResource(form, goods, extraction, errors);
        List<ConstructionModifier> modifiers = form.containsKey(MODIFIERS_SHOWN) ? modifiers(code, form, zones, errors)
                : null;
        return new Values(excluded, solar, openAir, usesReserves, coproduct, ratio, ambient, districtProduction(form, errors),
                modifiers);
    }

    /** El recurso que saca del entorno, sin yacimiento, o vacío; nulo si el formulario no lo trae. */
    private static String ambientResource(Map<String, String> form, Set<String> goods, boolean extraction,
                                          List<String> errors) {
        String raw = form.get("ambientResource");
        if (raw == null) {
            return null;
        }
        String code = raw.trim();
        if (!code.isEmpty() && !goods.contains(code)) {
            errors.add("El recurso del entorno debe ser una mercancía del catálogo.");
        }
        if (!code.isEmpty() && !extraction) {
            errors.add("Solo las de extracción sacan un recurso del entorno.");
        }
        return code;
    }

    /** Lo que suma a la producción de su distrito (%), o nulo si el formulario no lo trae. */
    private static Integer districtProduction(Map<String, String> form, List<String> errors) {
        String raw = form.get("districtProduction");
        if (raw == null) {
            return null;
        }
        try {
            int v = Integer.parseInt(raw.trim());
            if (v < 0 || v > MAX_DISTRICT_PRODUCTION) {
                errors.add("Producción de su distrito: entre 0 y " + MAX_DISTRICT_PRODUCTION + " %.");
            }
            return v;
        } catch (NumberFormatException e) {
            errors.add("Producción de su distrito: un número entero.");
            return null;
        }
    }

    private static boolean checked(String v) {
        return "on".equals(v) || "true".equals(v);
    }

    private static double ratio(String raw, List<String> errors) {
        try {
            double v = Double.parseDouble(raw.trim().replace(',', '.'));
            if (!(v > 0 && v <= MAX_COPRODUCT_RATIO)) {
                errors.add("Coproducto por unidad extraída: más de 0 y como mucho " + (int) MAX_COPRODUCT_RATIO + ".");
            }
            return v;
        } catch (NumberFormatException e) {
            errors.add("Coproducto por unidad extraída: un número.");
            return 0;
        }
    }

    /** Las casillas {@code mod_EFECTO_ZONA} con un porcentaje distinto de 0 (vacía = sin modificador). */
    private static List<ConstructionModifier> modifiers(String code, Map<String, String> form, List<String> zones,
                                                        List<String> errors) {
        List<ConstructionModifier> out = new ArrayList<>();
        for (ModifierEffect e : ModifierEffect.values()) {
            for (String z : zones) {
                String raw = form.getOrDefault("mod_" + key(e, z), "").trim();
                if (raw.isEmpty()) {
                    continue;
                }
                try {
                    int p = Integer.parseInt(raw);
                    if (p < ConstructionModifier.MIN_PERCENT || p > ConstructionModifier.MAX_PERCENT) {
                        errors.add("Modificador de " + z + " (" + e.getLabel() + "): entre "
                                + ConstructionModifier.MIN_PERCENT + " y " + ConstructionModifier.MAX_PERCENT + " %.");
                    } else if (p != 0) {
                        out.add(new ConstructionModifier(code, z, e, p));
                    }
                } catch (NumberFormatException ex) {
                    errors.add("Modificador de " + z + " (" + e.getLabel() + "): un número entero.");
                }
            }
        }
        return out;
    }
}
