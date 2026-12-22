package com.microgames.fallenempire.economy.catalog;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;

/**
 * Cadena de producción del catálogo, sin base de datos: los ingredientes de cada recurso, en qué recetas se usa, su
 * profundidad real (0 si no se fabrica; si no, 1 + la de su ingrediente más profundo), todo lo que necesita aguas
 * arriba (hasta las materias primas), todo lo que depende de él aguas abajo, y si una receta cerraría un ciclo
 * (A necesita B y B necesita A: el catálogo no lo admite). Todo va por código de recurso y en orden de código.
 */
public final class ResourceGraph {

    /** Ingrediente de una receta: el recurso y su cantidad por lote (null = por definir). */
    public record Input(Resource resource, Double quantity) {
    }

    /** Recursos de una misma profundidad dentro de una cadena. */
    public record Layer(int depth, List<Resource> resources) {
    }

    private final Map<String, Resource> byCode = new TreeMap<>();
    private final Map<String, Recipe> recipeByProduct = new HashMap<>();
    private final Map<String, List<Input>> inputsByProduct = new HashMap<>();
    private final Map<String, List<Resource>> productsUsing = new HashMap<>();
    private final Map<String, Integer> depths = new HashMap<>();

    private ResourceGraph() {
    }

    public static ResourceGraph of(Collection<Resource> resources, Collection<Recipe> recipes,
                                   Collection<RecipeInput> inputs) {
        ResourceGraph g = new ResourceGraph();
        for (Resource r : resources) {
            g.byCode.put(r.getCode(), r);
        }
        for (Recipe recipe : recipes) {
            g.recipeByProduct.put(recipe.getProduct().getCode(), recipe);
        }
        List<RecipeInput> sorted = new ArrayList<>(inputs);
        sorted.sort(Comparator.comparing((RecipeInput i) -> i.getRecipe().getProduct().getCode())
                .thenComparingInt(RecipeInput::getPosition));
        for (RecipeInput in : sorted) {
            String product = in.getRecipe().getProduct().getCode();
            g.inputsByProduct.computeIfAbsent(product, k -> new ArrayList<>())
                    .add(new Input(in.getResource(), in.getQuantity()));
            List<Resource> users = g.productsUsing.computeIfAbsent(in.getResource().getCode(), k -> new ArrayList<>());
            Resource p = in.getRecipe().getProduct();
            if (users.stream().noneMatch(u -> u.getCode().equals(p.getCode()))) {
                users.add(p);
            }
        }
        g.productsUsing.values().forEach(list -> list.sort(Comparator.comparing(Resource::getCode)));
        return g;
    }

    /** Todos los recursos, por código. */
    public List<Resource> resources() {
        return List.copyOf(byCode.values());
    }

    public Optional<Resource> find(String code) {
        return Optional.ofNullable(byCode.get(code));
    }

    public Optional<Recipe> recipeOf(String code) {
        return Optional.ofNullable(recipeByProduct.get(code));
    }

    /** Ingredientes de su receta, en su orden (vacío si no se fabrica). */
    public List<Input> inputsOf(String code) {
        return inputsByProduct.getOrDefault(code, List.of());
    }

    /** Recursos cuya receta lo usa como ingrediente, por código. */
    public List<Resource> usedIn(String code) {
        return productsUsing.getOrDefault(code, List.of());
    }

    /** Profundidad real: 0 si no tiene receta; si no, 1 + la de su ingrediente más profundo. */
    public int depth(String code) {
        return depth(code, new HashSet<>());
    }

    private int depth(String code, Set<String> visiting) {
        Integer known = depths.get(code);
        if (known != null) {
            return known;
        }
        if (!visiting.add(code)) {
            return 0; // ciclo: no debería existir (lo impide wouldCreateCycle); cortarlo aquí evita un bucle
        }
        int deepest = -1;
        for (Input in : inputsOf(code)) {
            deepest = Math.max(deepest, depth(in.resource().getCode(), visiting));
        }
        visiting.remove(code);
        int d = deepest < 0 ? 0 : deepest + 1;
        depths.put(code, d);
        return d;
    }

    /** Todo lo que hace falta aguas arriba para fabricarlo (sin él mismo), por capas de profundidad, de mayor a menor. */
    public List<Layer> upstream(String code) {
        Set<String> seen = new HashSet<>();
        collectUpstream(code, seen);
        seen.remove(code);
        return layers(seen, true);
    }

    /** Materias primas de su cadena: lo que necesita aguas arriba y no se fabrica (profundidad 0). */
    public List<Resource> rawMaterials(String code) {
        Set<String> seen = new HashSet<>();
        collectUpstream(code, seen);
        seen.remove(code);
        return seen.stream().filter(c -> inputsOf(c).isEmpty()).sorted().map(byCode::get).toList();
    }

    /** Todo lo que lo necesita aguas abajo (directa o indirectamente), por capas de profundidad, de menor a mayor. */
    public List<Layer> downstream(String code) {
        Set<String> seen = new HashSet<>();
        collectDownstream(code, seen);
        seen.remove(code);
        return layers(seen, false);
    }

    /**
     * ¿Darle a este recurso una receta con estos ingredientes cerraría un ciclo? Sí si un ingrediente es él mismo o
     * ya lo necesita (directa o indirectamente) para fabricarse.
     */
    public boolean wouldCreateCycle(String productCode, Collection<String> ingredientCodes) {
        for (String ingredient : ingredientCodes) {
            if (ingredient.equals(productCode) || needs(ingredient, productCode, new HashSet<>())) {
                return true;
            }
        }
        return false;
    }

    /** Ciclos que haya en el catálogo (cada uno, la lista de códigos que lo forman). Debería estar vacío. */
    public List<List<String>> cycles() {
        List<List<String>> found = new ArrayList<>();
        Set<String> done = new HashSet<>();
        for (String code : byCode.keySet()) {
            findCycles(code, new LinkedHashMap<>(), done, found);
        }
        return found;
    }

    // ---------- Piezas ----------

    /** ¿{@code code} necesita {@code target} aguas arriba? */
    private boolean needs(String code, String target, Set<String> visited) {
        if (!visited.add(code)) {
            return false;
        }
        for (Input in : inputsOf(code)) {
            String c = in.resource().getCode();
            if (c.equals(target) || needs(c, target, visited)) {
                return true;
            }
        }
        return false;
    }

    private void collectUpstream(String code, Set<String> seen) {
        if (!seen.add(code)) {
            return;
        }
        for (Input in : inputsOf(code)) {
            collectUpstream(in.resource().getCode(), seen);
        }
    }

    private void collectDownstream(String code, Set<String> seen) {
        if (!seen.add(code)) {
            return;
        }
        for (Resource user : usedIn(code)) {
            collectDownstream(user.getCode(), seen);
        }
    }

    private List<Layer> layers(Set<String> codes, boolean deepestFirst) {
        Comparator<Integer> order = deepestFirst ? Comparator.reverseOrder() : Comparator.naturalOrder();
        Map<Integer, List<Resource>> byDepth = new TreeMap<>(order);
        codes.stream().sorted().forEach(c -> byDepth.computeIfAbsent(depth(c), k -> new ArrayList<>()).add(byCode.get(c)));
        List<Layer> out = new ArrayList<>();
        byDepth.forEach((d, list) -> out.add(new Layer(d, List.copyOf(list))));
        return out;
    }

    private void findCycles(String code, LinkedHashMap<String, Boolean> path, Set<String> done,
                            List<List<String>> found) {
        if (done.contains(code)) {
            return;
        }
        if (path.containsKey(code)) {
            List<String> cycle = new ArrayList<>();
            boolean in = false;
            for (String c : path.keySet()) {
                in = in || c.equals(code);
                if (in) {
                    cycle.add(c);
                }
            }
            found.add(cycle);
            return;
        }
        path.put(code, true);
        for (Input input : inputsOf(code)) {
            findCycles(input.resource().getCode(), path, done, found);
        }
        path.remove(code);
        done.add(code);
    }
}
