package com.microgames.fallenempire.admin;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.microgames.fallenempire.economy.catalog.MarketGroup;
import com.microgames.fallenempire.economy.catalog.MarketGroupRepository;
import com.microgames.fallenempire.economy.catalog.ProductionBuilding;
import com.microgames.fallenempire.economy.catalog.ProductionBuildingRepository;
import com.microgames.fallenempire.economy.catalog.Rating;
import com.microgames.fallenempire.economy.catalog.Recipe;
import com.microgames.fallenempire.economy.catalog.RecipeInput;
import com.microgames.fallenempire.economy.catalog.RecipeInputRepository;
import com.microgames.fallenempire.economy.catalog.RecipeOutput;
import com.microgames.fallenempire.economy.catalog.RecipeOutputRepository;
import com.microgames.fallenempire.economy.catalog.RecipeRepository;
import com.microgames.fallenempire.economy.catalog.Resource;
import com.microgames.fallenempire.economy.catalog.ResourceFamily;
import com.microgames.fallenempire.economy.catalog.ResourceFamilyRepository;
import com.microgames.fallenempire.economy.catalog.ResourceGroup;
import com.microgames.fallenempire.economy.catalog.ResourceRepository;
import com.microgames.fallenempire.economy.catalog.ResourceScope;
import com.microgames.fallenempire.economy.catalog.ResourceTier;
import com.microgames.fallenempire.economy.catalog.ResourceUnit;
import com.microgames.fallenempire.testsupport.MemoryTable;

/**
 * Pestaña Recursos de la herramienta sobre un catálogo pequeño en memoria:
 * agua y mena (se extraen en la mina) → metal (mena + agua, en la fundición) → pieza (metal).
 */
class AdminResourceServiceTest {

    private final MemoryTable<ProductionBuilding> buildings = new MemoryTable<>("fe_production_building", 1);
    private final MemoryTable<MarketGroup> groups = new MemoryTable<>("fe_market_group", 1);
    private final MemoryTable<Resource> resources = new MemoryTable<>("fe_resource", 1);
    private final MemoryTable<Recipe> recipes = new MemoryTable<>("fe_recipe", 1);
    private final MemoryTable<RecipeInput> inputs = new MemoryTable<>("fe_recipe_input", 1);
    private final MemoryTable<ResourceFamily> families = new MemoryTable<>("fe_resource_family", 1);
    private final MemoryTable<RecipeOutput> outputs = new MemoryTable<>("fe_recipe_output", 1);
    private final AdminResourceService service = new AdminResourceService(resources.repository(ResourceRepository.class),
            recipes.repository(RecipeRepository.class), inputs.repository(RecipeInputRepository.class),
            buildings.repository(ProductionBuildingRepository.class), groups.repository(MarketGroupRepository.class),
            families.repository(ResourceFamilyRepository.class), outputs.repository(RecipeOutputRepository.class));

    private ProductionBuilding mine;
    private ProductionBuilding foundry;
    private MarketGroup metals;

    @BeforeEach
    void setUp() {
        mine = buildings.save(new ProductionBuilding("BLD001", "Mina", "Extracción"));
        foundry = buildings.save(new ProductionBuilding("BLD002", "Fundición", "Refinado"));
        buildings.save(new ProductionBuilding("BLD003", "Almacén", "Logística"));
        metals = groups.save(new MarketGroup("GM01", "Metales", "Industria", "Media"));
        groups.save(new MarketGroup("GM02", "Vacío", "", ""));
        Resource water = resource("RES000", "Agua", ResourceTier.T0, mine);
        Resource ore = resource("RES001", "Mena", ResourceTier.T1, mine);
        Resource metal = resource("RES002", "Metal", ResourceTier.T2, null);
        Resource part = resource("RES003", "Pieza", ResourceTier.T3, null);
        recipe("REC001", metal, new Resource[] { ore, water }, new Double[] { 2.0, null });
        recipe("REC002", part, new Resource[] { metal }, new Double[] { 1.0 });
    }

    // ---------- Consulta ----------

    @Test
    void fichaConLaCadenaIngredientesRecursoYDondeSeUsa() {
        ResourceViews.Detail d = service.detail("RES002");
        assertEquals(1, d.depth());
        assertEquals(List.of("RES001", "RES000"), d.chain().inputs().stream().map(ResourceViews.Link::code).toList());
        assertEquals("2 tonelada", d.chain().inputs().get(0).detail());
        assertEquals("por definir", d.chain().inputs().get(1).detail());
        assertEquals("REC001", d.chain().recipeCode());
        assertEquals("Fundición", d.chain().building());
        assertEquals(List.of("RES003"), d.chain().uses().stream().map(ResourceViews.Link::code).toList());
        assertEquals(List.of("RES000", "RES001"), d.chain().raw().stream().map(ResourceViews.Link::code).toList());
        assertNull(service.detail("RES999"));
    }

    @Test
    void listadoPorNivelSinAvisos() {
        ResourceViews.Index index = service.index();
        assertEquals(4, index.resources());
        assertEquals(2, index.maxDepth());
        assertEquals(3, index.inputs());
        assertEquals(1, index.inputsWithoutQuantity());
        assertTrue(index.warnings().isEmpty(), index.warnings().toString());
        assertEquals(List.of("T0", "T1", "T2", "T3"), index.sections().stream().map(ResourceViews.TierSection::tier).toList());
        assertEquals("RES004", service.newForm().code());
    }

    // ---------- Guardar recursos ----------

    @Test
    void creaUnRecursoConSuRecetaYElSiguienteCodigo() {
        Map<String, String> form = goodForm("Engranaje");
        form.put("hasRecipe", "true");
        form.put("building", "BLD002");
        form.put("ing1", "RES003");
        form.put("qty1", "2,5");
        form.put("ing2", "RES000");

        AdminResourceService.SaveResult result = service.save(null, form);

        assertTrue(result.errors().isEmpty(), result.errors().toString());
        assertEquals("RES004", result.code());
        Resource gear = find("RES004");
        assertEquals("Engranaje", gear.getName());
        assertEquals(metals, gear.getMarketGroup());
        Recipe recipe = recipeOf("RES004");
        assertEquals("REC003", recipe.getCode());
        assertEquals(foundry, recipe.getBuilding());
        List<RecipeInput> rows = inputsOf(recipe);
        assertEquals(List.of("RES003", "RES000"), rows.stream().map(i -> i.getResource().getCode()).toList());
        assertEquals(2.5, rows.get(0).getQuantity());
        assertNull(rows.get(1).getQuantity(), "vacía = por definir");
        assertEquals(3, service.detail("RES004").depth());
    }

    @Test
    void unaRecetaConCoproductosSeGuardaSeVeYProtegeAlCoproducto() {
        assertEquals("RES004", service.save(null, goodForm("Escoria")).code());
        assertFalse(service.index().warnings().stream().noneMatch(w -> "RES004".equals(w.code())),
                "sin receta ni extracción, la escoria no tiene origen");
        Map<String, String> form = goodForm("Engranaje");
        form.put("hasRecipe", "true");
        form.put("building", "BLD002");
        form.put("ing1", "RES003");
        form.put("cop1", "RES004");
        form.put("copqty1", "0,5");
        assertTrue(service.save(null, form).errors().isEmpty());
        List<RecipeOutput> cops = outputs.rows().stream().filter(o -> o.getRecipe().getProduct().getCode().equals("RES005"))
                .toList();
        assertEquals(1, cops.size());
        assertEquals("RES004", cops.get(0).getResource().getCode());
        assertEquals(0.5, cops.get(0).getQuantity());
        assertEquals(List.of("RES004"), service.detail("RES005").chain().coproducts().stream()
                .map(ResourceViews.Link::code).toList());
        assertEquals(List.of("RES005"), service.detail("RES004").chain().alsoFrom().stream()
                .map(ResourceViews.Link::code).toList());
        assertTrue(service.index().warnings().stream().noneMatch(w -> "RES004".equals(w.code())),
                "como coproducto ya tiene origen");
        assertEquals("RES004", service.form("RES005").coproducts().get(0).resource());
        assertTrue(service.delete("RES004").get(0).contains("coproducto"), "no se borra un coproducto en uso");
        assertEquals(List.of(), service.delete("RES005"));
        assertTrue(outputs.rows().isEmpty(), "borrar la receta borra sus coproductos");
    }

    @Test
    void unCoproductoNecesitaCantidadYNoPuedeSerIngredienteNiElMismo() {
        Map<String, String> form = goodForm("Engranaje");
        form.put("hasRecipe", "true");
        form.put("building", "BLD002");
        form.put("ing1", "RES003");
        form.put("cop1", "RES003");
        form.put("copqty1", "1");
        form.put("cop2", "RES001");
        List<String> errors = service.save(null, form).errors();
        assertTrue(errors.stream().anyMatch(e -> e.contains("ya está en la receta")), errors.toString());
        assertTrue(errors.stream().anyMatch(e -> e.contains("necesita su cantidad")), errors.toString());
        Map<String, String> metal = goodForm("Metal");
        metal.put("hasRecipe", "true");
        metal.put("building", "BLD002");
        metal.put("ing1", "RES001");
        metal.put("cop1", "RES003");
        metal.put("copqty1", "1");
        assertTrue(service.save("RES002", metal).errors().stream().anyMatch(e -> e.contains("necesita este recurso")),
                "la pieza se fabrica con metal: no puede salir del metal");
        assertTrue(outputs.rows().isEmpty());
    }

    @Test
    void noGuardaNadaSiHayErrores() {
        Map<String, String> form = goodForm("metal");
        form.remove("marketGroup");
        form.put("hasRecipe", "true");
        form.put("ing1", "RES001");
        form.put("qty1", "-3");

        AdminResourceService.SaveResult result = service.save(null, form);

        assertTrue(result.errors().contains("Ya hay un recurso llamado \"metal\"."), result.errors().toString());
        assertTrue(result.errors().contains("Una mercancía necesita grupo de mercado."));
        assertTrue(result.errors().contains("La receta necesita un edificio que la fabrique."));
        assertTrue(result.errors().stream().anyMatch(e -> e.startsWith("Ingrediente 1: la cantidad")));
        assertEquals(4, resources.rows().size());
        assertEquals(2, recipes.rows().size());
        assertEquals(3, inputs.rows().size());
    }

    @Test
    void rechazaUnaRecetaQueCierraUnCiclo() {
        Map<String, String> form = goodForm("Mena");
        form.put("hasRecipe", "true");
        form.put("building", "BLD002");
        form.put("ing1", "RES003");

        AdminResourceService.SaveResult result = service.save("RES001", form);

        assertEquals(1, result.errors().size(), result.errors().toString());
        assertTrue(result.errors().get(0).contains("ciclo"));
        assertTrue(recipes.rows().stream().noneMatch(r -> r.getProduct().getCode().equals("RES001")));
    }

    @Test
    void cambiarLaRecetaReemplazaSusIngredientesYConservaSuCodigo() {
        Map<String, String> form = goodForm("Pieza");
        form.put("hasRecipe", "true");
        form.put("building", "BLD002");
        form.put("ing1", "RES002");
        form.put("qty1", "3");
        form.put("ing2", "RES000");

        assertTrue(service.save("RES003", form).errors().isEmpty());

        Recipe recipe = recipeOf("RES003");
        assertEquals("REC002", recipe.getCode());
        List<RecipeInput> rows = inputsOf(recipe);
        assertEquals(List.of("RES002", "RES000"), rows.stream().map(i -> i.getResource().getCode()).toList());
        assertEquals(List.of(1, 2), rows.stream().map(RecipeInput::getPosition).toList());
        assertEquals(4, inputs.rows().size(), "2 del metal + 2 de la pieza");
    }

    @Test
    void quitarLaRecetaLaBorraConSusIngredientes() {
        Map<String, String> form = goodForm("Pieza");
        form.put("extractionBuilding", "BLD001");

        assertTrue(service.save("RES003", form).errors().isEmpty());

        assertEquals(List.of("REC001"), recipes.rows().stream().map(Recipe::getCode).toList());
        assertEquals(2, inputs.rows().size());
        assertEquals(mine, find("RES003").getExtractionBuilding());
    }

    @Test
    void loQueNoSeComerciaNoLlevaMercado() {
        Map<String, String> form = goodForm("Energía");
        form.put("scope", "COLONY");
        form.put("extractionBuilding", "BLD003");
        form.remove("marketGroup");
        form.remove("volatility");

        AdminResourceService.SaveResult result = service.save(null, form);

        assertTrue(result.errors().isEmpty(), result.errors().toString());
        Resource energy = find(result.code());
        assertNull(energy.getMarketGroup());
        assertNull(energy.getVolatility());
    }

    @Test
    void laFamiliaSeEligeYSeValida() {
        families.save(new ResourceFamily("FAM01", "Menas metálicas"));
        Map<String, String> form = goodForm("Mena");
        form.put("extractionBuilding", "BLD001");
        form.put("family", "FAM01");
        assertTrue(service.save("RES001", form).errors().isEmpty());
        assertEquals("FAM01", find("RES001").getFamily().getCode());
        assertEquals("FAM01", service.form("RES001").family());

        form.put("family", "FAM99");
        assertEquals(List.of("Esa familia de recursos no existe."), service.save("RES001", form).errors());
        form.put("family", "");
        assertTrue(service.save("RES001", form).errors().isEmpty());
        assertNull(find("RES001").getFamily());
    }

    // ---------- Borrar ----------

    @Test
    void noBorraUnIngredienteYSiElFinalDeLaCadena() {
        List<String> refused = service.delete("RES002");
        assertEquals(List.of("\"Metal\" es ingrediente de: Pieza. Quítalo de esas recetas antes de borrarlo."), refused);
        assertEquals(4, resources.rows().size());

        assertTrue(service.delete("RES003").isEmpty());
        assertEquals(3, resources.rows().size());
        assertEquals(List.of("REC001"), recipes.rows().stream().map(Recipe::getCode).toList());
        assertEquals(2, inputs.rows().size());
    }

    @Test
    void edificiosYGruposEnUsoNoSeBorran() {
        assertFalse(service.deleteBuilding("BLD001").isEmpty(), "extrae agua y mena");
        assertFalse(service.deleteBuilding("BLD002").isEmpty(), "fabrica metal y piezas");
        assertTrue(service.deleteBuilding("BLD003").isEmpty());
        assertFalse(service.deleteMarketGroup("GM01").isEmpty());
        assertTrue(service.deleteMarketGroup("GM02").isEmpty());
        assertEquals(2, buildings.rows().size());
        assertEquals(1, groups.rows().size());
    }

    @Test
    void creaEdificiosYGruposConElSiguienteCodigoYNombreUnico() {
        assertTrue(service.saveBuilding(null, Map.of("name", "Taller", "function", "Componentes")).isEmpty());
        assertEquals("BLD004", buildings.rows().get(3).getCode());
        assertEquals(List.of("Ya hay un edificio llamado \"MINA\"."), service.saveBuilding(null, Map.of("name", "MINA")));
        assertTrue(service.saveBuilding("BLD001", Map.of("name", "Mina profunda", "function", "Extracción")).isEmpty());
        assertEquals("Mina profunda", mine.getName());

        assertTrue(service.saveMarketGroup(null, Map.of("name", "Gases", "demand", "Química", "volatility", "Alta")).isEmpty());
        assertEquals("GM03", groups.rows().get(2).getCode());
    }

    // ---------- Piezas ----------

    private Resource resource(String code, String name, ResourceTier tier, ProductionBuilding extraction) {
        Resource r = new Resource(code);
        r.setName(name);
        r.setTier(tier);
        r.setGroup(ResourceGroup.RAW_MATERIAL);
        r.setUnit(ResourceUnit.TON);
        r.setScope(ResourceScope.GOOD);
        r.setMarketGroup(metals);
        r.setVolatility(Rating.MEDIUM);
        r.setStrategicValue(Rating.MEDIUM);
        r.setExtractionBuilding(extraction);
        return resources.save(r);
    }

    private void recipe(String code, Resource product, Resource[] ingredients, Double[] quantities) {
        Recipe recipe = new Recipe(code, product);
        recipe.setBuilding(foundry);
        recipes.save(recipe);
        for (int i = 0; i < ingredients.length; i++) {
            inputs.save(new RecipeInput(recipe, ingredients[i], i + 1, quantities[i]));
        }
    }

    /** Formulario de una mercancía de nivel 3 sin receta. */
    private static Map<String, String> goodForm(String name) {
        Map<String, String> form = new HashMap<>();
        form.put("name", name);
        form.put("tier", "T3");
        form.put("group", "COMPONENT");
        form.put("unit", "UNIT");
        form.put("scope", "GOOD");
        form.put("marketGroup", "GM01");
        form.put("volatility", "MEDIUM");
        form.put("strategicValue", "HIGH");
        return form;
    }

    private Resource find(String code) {
        return resources.rows().stream().filter(r -> r.getCode().equals(code)).findFirst().orElseThrow();
    }

    private Recipe recipeOf(String code) {
        return recipes.rows().stream().filter(r -> r.getProduct().getCode().equals(code)).findFirst().orElseThrow();
    }

    private List<RecipeInput> inputsOf(Recipe recipe) {
        return inputs.rows().stream().filter(i -> i.getRecipe() == recipe).toList();
    }
}
