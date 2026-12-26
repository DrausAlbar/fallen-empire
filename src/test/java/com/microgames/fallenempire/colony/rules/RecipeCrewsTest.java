package com.microgames.fallenempire.colony.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;

/** Los trabajadores de un edificio entre sus recetas. */
class RecipeCrewsTest {

    private static RecipeCrews.Task task(String code, boolean workable, double stock) {
        return new RecipeCrews.Task(code, "P" + code, workable, false, stock);
    }

    private final List<RecipeCrews.Task> three = List.of(task("A", true, 50), task("B", false, 0), task("C", true, 5));

    @Test
    void automaticOnesGoWhereTheColonyCanWorkStartingWithTheScarcest() {
        assertEquals(Map.of("A", 0, "B", 0, "C", 1), RecipeCrews.assign(1, "", three, new HashMap<>()));
        assertEquals(Map.of("A", 2, "B", 0, "C", 3), RecipeCrews.assign(5, "", three, new HashMap<>()));
        assertEquals(Map.of("A", 1, "B", 0, "C", 0), RecipeCrews.assign(1, "", three, new HashMap<>(Map.of("PC", 1))),
                "otro edificio ya fabrica C");
    }

    @Test
    void withNothingWorkableTheyStillTakeAPlace() {
        assertEquals(Map.of("A", 1, "B", 1),
                RecipeCrews.assign(2, "", List.of(task("A", false, 0), task("B", false, 0)), new HashMap<>()));
    }

    @Test
    void theSpecializedRecipeGoesFirst() {
        var special = new RecipeCrews.Task("A", "PA", true, true, 1000);
        assertEquals(Map.of("A", 1, "C", 0), RecipeCrews.assign(1, "", List.of(special, task("C", true, 0)),
                new HashMap<>()));
    }

    @Test
    void whatThePlayerSetsIsKeptAndShrinksInProportion() {
        Map<String, Integer> busy = new HashMap<>();
        assertEquals(Map.of("A", 1, "B", 3, "C", 0), RecipeCrews.assign(4, "A=1;B=3", three, busy));
        assertEquals(3, busy.get("PB"), "los demás edificios lo tienen en cuenta");
        assertEquals(Map.of("A", 1, "B", 1, "C", 0), RecipeCrews.assign(2, "A=1;B=3", three, new HashMap<>()));
        assertEquals(Map.of("A", 0, "B", 0, "C", 0), RecipeCrews.assign(0, "A=1;B=3", three, new HashMap<>()));
        assertEquals(Map.of("A", 3, "B", 2, "C", 0), RecipeCrews.assign(5, "A=60;B=40", three, new HashMap<>()),
                "los porcentajes de antes valen como proporción");
    }

    @Test
    void reachableFollowsTheChainOfRecipes() {
        List<RecipeCrews.Chain> chains = List.of(new RecipeCrews.Chain(List.of("placas"), List.of("piezas")),
                new RecipeCrews.Chain(List.of("mena", "carbono"), List.of("acero", "escoria")),
                new RecipeCrews.Chain(List.of("acero"), List.of("placas")),
                new RecipeCrews.Chain(List.of("bauxita"), List.of("aluminio")));
        assertEquals(Set.of("mena", "carbono", "acero", "escoria", "placas", "piezas"),
                RecipeCrews.reachable(List.of("mena", "carbono"), chains));
    }
}
