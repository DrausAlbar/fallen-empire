package com.microgames.fallenempire.colony.rules;

import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Los grupos de trabajadores de un edificio entre sus recetas: cada grupo trabaja en una. Si el jugador los ha puesto a
 * mano, los que puso (si ahora trabajan menos, en proporción); si no, solos: uno a cada receta que la colonia puede
 * fabricar, vuelta tras vuelta, empezando por la especializada y después por el producto que menos grupos tiene en la
 * colonia y menos queda en el almacén. Pura.
 */
public final class RecipeCrews {

    /**
     * Una receta del edificio; {@code workable}: si la colonia puede reunir sus ingredientes ({@link #reachable});
     * {@code stock}: lo que hay en el almacén de su producto.
     */
    public record Task(String code, String product, boolean workable, boolean specialized, double stock) {
    }

    /** Una receta de la colonia para saber qué puede fabricar: lo que gasta y lo que da. */
    public record Chain(List<String> ingredients, List<String> products) {
    }

    private RecipeCrews() {
    }

    /**
     * Los grupos de cada receta, en el orden de la lista. {@code manual}: lo que ha puesto el jugador (CODIGO=grupos), o
     * vacío; {@code busy}: grupos de la colonia que ya hacen cada producto, a los que se suman estos.
     */
    public static Map<String, Integer> assign(int groups, String manual, List<Task> tasks, Map<String, Integer> busy) {
        Map<String, Integer> out = new LinkedHashMap<>();
        tasks.forEach(t -> out.put(t.code(), 0));
        if (tasks.isEmpty() || groups <= 0) {
            return out;
        }
        if (isManual(manual, tasks)) {
            byHand(groups, manual, out);
            tasks.forEach(t -> busy.merge(t.product(), out.get(t.code()), Integer::sum));
        } else {
            automatic(groups, tasks, busy, out);
        }
        return out;
    }

    private static boolean isManual(String manual, List<Task> tasks) {
        Map<String, Double> written = Shares.parse(manual);
        return tasks.stream().anyMatch(t -> written.getOrDefault(t.code(), 0.0) > 0);
    }

    /** En proporción a lo escrito, en grupos enteros: los que sobran al redondear, a los restos mayores. */
    private static void byHand(int groups, String manual, Map<String, Integer> out) {
        Map<String, Double> rest = new HashMap<>();
        int left = groups;
        for (var e : Shares.fractions(manual, List.copyOf(out.keySet())).entrySet()) {
            double exact = e.getValue() * groups;
            int whole = (int) Math.floor(exact + 1e-9);
            out.put(e.getKey(), whole);
            rest.put(e.getKey(), exact - whole);
            left -= whole;
        }
        out.keySet().stream().sorted(Comparator.comparingDouble((String c) -> -rest.get(c))
                .thenComparing(Comparator.naturalOrder())).limit(Math.max(0, left)).toList()
                .forEach(c -> out.merge(c, 1, Integer::sum));
    }

    private static void automatic(int groups, List<Task> tasks, Map<String, Integer> busy, Map<String, Integer> out) {
        List<Task> workable = tasks.stream().filter(Task::workable).toList();
        List<Task> open = workable.isEmpty() ? tasks : workable;
        Comparator<Task> next = Comparator.comparingInt((Task t) -> out.get(t.code()))
                .thenComparing(t -> !t.specialized())
                .thenComparingInt(t -> busy.getOrDefault(t.product(), 0))
                .thenComparingDouble(Task::stock)
                .thenComparing(Task::code);
        for (int i = 0; i < groups; i++) {
            Task t = open.stream().min(next).orElseThrow();
            out.merge(t.code(), 1, Integer::sum);
            busy.merge(t.product(), 1, Integer::sum);
        }
    }

    /** Lo que la colonia puede tener: lo que ya tiene o extrae y lo que sale, paso a paso, de recetas con todo a mano. */
    public static Set<String> reachable(Collection<String> start, List<Chain> chains) {
        Set<String> out = new HashSet<>(start);
        boolean grown = true;
        while (grown) {
            grown = false;
            for (Chain c : chains) {
                if (out.containsAll(c.ingredients())) {
                    grown |= out.addAll(c.products());
                }
            }
        }
        return out;
    }
}
