package com.microgames.fallenempire.admin;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import com.microgames.fallenempire.colony.catalog.ConstructionCategory;
import com.microgames.fallenempire.economy.catalog.ResourceTier;

/**
 * El árbol de enlaces de la pestaña Construcciones: categoría → nivel de lo que produce (T0…T4) → edificios. Las categorías
 * que no producen recursos no tienen niveles. Pura.
 */
final class ConstructionTree {

    private ConstructionTree() {
    }

    /** Un edificio por colocar; {@code tier} nulo si no produce ningún recurso. */
    record Entry(String code, String name, ConstructionCategory category, ResourceTier tier) {
    }

    /** Una categoría con sus niveles; {@code count}: sus edificios. */
    record Branch(String label, String icon, int count, List<Level> levels) {
    }

    /** Los edificios de un nivel ({@code label} vacío: sin nivel). */
    record Level(String label, List<Entry> entries) {
    }

    /** Las categorías con algún edificio, en el orden de {@link ConstructionCategory}. */
    static List<Branch> of(List<Entry> entries) {
        Map<ConstructionCategory, List<Entry>> byCategory = new EnumMap<>(ConstructionCategory.class);
        entries.forEach(e -> byCategory.computeIfAbsent(e.category(), k -> new ArrayList<>()).add(e));
        List<Branch> out = new ArrayList<>();
        byCategory.forEach((category, list) -> out.add(new Branch(category.getLabel(), category.getIcon(), list.size(),
                levels(list))));
        return out;
    }

    private static List<Level> levels(List<Entry> entries) {
        Map<String, List<Entry>> byTier = new TreeMap<>();
        entries.stream().sorted(Comparator.comparing(Entry::code)).forEach(e -> byTier
                .computeIfAbsent(e.tier() == null ? "" : e.tier().getLabel(), k -> new ArrayList<>()).add(e));
        List<Level> out = new ArrayList<>();
        byTier.forEach((label, list) -> out.add(new Level(label, list)));
        return out;
    }

    /** El nivel que más se repite entre los productos de un edificio (con empate, el más bajo); nulo sin productos. */
    static ResourceTier mainTier(List<ResourceTier> products) {
        Map<ResourceTier, Integer> count = new EnumMap<>(ResourceTier.class);
        products.forEach(t -> count.merge(t, 1, Integer::sum));
        ResourceTier best = null;
        for (Map.Entry<ResourceTier, Integer> e : count.entrySet()) {
            if (best == null || e.getValue() > count.get(best)) {
                best = e.getKey();
            }
        }
        return best;
    }
}
