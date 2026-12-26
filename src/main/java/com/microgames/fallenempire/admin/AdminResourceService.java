package com.microgames.fallenempire.admin;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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
import com.microgames.fallenempire.economy.catalog.ResourceRepository;

/**
 * Pestaña Recursos de la herramienta: consulta y edición del catálogo de economía (recursos con su receta, edificios
 * de producción y grupos de mercado). Valida con ResourceForms, monta las vistas con ResourceCatalogViews y guarda
 * todo o nada. No se borra nada que otra pieza use: un recurso que es ingrediente o coproducto, un edificio con recetas o
 * extracciones, un grupo con recursos.
 */
@Service
public class AdminResourceService {

    /** Resultado de guardar un recurso: su código (el nuevo, si se creó) y los errores (vacío = guardado). */
    public record SaveResult(String code, List<String> errors) {
    }

    private final ResourceRepository resources;
    private final RecipeRepository recipes;
    private final RecipeInputRepository inputs;
    private final ProductionBuildingRepository buildings;
    private final MarketGroupRepository marketGroups;
    private final ResourceFamilyRepository families;
    private final RecipeOutputRepository outputs;

    public AdminResourceService(ResourceRepository resources, RecipeRepository recipes, RecipeInputRepository inputs,
                                ProductionBuildingRepository buildings, MarketGroupRepository marketGroups,
                                ResourceFamilyRepository families, RecipeOutputRepository outputs) {
        this.outputs = outputs;
        this.resources = resources;
        this.recipes = recipes;
        this.inputs = inputs;
        this.buildings = buildings;
        this.marketGroups = marketGroups;
        this.families = families;
    }

    // ---------- Consulta ----------

    @Transactional(readOnly = true)
    public ResourceViews.Index index() {
        return ResourceCatalogViews.index(snapshot());
    }

    /** Ficha de un recurso con su cadena; null si no existe. */
    @Transactional(readOnly = true)
    public ResourceViews.Detail detail(String code) {
        return ResourceCatalogViews.detail(snapshot(), code);
    }

    /** Formulario con los valores guardados; null si no existe. */
    @Transactional(readOnly = true)
    public ResourceViews.Form form(String code) {
        return ResourceCatalogViews.form(snapshot(), code);
    }

    @Transactional(readOnly = true)
    public ResourceViews.Form newForm() {
        return ResourceCatalogViews.newForm(snapshot());
    }

    /** Lo enviado, para volver a mostrar el formulario con sus errores (con el código de su receta, si la tiene). */
    @Transactional(readOnly = true)
    public ResourceViews.Form echo(String code, boolean isNew, Map<String, String> form) {
        String recipeCode = isNew ? null : snapshot().graph().recipeOf(code).map(Recipe::getCode).orElse(null);
        return ResourceForms.echo(form, code, isNew, recipeCode);
    }

    @Transactional(readOnly = true)
    public ResourceViews.Choices choices() {
        return ResourceCatalogViews.choices(snapshot());
    }

    @Transactional(readOnly = true)
    public List<ResourceViews.BuildingRow> buildings() {
        return ResourceCatalogViews.buildings(snapshot());
    }

    @Transactional(readOnly = true)
    public List<ResourceViews.MarketGroupRow> marketGroups() {
        return ResourceCatalogViews.marketGroups(snapshot());
    }

    // ---------- Recursos ----------

    /** Crea (code null) o cambia un recurso con su receta. Si hay errores no guarda nada. */
    @Transactional
    public SaveResult save(String code, Map<String, String> form) {
        ResourceCatalogViews.Snapshot s = snapshot();
        boolean isNew = code == null;
        Resource resource = isNew ? null : s.graph().find(code).orElse(null);
        if (!isNew && resource == null) {
            return new SaveResult(code, List.of("Ese recurso no existe."));
        }
        String effectiveCode = isNew ? ResourceCatalogViews.nextResourceCode(s) : code;
        ResourceForms.Catalog catalog = new ResourceForms.Catalog(s.graph(),
                s.buildings().stream().map(ProductionBuilding::getCode).collect(Collectors.toSet()),
                s.marketGroups().stream().map(MarketGroup::getCode).collect(Collectors.toSet()),
                s.families().stream().map(ResourceFamily::getCode).collect(Collectors.toSet()));
        ResourceForms.Result read = ResourceForms.read(form, effectiveCode, catalog);
        if (!read.errors().isEmpty()) {
            return new SaveResult(effectiveCode, read.errors());
        }
        ResourceForms.Draft d = read.draft();
        Map<String, ProductionBuilding> buildingsByCode = byCode(s.buildings(), ProductionBuilding::getCode);
        Map<String, MarketGroup> groupsByCode = byCode(s.marketGroups(), MarketGroup::getCode);

        Resource r = isNew ? new Resource(effectiveCode) : resource;
        r.setName(d.name());
        r.setTier(d.tier());
        r.setGroup(d.group());
        r.setSubcategory(d.subcategory());
        r.setUnit(d.unit());
        r.setScope(d.scope());
        r.setMarketGroup(d.marketGroup() == null ? null : groupsByCode.get(d.marketGroup()));
        r.setVolatility(d.volatility());
        r.setStrategicValue(d.strategicValue());
        r.setExtractionBuilding(d.extractionBuilding() == null ? null : buildingsByCode.get(d.extractionBuilding()));
        r.setFamily(d.family() == null ? null : byCode(s.families(), ResourceFamily::getCode).get(d.family()));
        r.setStorageType(d.storageType());
        r.setNotes(d.notes());
        r = resources.save(r);

        Recipe recipe = s.graph().recipeOf(effectiveCode).orElse(null);
        if (d.hasRecipe()) {
            if (recipe == null) {
                recipe = new Recipe(ResourceCatalogViews.nextRecipeCode(s), r);
            }
            recipe.setBuilding(buildingsByCode.get(d.building()));
            recipe.setNotes(d.recipeNotes());
            recipe = recipes.save(recipe);
            replaceInputs(recipe, d.inputs(), byCode(s.resources(), Resource::getCode));
            replaceOutputs(recipe, d.coproducts(), byCode(s.resources(), Resource::getCode));
        } else if (recipe != null) {
            deleteRecipe(recipe);
        }
        return new SaveResult(effectiveCode, List.of());
    }

    /** Borra un recurso y su receta; no si es ingrediente de otra receta. */
    @Transactional
    public List<String> delete(String code) {
        ResourceCatalogViews.Snapshot s = snapshot();
        Resource r = s.graph().find(code).orElse(null);
        if (r == null) {
            return List.of("Ese recurso no existe.");
        }
        List<Resource> users = s.graph().usedIn(code);
        if (!users.isEmpty()) {
            return List.of("\"" + r.getName() + "\" es ingrediente de: " + names(users)
                    + ". Quítalo de esas recetas antes de borrarlo.");
        }
        List<Resource> makers = s.graph().coproductOf(code);
        if (!makers.isEmpty()) {
            return List.of("\"" + r.getName() + "\" sale como coproducto de: " + names(makers)
                    + ". Quítalo de esas recetas antes de borrarlo.");
        }
        s.graph().recipeOf(code).ifPresent(this::deleteRecipe);
        resources.delete(r);
        return List.of();
    }

    // ---------- Edificios de producción ----------

    /** Crea (code null) o cambia un edificio. */
    @Transactional
    public List<String> saveBuilding(String code, Map<String, String> form) {
        List<ProductionBuilding> all = buildings.findAll();
        ProductionBuilding b = code == null ? null : find(all, code, ProductionBuilding::getCode);
        if (code != null && b == null) {
            return List.of("Ese edificio no existe.");
        }
        List<String> errors = new ArrayList<>();
        String name = text(form, "name");
        String function = text(form, "function");
        checkName(name, ProductionBuilding.MAX_NAME, "un edificio", all.stream()
                .filter(x -> !Objects.equals(x.getCode(), code)).map(ProductionBuilding::getName).toList(), errors);
        checkLength(function, ProductionBuilding.MAX_FUNCTION, "La función", errors);
        if (!errors.isEmpty()) {
            return errors;
        }
        if (b == null) {
            b = new ProductionBuilding(ResourceCatalogViews.nextCode(ProductionBuilding.CODE_PREFIX,
                    all.stream().map(ProductionBuilding::getCode).toList(), 3), name, function);
        } else {
            b.setName(name);
            b.setFunction(function);
        }
        buildings.save(b);
        return List.of();
    }

    /** Borra un edificio; no si alguna receta lo usa o algún recurso se extrae en él. */
    @Transactional
    public List<String> deleteBuilding(String code) {
        ResourceCatalogViews.Snapshot s = snapshot();
        ProductionBuilding b = find(s.buildings(), code, ProductionBuilding::getCode);
        if (b == null) {
            return List.of("Ese edificio no existe.");
        }
        List<Resource> users = new ArrayList<>();
        s.recipes().stream().filter(rc -> Objects.equals(rc.getBuilding().getCode(), code))
                .forEach(rc -> users.add(rc.getProduct()));
        s.resources().stream().filter(r -> r.getExtractionBuilding() != null
                && Objects.equals(r.getExtractionBuilding().getCode(), code)).forEach(users::add);
        if (!users.isEmpty()) {
            return List.of("\"" + b.getName() + "\" produce o extrae: " + names(users)
                    + ". Cámbialos de edificio antes de borrarlo.");
        }
        buildings.delete(b);
        return List.of();
    }

    // ---------- Grupos de mercado ----------

    /** Crea (code null) o cambia un grupo de mercado. */
    @Transactional
    public List<String> saveMarketGroup(String code, Map<String, String> form) {
        List<MarketGroup> all = marketGroups.findAll();
        MarketGroup m = code == null ? null : find(all, code, MarketGroup::getCode);
        if (code != null && m == null) {
            return List.of("Ese grupo de mercado no existe.");
        }
        List<String> errors = new ArrayList<>();
        String name = text(form, "name");
        String demand = text(form, "demand");
        String volatility = text(form, "volatility");
        checkName(name, MarketGroup.MAX_NAME, "un grupo de mercado", all.stream()
                .filter(x -> !Objects.equals(x.getCode(), code)).map(MarketGroup::getName).toList(), errors);
        checkLength(demand, MarketGroup.MAX_DEMAND, "La demanda", errors);
        checkLength(volatility, MarketGroup.MAX_VOLATILITY, "La volatilidad", errors);
        if (!errors.isEmpty()) {
            return errors;
        }
        if (m == null) {
            m = new MarketGroup(ResourceCatalogViews.nextCode(MarketGroup.CODE_PREFIX,
                    all.stream().map(MarketGroup::getCode).toList(), 2), name, demand, volatility);
        } else {
            m.setName(name);
            m.setDemand(demand);
            m.setVolatility(volatility);
        }
        marketGroups.save(m);
        return List.of();
    }

    /** Borra un grupo de mercado; no si tiene recursos. */
    @Transactional
    public List<String> deleteMarketGroup(String code) {
        ResourceCatalogViews.Snapshot s = snapshot();
        MarketGroup m = find(s.marketGroups(), code, MarketGroup::getCode);
        if (m == null) {
            return List.of("Ese grupo de mercado no existe.");
        }
        List<Resource> members = s.resources().stream().filter(r -> r.getMarketGroup() != null
                && Objects.equals(r.getMarketGroup().getCode(), code)).toList();
        if (!members.isEmpty()) {
            return List.of("\"" + m.getName() + "\" tiene recursos: " + names(members)
                    + ". Cámbialos de grupo antes de borrarlo.");
        }
        marketGroups.delete(m);
        return List.of();
    }

    // ---------- Piezas ----------

    private ResourceCatalogViews.Snapshot snapshot() {
        return ResourceCatalogViews.Snapshot.of(resources.findAll(), recipes.findAll(), inputs.findAll(),
                outputs.findAll(), buildings.findAll(), marketGroups.findAll(), families.findAll());
    }

    private void replaceInputs(Recipe recipe, List<ResourceForms.DraftInput> draft, Map<String, Resource> byCode) {
        inputs.deleteAll(inputs.findByRecipeId(recipe.getId()));
        int position = 1;
        for (ResourceForms.DraftInput in : draft) {
            inputs.save(new RecipeInput(recipe, byCode.get(in.code()), position++, in.quantity()));
        }
    }

    private void replaceOutputs(Recipe recipe, List<ResourceForms.DraftInput> draft, Map<String, Resource> byCode) {
        outputs.deleteAll(outputs.findByRecipeId(recipe.getId()));
        int position = 1;
        for (ResourceForms.DraftInput c : draft) {
            outputs.save(new RecipeOutput(recipe, byCode.get(c.code()), position++, c.quantity()));
        }
    }

    private void deleteRecipe(Recipe recipe) {
        outputs.deleteAll(outputs.findByRecipeId(recipe.getId()));
        inputs.deleteAll(inputs.findByRecipeId(recipe.getId()));
        recipes.delete(recipe);
    }

    private static void checkName(String name, int max, String what, List<String> others, List<String> errors) {
        if (name.isEmpty() || name.length() > max) {
            errors.add("El nombre debe tener entre 1 y " + max + " caracteres.");
            return;
        }
        Set<String> taken = new HashSet<>();
        others.forEach(o -> taken.add(o.toLowerCase(java.util.Locale.ROOT)));
        if (taken.contains(name.toLowerCase(java.util.Locale.ROOT))) {
            errors.add("Ya hay " + what + " llamado \"" + name + "\".");
        }
    }

    private static void checkLength(String value, int max, String label, List<String> errors) {
        if (value.length() > max) {
            errors.add(label + ": como mucho " + max + " caracteres.");
        }
    }

    private static String names(List<Resource> list) {
        return list.stream().map(Resource::getName).distinct().sorted().collect(Collectors.joining(", "));
    }

    private static <T> Map<String, T> byCode(List<T> list, java.util.function.Function<T, String> code) {
        Map<String, T> map = new HashMap<>();
        list.forEach(x -> map.put(code.apply(x), x));
        return map;
    }

    private static <T> T find(List<T> list, String code, java.util.function.Function<T, String> codeOf) {
        return list.stream().filter(x -> Objects.equals(codeOf.apply(x), code)).findFirst().orElse(null);
    }

    private static String text(Map<String, String> form, String key) {
        String v = form.get(key);
        return v == null ? "" : v.trim();
    }
}
