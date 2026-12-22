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
import com.microgames.fallenempire.economy.catalog.RecipeRepository;
import com.microgames.fallenempire.economy.catalog.Resource;
import com.microgames.fallenempire.economy.catalog.ResourceFamily;
import com.microgames.fallenempire.economy.catalog.ResourceFamilyRepository;
import com.microgames.fallenempire.economy.catalog.ResourceGraph;
import com.microgames.fallenempire.economy.catalog.ResourceRepository;
import com.microgames.fallenempire.economy.catalog.ResourceScope;
import com.microgames.fallenempire.testsupport.MemoryTable;

/** El catálogo de economía inicial: el diseño del usuario con las correcciones de P5b (docs/plan-colonias.md). */
class ResourceCatalogBaselineTest {

    private final MemoryTable<ProductionBuilding> buildings = new MemoryTable<>("fe_production_building", 1);
    private final MemoryTable<MarketGroup> groups = new MemoryTable<>("fe_market_group", 1);
    private final MemoryTable<Resource> resources = new MemoryTable<>("fe_resource", 1);
    private final MemoryTable<Recipe> recipes = new MemoryTable<>("fe_recipe", 1);
    private final MemoryTable<RecipeInput> inputs = new MemoryTable<>("fe_recipe_input", 1);
    private final MemoryTable<ResourceFamily> families = new MemoryTable<>("fe_resource_family", 1);

    private ResourceGraph g;

    @BeforeEach
    void setUp() {
        seed();
        g = ResourceGraph.of(resources.rows(), recipes.rows(), inputs.rows());
    }

    @Test
    void cargaElCatalogoEntero() {
        assertEquals(63, resources.rows().size(), "RES000-RES062");
        assertEquals(45, recipes.rows().size(), "REC001-REC045");
        assertEquals(17, buildings.rows().size(), "BLD001-BLD017");
        assertEquals(18, groups.rows().size(), "GM01-GM18");
        assertEquals(63, resources.rows().stream().map(Resource::getName).distinct().count(), "nombres únicos");
    }

    @Test
    void soloCargaSiNoHayRecursos() {
        seed();
        assertEquals(63, resources.rows().size());
        assertEquals(45, recipes.rows().size());
        assertEquals(17, buildings.rows().size());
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
        // el carbono se refina del grafito, y el grafito ya se usa
        assertEquals(List.of("RES007", "RES001"), ingredients("RES012"));
        assertNull(find("RES012").getExtractionBuilding());
        assertEquals(List.of("RES012"), g.usedIn("RES007").stream().map(Resource::getCode).toList());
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
        assertEquals(5, families.rows().size(), "FAM01-FAM05");
        assertEquals("FAM01", find("RES002").getFamily().getCode(), "hematita: menas metálicas");
        assertEquals("FAM04", find("RES000").getFamily().getCode(), "agua");
        assertEquals("FAM05", find("RES015").getFamily().getCode(), "productos agrícolas");
        assertNull(find("RES001").getFamily(), "la energía no se extrae de una fuente");
        assertNull(find("RES012").getFamily(), "el carbono se refina");
        long extractable = resources.rows().stream().filter(r -> r.getFamily() != null).count();
        assertEquals(14, extractable);
    }

    @Test
    void laFamiliaSeAsignaSoloSiFalta() {
        Resource water = resources.rows().stream().filter(r -> r.getCode().equals("RES000")).findFirst().orElseThrow();
        ResourceFamily gases = families.rows().stream().filter(f -> f.getCode().equals("FAM03")).findFirst()
                .orElseThrow();
        water.setFamily(gases);
        seed();
        assertEquals("FAM03", water.getFamily().getCode(), "lo cambiado en la herramienta se respeta");
        assertEquals(5, families.rows().size());
    }

    // ---------- Piezas ----------

    private void seed() {
        ResourceCatalogBaseline.seed(buildings.repository(ProductionBuildingRepository.class),
                groups.repository(MarketGroupRepository.class), resources.repository(ResourceRepository.class),
                recipes.repository(RecipeRepository.class), inputs.repository(RecipeInputRepository.class),
                families.repository(ResourceFamilyRepository.class));
    }

    private Resource find(String code) {
        return g.find(code).orElseThrow();
    }

    private List<String> ingredients(String code) {
        return g.inputsOf(code).stream().map(in -> in.resource().getCode()).toList();
    }
}
