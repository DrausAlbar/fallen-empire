package com.microgames.fallenempire.colony.rules;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.microgames.fallenempire.colony.catalog.ConstructionModifier;
import com.microgames.fallenempire.colony.catalog.ModifierEffect;

/**
 * Los modificadores de zona del catálogo (docs/diseno-distritos.md 5.2), leídos una vez: cuánto cambia un efecto de
 * un edificio según las zonas de su distrito. Los porcentajes de las zonas que tiene el distrito se suman; el factor
 * nunca baja de cero. Sin zonas (el distrito orbital), nada cambia.
 */
public final class ZoneModifiers {

    public static final ZoneModifiers NONE = new ZoneModifiers(Map.of());

    private final Map<String, List<ConstructionModifier>> byConstruction;

    private ZoneModifiers(Map<String, List<ConstructionModifier>> byConstruction) {
        this.byConstruction = byConstruction;
    }

    public static ZoneModifiers of(Collection<ConstructionModifier> modifiers) {
        Map<String, List<ConstructionModifier>> map = new HashMap<>();
        modifiers.forEach(m -> map.computeIfAbsent(m.getConstructionCode(), k -> new ArrayList<>()).add(m));
        return new ZoneModifiers(map);
    }

    /** Suma de los porcentajes de ese efecto para esa construcción en un distrito con esas zonas. */
    public int percent(String constructionCode, ModifierEffect effect, Collection<String> zones) {
        int sum = 0;
        for (ConstructionModifier m : byConstruction.getOrDefault(constructionCode, List.of())) {
            if (m.getEffect() == effect && zones.contains(m.getZoneCode())) {
                sum += m.getPercent();
            }
        }
        return sum;
    }

    /** El factor de ese efecto (1 = sin cambio; nunca negativo). */
    public double factor(String constructionCode, ModifierEffect effect, Collection<String> zones) {
        return factor(percent(constructionCode, effect, zones));
    }

    public static double factor(int percent) {
        return Math.max(0, 1 + percent / 100.0);
    }

    /** Los modificadores de una construcción (para enseñarlos). */
    public List<ConstructionModifier> of(String constructionCode) {
        return byConstruction.getOrDefault(constructionCode, List.of());
    }
}
