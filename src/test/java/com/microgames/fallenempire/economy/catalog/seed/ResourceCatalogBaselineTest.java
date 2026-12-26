package com.microgames.fallenempire.economy.catalog.seed;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.microgames.fallenempire.economy.catalog.MarketGroup;
import com.microgames.fallenempire.economy.catalog.MarketGroupRepository;
import com.microgames.fallenempire.economy.catalog.ProductionBuilding;
import com.microgames.fallenempire.economy.catalog.ProductionBuildingRepository;
import com.microgames.fallenempire.economy.catalog.Recipe;
import com.microgames.fallenempire.economy.catalog.RecipeInput;
import com.microgames.fallenempire.economy.catalog.RecipeInputRepository;
import com.microgames.fallenempire.economy.catalog.RecipeOutput;
import com.microgames.fallenempire.economy.catalog.RecipeOutputRepository;
import com.microgames.fallenempire.economy.catalog.RecipeRepository;
import com.microgames.fallenempire.economy.catalog.Resource;
import com.microgames.fallenempire.economy.catalog.ResourceFamily;
import com.microgames.fallenempire.economy.catalog.ResourceFamilyRepository;
import com.microgames.fallenempire.economy.catalog.ResourceGraph;
import com.microgames.fallenempire.economy.catalog.ResourceGroup;
import com.microgames.fallenempire.economy.catalog.ResourceRepository;
import com.microgames.fallenempire.economy.catalog.ResourceScope;
import com.microgames.fallenempire.economy.catalog.ResourceTier;
import com.microgames.fallenempire.testsupport.MemoryTable;

/** El catálogo de economía inicial: el diseño del usuario con las correcciones de P5b (docs/plan-colonias.md). */
class ResourceCatalogBaselineTest {

    private final MemoryTable<ProductionBuilding> buildings = new MemoryTable<>("fe_production_building", 1);
    private final MemoryTable<MarketGroup> groups = new MemoryTable<>("fe_market_group", 1);
    private final MemoryTable<Resource> resources = new MemoryTable<>("fe_resource", 1);
    private final MemoryTable<Recipe> recipes = new MemoryTable<>("fe_recipe", 1);
    private final MemoryTable<RecipeInput> inputs = new MemoryTable<>("fe_recipe_input", 1);
    private final MemoryTable<ResourceFamily> families = new MemoryTable<>("fe_resource_family", 1);
    private final MemoryTable<RecipeOutput> outputs = new MemoryTable<>("fe_recipe_output", 1);

    private ResourceGraph g;

    /** Cada recurso inicial tiene su icono (fragmento fe_rec de fe_fr.html). */
    @Test
    void cadaRecursoTieneIcono() {
        List<String> missing = resources.rows().stream().map(Resource::getCode)
                .filter(c -> getClass().getResource("/static/images/resources/v1/" + c + ".svg") == null).toList();
        assertEquals(List.of(), missing);
    }

    @BeforeEach
    void setUp() {
        seed();
        g = ResourceGraph.of(resources.rows(), recipes.rows(), inputs.rows());
    }

    @Test
    void cargaElCatalogoEntero() {
        assertEquals(64, resources.rows().size(), "RES000-RES063");
        assertEquals(49, recipes.rows().size(),
                "REC001-REC049 (46 hidropónica, 47 electrólisis, 48 separación de aire, 49 metal)");
        assertEquals(19, buildings.rows().size(), "BLD001-BLD019");
        assertEquals(18, groups.rows().size(), "GM01-GM18");
        assertEquals(64, resources.rows().stream().map(Resource::getName).distinct().count(), "nombres únicos");
    }

    @Test
    void soloCargaSiNoHayRecursos() {
        seed();
        assertEquals(64, resources.rows().size());
        assertEquals(49, recipes.rows().size());
        assertEquals(19, buildings.rows().size());
    }

    @Test
    void sinCiclosYCadaRecursoConSuOrigen() {
        assertTrue(g.cycles().isEmpty(), g.cycles().toString());
        for (Resource r : resources.rows()) {
            boolean recipe = g.recipeOf(r.getCode()).isPresent();
            if (r.getScope() == ResourceScope.PROGRESS) {
                assertFalse(recipe, r.getName() + ": el progreso no se fabrica");
            } else {
                assertTrue(recipe || r.getExtractionBuilding() != null, r.getName() + " no tiene origen");
            }
        }
        for (Recipe rc : recipes.rows()) {
            assertNotNull(rc.getBuilding(), rc.getCode() + " sin edificio");
            assertFalse(g.inputsOf(rc.getProduct().getCode()).isEmpty(), rc.getCode() + " sin ingredientes");
        }
    }

    @Test
    void mercanciasConGrupoYLaEnergiaEsDeLaColonia() {
        for (Resource r : resources.rows()) {
            if (r.getScope() == ResourceScope.GOOD) {
                assertNotNull(r.getMarketGroup(), r.getName() + " sin grupo de mercado");
                assertNotNull(r.getVolatility(), r.getName() + " sin volatilidad");
            } else {
                assertNull(r.getMarketGroup(), r.getName() + " no se comercia");
            }
        }
        Resource energy = find("RES001");
        assertEquals(ResourceScope.COLONY, energy.getScope());
        assertFalse(energy.getScope().isTradable());
        assertEquals(ResourceScope.GOOD, find("RES000").getScope(), "el agua sí es una mercancía");
    }

    @Test
    void correccionesDelCatalogoOriginal() {
        // módulo de guiado con recurso propio, y en la receta de los misiles en lugar de los circuitos integrados
        assertEquals("Módulo de guiado", find("RES062").getName());
        List<String> missiles = ingredients("RES050");
        assertTrue(missiles.contains("RES062"), missiles.toString());
        assertFalse(missiles.contains("RES035"), missiles.toString());
        assertTrue(g.recipeOf("RES062").isPresent());
        assertEquals(List.of("RES007", "RES001"), ingredients("RES012"), "carbono: grafito y energía");
        assertEquals("BLD008", g.recipeOf("RES012").orElseThrow().getBuilding().getCode(), "en la planta química");
        assertNull(find("RES012").getExtractionBuilding());
        // cada producto de la hoja sin edificio tiene uno (la Fábrica civil es nueva)
        assertEquals("BLD017", g.recipeOf("RES045").orElseThrow().getBuilding().getCode());
        assertEquals("BLD009", g.recipeOf("RES037").orElseThrow().getBuilding().getCode());
        assertEquals("BLD015", g.recipeOf("RES051").orElseThrow().getBuilding().getCode());
    }

    @Test
    void profundidadRealDeLasCadenas() {
        assertEquals(0, g.depth("RES007"), "grafito");
        assertEquals(1, g.depth("RES012"), "carbono");
        assertEquals(2, g.depth("RES016"), "acero");
        assertEquals(7, g.depth("RES057"), "sensores");
        assertEquals(8, g.depth("RES052"), "armas de naves");
        assertEquals(8, g.depth("RES053"), "emisores de escudo");
        assertEquals(9, g.depth("RES050"), "misiles");
        int max = resources.rows().stream().mapToInt(r -> g.depth(r.getCode())).max().orElse(0);
        assertEquals(9, max);
    }

    @Test
    void todosLosEdificiosYGruposSeUsan() {
        Set<String> usedBuildings = new HashSet<>();
        recipes.rows().forEach(rc -> usedBuildings.add(rc.getBuilding().getCode()));
        resources.rows().stream().filter(r -> r.getExtractionBuilding() != null)
                .forEach(r -> usedBuildings.add(r.getExtractionBuilding().getCode()));
        buildings.rows().forEach(b -> assertTrue(usedBuildings.contains(b.getCode()), b.getName() + " no produce nada"));
        Set<String> usedGroups = new HashSet<>();
        resources.rows().stream().filter(r -> r.getMarketGroup() != null)
                .forEach(r -> usedGroups.add(r.getMarketGroup().getCode()));
        groups.rows().forEach(m -> assertTrue(usedGroups.contains(m.getCode()), m.getName() + " no tiene recursos"));
    }

    @Test
    void familiasDeLosRecursosExtraibles() {
        assertEquals(4, families.rows().size(), "FAM01-FAM04");
        assertEquals("FAM01", find("RES002").getFamily().getCode(), "hematita: menas metálicas");
        assertEquals("FAM04", find("RES000").getFamily().getCode(), "agua");
        assertEquals(null, find("RES015").getFamily(), "los productos agrícolas no salen de un yacimiento");
        assertTrue(find("RES015").isCultivated());
        assertTrue(!find("RES002").isCultivated() && !find("RES001").isCultivated(), "ni la mena ni la energía");
        assertNull(find("RES001").getFamily(), "la energía no se extrae de una fuente");
        assertNull(find("RES012").getFamily(), "el carbono se refina");
        long extractable = resources.rows().stream().filter(r -> r.getFamily() != null).count();
        assertEquals(11, extractable);
    }

    @Test
    void laMinaSacaLasMenasYLaCanteraLosMinerales() {
        for (String ore : List.of("RES002", "RES003", "RES004")) {
            assertEquals("BLD003", find(ore).getExtractionBuilding().getCode(), ore);
        }
        for (String mineral : List.of("RES005", "RES006", "RES007")) {
            assertEquals("BLD004", find(mineral).getExtractionBuilding().getCode(), mineral);
        }
        var mine = find("RES002").getExtractionBuilding();
        find("RES006").setExtractionBuilding(mine);
        seed();
        assertEquals("BLD003", find("RES006").getExtractionBuilding().getCode(), "uno solo: lo cambió el personal");
        find("RES007").setExtractionBuilding(mine);
        seed();
        assertEquals("BLD004", find("RES006").getExtractionBuilding().getCode());
        assertEquals("BLD004", find("RES007").getExtractionBuilding().getCode());
    }

    @Test
    void laFamiliaSeAsignaSoloSiFalta() {
        Resource water = resources.rows().stream().filter(r -> r.getCode().equals("RES000")).findFirst().orElseThrow();
        ResourceFamily gases = families.rows().stream().filter(f -> f.getCode().equals("FAM03")).findFirst()
                .orElseThrow();
        water.setFamily(gases);
        seed();
        assertEquals("FAM03", water.getFamily().getCode(), "lo cambiado en la herramienta se respeta");
        assertEquals(4, families.rows().size());
    }

    @Test
    void losCultivosDejanDeSerYacimientosYPierdenSuFamilia() {
        ResourceFamily farming = families.repository(ResourceFamilyRepository.class)
                .save(new ResourceFamily(ResourceCatalogBaseline.OLD_FARMING_FAMILY, "Agrícolas"));
        find("RES013").setFamily(farming);
        find("RES014").setFamily(farming);
        seed();
        assertTrue(find("RES013").isCultivated() && find("RES014").isCultivated());
        assertEquals(4, families.rows().size(), "la familia se borra");
        ResourceGraph full = ResourceGraph.of(resources.rows(), recipes.rows(), inputs.rows(), outputs.rows());
        assertTrue(full.recipeOf("RES014").isEmpty(), "el ganado sale solo de la granja");
        assertEquals(0, full.depth("RES014"), "el ganado sigue siendo materia prima");
    }

    @Test
    void coproductosDelBorradorYRecetasNuevas() {
        ResourceGraph full = ResourceGraph.of(resources.rows(), recipes.rows(), inputs.rows(), outputs.rows());
        assertEquals(List.of(), coproducts(full, "RES018"), "el cobre sale solo");
        assertEquals(List.of("RES002:0.2"), coproducts(full, "RES017"), "aluminio → hematita");
        assertEquals(List.of("RES023:0.2"), coproducts(full, "RES022"), "silicio → obleas de cuarzo");
        assertEquals(List.of("RES011:1.0"), coproducts(full, "RES008"), "electrólisis: hidrógeno y oxígeno");
        assertEquals(List.of("RES011:0.5"), coproducts(full, "RES009"), "separación de aire: nitrógeno y oxígeno");
        assertEquals(ResourceCatalogBaseline.ATMOSPHERIC_BUILDING,
                full.recipeOf("RES009").orElseThrow().getBuilding().getCode());
        assertEquals(List.of("RES008", "RES009"), full.coproductOf("RES011").stream().map(Resource::getCode).toList());
        assertEquals(0, full.depth("RES008"), "el hidrógeno se extrae: sigue siendo materia prima");
        assertTrue(full.cycles().isEmpty());
    }

    @Test
    void losCoproductosSeAnadenUnaSolaVez() {
        RecipeOutputRepository repo = outputs.repository(RecipeOutputRepository.class);
        outputs.rows().stream().filter(o -> o.getRecipe().getCode().equals("REC002")).toList()
                .forEach(repo::delete); // quitado en la herramienta
        seed();
        ResourceGraph full = ResourceGraph.of(resources.rows(), recipes.rows(), inputs.rows(), outputs.rows());
        assertTrue(full.coproductsOf("RES017").isEmpty(), "lo quitado no vuelve");
        assertEquals(49, recipes.rows().size(), "ni se repiten las recetas nuevas");
    }

    @Test
    void elMetalVaEntreLaHematitaYElAcero() {
        Resource metal = find("RES063");
        assertEquals("Metal", metal.getName());
        assertEquals(ResourceTier.T2, metal.getTier());
        assertEquals(ResourceGroup.REFINED, metal.getGroup());
        assertEquals(List.of("RES002", "RES001"), ingredients("RES063"));
        assertEquals("BLD007", g.recipeOf("RES063").orElseThrow().getBuilding().getCode());
        assertEquals(List.of("RES063", "RES012", "RES001"), ingredients("RES016"), "acero");
    }

    @Test
    void elMetalFerrosoPasaALlamarseMetalYASerRefinadoUnaVez() {
        Resource metal = find("RES063");
        metal.setName(MetalRedesign.OLD_NAME); // un catálogo de antes
        metal.setTier(ResourceTier.T1);
        seed();
        assertEquals("Metal", metal.getName());
        assertEquals(ResourceTier.T2, metal.getTier());

        metal.setName("Hierro"); // lo que cambie el personal se respeta
        metal.setTier(ResourceTier.T1);
        seed();
        assertEquals("Hierro", metal.getName());
        assertEquals(ResourceTier.T1, metal.getTier());
    }

    @Test
    void unCatalogoDeAntesDelMetalSeConvierteUnaVez() {
        backToTheOldRecipes();
        seed();
        g = ResourceGraph.of(resources.rows(), recipes.rows(), inputs.rows(), outputs.rows());
        assertEquals(List.of("RES002", "RES001"), ingredients("RES063"));
        assertEquals(List.of("RES063", "RES012", "RES001"), ingredients("RES016"));
        assertEquals(2.0, g.inputsOf("RES016").get(0).quantity(), "conserva la cantidad escrita");
        assertEquals(List.of("RES007", "RES001"), ingredients("RES012"));
        assertEquals(List.of(), coproducts(g, "RES018"));

        // lo que cambie después el personal no se toca
        Recipe copper = recipe("REC003");
        outputs.repository(RecipeOutputRepository.class).save(new RecipeOutput(copper, find("RES019"), 1, 0.3));
        seed();
        g = ResourceGraph.of(resources.rows(), recipes.rows(), inputs.rows(), outputs.rows());
        assertEquals(List.of("RES019:0.3"), coproducts(g, "RES018"));
        assertEquals(49, recipes.rows().size());
    }

    @Test
    void elCarbonoDeProductosAgricolasVuelveAlGrafitoUnaVez() {
        carbonFromCrops(CarbonFromGraphite.CROPS_RECIPE_NOTES);
        find("RES007").setNotes(CarbonFromGraphite.CROPS_GRAPHITE_NOTES);
        find("RES012").setNotes("Nota del personal.");
        seed();
        g = ResourceGraph.of(resources.rows(), recipes.rows(), inputs.rows());
        assertEquals(List.of("RES007", "RES001"), ingredients("RES012"));
        assertEquals(3.0, g.inputsOf("RES012").get(0).quantity(), "conserva la cantidad escrita");
        assertEquals(CarbonFromGraphite.RECIPE_NOTES, recipe("REC045").getNotes());
        assertEquals(CarbonFromGraphite.GRAPHITE_NOTES, find("RES007").getNotes());
        assertEquals("Nota del personal.", find("RES012").getNotes(), "lo escrito a mano se respeta");

        // si el personal vuelve a poner productos agrícolas en la herramienta, se quedan
        carbonFromCrops(recipe("REC045").getNotes());
        seed();
        g = ResourceGraph.of(resources.rows(), recipes.rows(), inputs.rows());
        assertEquals(List.of("RES015", "RES001"), ingredients("RES012"));
    }

    @Test
    void losAlimentosEnriquecidosSonUnManufacturadoT4() {
        Resource food = find("RES039");
        assertEquals(ResourceTier.T4, food.getTier());
        assertEquals(ResourceGroup.MANUFACTURED, food.getGroup());
        food.setGroup(ResourceGroup.COMPONENT); // un catálogo de antes
        food.setTier(ResourceTier.T3);
        seed();
        assertEquals(ResourceTier.T4, food.getTier());
        assertEquals(ResourceGroup.MANUFACTURED, food.getGroup());
    }

    private void carbonFromCrops(String notes) {
        RecipeInputRepository in = inputs.repository(RecipeInputRepository.class);
        Recipe carbon = recipe("REC045");
        List.copyOf(in.findByRecipeId(carbon.getId())).forEach(in::delete);
        in.save(new RecipeInput(carbon, find("RES015"), 1, 3.0));
        in.save(new RecipeInput(carbon, find("RES001"), 2, null));
        carbon.setNotes(notes);
    }

    /** Deja las recetas como estaban: sin metal, acero de hematita, carbono de grafito y cobre con ácidos. */
    private void backToTheOldRecipes() {
        RecipeInputRepository in = inputs.repository(RecipeInputRepository.class);
        Recipe metal = g.recipeOf("RES063").orElseThrow();
        for (Recipe r : List.of(metal, recipe("REC001"), recipe("REC045"))) {
            List.copyOf(in.findByRecipeId(r.getId())).forEach(in::delete);
        }
        recipes.repository(RecipeRepository.class).delete(metal);
        resources.repository(ResourceRepository.class).delete(find("RES063"));
        in.save(new RecipeInput(recipe("REC001"), find("RES002"), 1, 2.0));
        in.save(new RecipeInput(recipe("REC001"), find("RES012"), 2, null));
        in.save(new RecipeInput(recipe("REC001"), find("RES001"), 3, null));
        in.save(new RecipeInput(recipe("REC045"), find("RES007"), 1, null));
        in.save(new RecipeInput(recipe("REC045"), find("RES001"), 2, null));
        outputs.repository(RecipeOutputRepository.class)
                .save(new RecipeOutput(recipe("REC003"), find("RES019"), 1, 0.3));
    }

    private Recipe recipe(String code) {
        return recipes.rows().stream().filter(r -> r.getCode().equals(code)).findFirst().orElseThrow();
    }

    private static List<String> coproducts(ResourceGraph g, String product) {
        return g.coproductsOf(product).stream().map(c -> c.resource().getCode() + ":" + c.quantity()).toList();
    }

    // ---------- Piezas ----------

    private void seed() {
        ResourceCatalogBaseline.seed(buildings.repository(ProductionBuildingRepository.class),
                groups.repository(MarketGroupRepository.class), resources.repository(ResourceRepository.class),
                recipes.repository(RecipeRepository.class), inputs.repository(RecipeInputRepository.class),
                families.repository(ResourceFamilyRepository.class), outputs.repository(RecipeOutputRepository.class));
    }

    private Resource find(String code) {
        return g.find(code).orElseThrow();
    }

    private List<String> ingredients(String code) {
        return g.inputsOf(code).stream().map(in -> in.resource().getCode()).toList();
    }
}
