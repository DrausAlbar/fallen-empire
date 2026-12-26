package com.microgames.fallenempire.economy.catalog;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

/**
 * Cadena de producción de un catálogo pequeño:
 * agua y mena (sin receta) → metal (mena + agua) → pieza (metal + agua) → máquina (pieza + metal).
 */
class ResourceGraphTest {

    private final List<Resource> resources = new ArrayList<>();
    private final List<Recipe> recipes = new ArrayList<>();
    private final List<RecipeInput> inputs = new ArrayList<>();

    private final Resource water = resource("RES000", "Agua");
    private final Resource ore = resource("RES001", "Mena");
    private final Resource metal = resource("RES002", "Metal");
    private final Resource part = resource("RES003", "Pieza");
    private final Resource machine = resource("RES004", "Máquina");

    ResourceGraphTest() {
        recipe(metal, ore, water);
        recipe(part, metal, water);
        recipe(machine, part, metal);
    }

    @Test
    void profundidadEsUnoMasLaDelIngredienteMasProfundo() {
        ResourceGraph g = graph();
        assertEquals(0, g.depth("RES000"));
        assertEquals(1, g.depth("RES002"));
        assertEquals(2, g.depth("RES003"));
        assertEquals(3, g.depth("RES004"), "máquina: pieza (2) + 1, aunque también use metal (1)");
    }

    @Test
    void ingredientesEnSuOrdenYRecetasQueLoUsan() {
        ResourceGraph g = graph();
        assertEquals(List.of("RES003", "RES002"), codes(g.inputsOf("RES004").stream().map(ResourceGraph.Input::resource).toList()));
        assertEquals(List.of("RES003", "RES004"), codes(g.usedIn("RES002")));
        assertEquals(List.of("RES002", "RES003"), codes(g.usedIn("RES000")));
        assertTrue(g.usedIn("RES004").isEmpty());
        assertTrue(g.inputsOf("RES001").isEmpty());
    }

    @Test
    void cadenaCompletaHaciaArribaYHaciaAbajo() {
        ResourceGraph g = graph();
        List<ResourceGraph.Layer> up = g.upstream("RES004");
        assertEquals(List.of(2, 1, 0), up.stream().map(ResourceGraph.Layer::depth).toList(), "de más profunda a menos");
        assertEquals(List.of("RES003"), codes(up.get(0).resources()));
        assertEquals(List.of("RES000", "RES001"), codes(up.get(2).resources()));
        assertEquals(List.of("RES000", "RES001"), codes(g.rawMaterials("RES004")));

        List<ResourceGraph.Layer> down = g.downstream("RES001");
        assertEquals(List.of(1, 2, 3), down.stream().map(ResourceGraph.Layer::depth).toList());
        assertEquals(List.of("RES004"), codes(down.get(2).resources()));
        assertTrue(g.upstream("RES000").isEmpty());
        assertTrue(g.downstream("RES004").isEmpty());
    }

    @Test
    void unRecursoExtraibleConRecetaSigueSiendoMateriaPrima() {
        // La mena también se puede fabricar con agua (como el vegetal en la granja hidropónica), pero se extrae.
        ore.setExtractionBuilding(new ProductionBuilding("BLD003", "Mina", "Extracción"));
        recipe(ore, water);
        ResourceGraph g = graph();
        assertEquals(0, g.depth("RES001"));
        assertEquals(1, g.depth("RES002"), "el metal sigue a un paso de sus materias primas");
        assertEquals(List.of("RES000", "RES001"), codes(g.rawMaterials("RES004")));
        assertEquals(List.of("RES000"), codes(g.rawMaterials("RES001")), "su propia receta sí se ve");
    }

    @Test
    void detectaLasRecetasQueCerrarianUnCiclo() {
        ResourceGraph g = graph();
        assertTrue(g.wouldCreateCycle("RES001", List.of("RES004")), "la mena no puede hacerse con máquinas");
        assertTrue(g.wouldCreateCycle("RES002", List.of("RES002")), "ni consigo misma");
        assertFalse(g.wouldCreateCycle("RES002", List.of("RES001", "RES000")), "su propia receta, otra vez");
        assertFalse(g.wouldCreateCycle("RES004", List.of("RES003", "RES000")));
        assertTrue(g.cycles().isEmpty());
    }

    @Test
    void encuentraLosCiclosQueYaHaya() {
        recipe(ore, machine);
        List<List<String>> cycles = graph().cycles();
        assertEquals(1, cycles.size());
        assertTrue(cycles.get(0).containsAll(List.of("RES001", "RES002", "RES004")), cycles.toString());
    }

    // ---------- Piezas ----------

    private ResourceGraph graph() {
        return ResourceGraph.of(resources, recipes, inputs);
    }

    private Resource resource(String code, String name) {
        Resource r = new Resource(code);
        r.setName(name);
        resources.add(r);
        return r;
    }

    private void recipe(Resource product, Resource... ingredients) {
        Recipe recipe = new Recipe("REC" + product.getCode().substring(3), product);
        recipes.add(recipe);
        int position = 1;
        for (Resource in : ingredients) {
            inputs.add(new RecipeInput(recipe, in, position++, null));
        }
    }

    private static List<String> codes(List<Resource> list) {
        return list.stream().map(Resource::getCode).toList();
    }
}
