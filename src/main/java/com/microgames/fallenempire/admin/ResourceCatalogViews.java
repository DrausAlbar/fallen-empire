package com.microgames.fallenempire.admin;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import com.microgames.fallenempire.economy.catalog.MarketGroup;
import com.microgames.fallenempire.economy.catalog.ProductionBuilding;
import com.microgames.fallenempire.economy.catalog.Rating;
import com.microgames.fallenempire.economy.catalog.Recipe;
import com.microgames.fallenempire.economy.catalog.RecipeInput;
import com.microgames.fallenempire.economy.catalog.RecipeOutput;
import com.microgames.fallenempire.economy.catalog.Resource;
import com.microgames.fallenempire.economy.catalog.ResourceFamily;
import com.microgames.fallenempire.economy.catalog.ResourceGraph;
import com.microgames.fallenempire.economy.catalog.ResourceGroup;
import com.microgames.fallenempire.economy.catalog.ResourceScope;
import com.microgames.fallenempire.economy.catalog.ResourceTier;
import com.microgames.fallenempire.economy.catalog.ResourceUnit;
import com.microgames.fallenempire.economy.catalog.StorageType;

/**
 * Vistas de la pestaña Recursos a partir de una foto del catálogo de economía (sin base de datos): listado por nivel
 * con sus avisos, ficha de un recurso con su cadena (ingredientes → recurso → recetas donde se usa, y la cadena
 * completa a cada lado), formularios y sus opciones, edificios de producción y grupos de mercado.
 */
final class ResourceCatalogViews {

    private ResourceCatalogViews() {
    }

    /** El catálogo entero, leído de una vez. */
    record Snapshot(List<Resource> resources, List<Recipe> recipes, List<RecipeInput> inputs,
                    List<ProductionBuilding> buildings, List<MarketGroup> marketGroups, List<ResourceFamily> families,
                    ResourceGraph graph) {

        static Snapshot of(List<Resource> resources, List<Recipe> recipes, List<RecipeInput> inputs,
                           List<ProductionBuilding> buildings, List<MarketGroup> marketGroups,
                           List<ResourceFamily> families) {
            return of(resources, recipes, inputs, List.of(), buildings, marketGroups, families);
        }

        static Snapshot of(List<Resource> resources, List<Recipe> recipes, List<RecipeInput> inputs,
                           List<RecipeOutput> outputs, List<ProductionBuilding> buildings,
                           List<MarketGroup> marketGroups, List<ResourceFamily> families) {
            return new Snapshot(sorted(resources, Resource::getCode), recipes, inputs,
                    sorted(buildings, ProductionBuilding::getCode), sorted(marketGroups, MarketGroup::getCode),
                    sorted(families, ResourceFamily::getCode), ResourceGraph.of(resources, recipes, inputs, outputs));
        }

        private static <T> List<T> sorted(List<T> list, java.util.function.Function<T, String> code) {
            List<T> copy = new ArrayList<>(list);
            copy.sort(Comparator.comparing(code));
            return copy;
        }
    }

    // ---------- Listado ----------

    static ResourceViews.Index index(Snapshot s) {
        ResourceGraph g = s.graph();
        Map<ResourceTier, List<ResourceViews.Row>> byTier = new LinkedHashMap<>();
        for (ResourceTier t : ResourceTier.values()) {
            byTier.put(t, new ArrayList<>());
        }
        int maxDepth = 0;
        for (Resource r : s.resources()) {
            int depth = g.depth(r.getCode());
            maxDepth = Math.max(maxDepth, depth);
            byTier.get(r.getTier()).add(new ResourceViews.Row(r.getCode(), r.getName(), r.getTier().getLabel(),
                    r.getGroup().getLabel(), r.getSubcategory(), r.getScope().getLabel(),
                    r.getMarketGroup() == null ? "—" : r.getMarketGroup().getName(), origin(g, r), depth,
                    g.usedIn(r.getCode()).size(), !problems(g, r).isEmpty()));
        }
        List<ResourceViews.TierSection> sections = new ArrayList<>();
        byTier.forEach((t, rows) -> {
            if (!rows.isEmpty()) {
                sections.add(new ResourceViews.TierSection(t.name(), tierTitle(t), rows));
            }
        });
        List<ResourceViews.Warning> warnings = new ArrayList<>();
        for (Resource r : s.resources()) {
            for (String p : problems(g, r)) {
                warnings.add(new ResourceViews.Warning(r.getCode(), r.getName(), p));
            }
        }
        for (List<String> cycle : g.cycles()) {
            warnings.add(new ResourceViews.Warning(null, "Ciclo", String.join(" → ", cycle)));
        }
        int withoutQuantity = (int) s.inputs().stream().filter(i -> i.getQuantity() == null).count();
        return new ResourceViews.Index(sections, warnings, s.resources().size(), s.recipes().size(),
                s.buildings().size(), s.marketGroups().size(), maxDepth, s.inputs().size(), withoutQuantity);
    }

    /** Lo que le falta a un recurso para estar completo (vacío si nada). */
    static List<String> problems(ResourceGraph g, Resource r) {
        List<String> out = new ArrayList<>();
        boolean recipe = g.recipeOf(r.getCode()).isPresent();
        if (r.getScope() != ResourceScope.PROGRESS && !recipe && r.getExtractionBuilding() == null
                && g.coproductOf(r.getCode()).isEmpty()) {
            out.add("No tiene origen: ni receta, ni edificio que lo extraiga o lo genere, ni sale como coproducto.");
        }
        if (recipe && g.inputsOf(r.getCode()).isEmpty()) {
            out.add("Su receta no tiene ingredientes.");
        }
        if (r.getScope().isTradable() && r.getMarketGroup() == null) {
            out.add("Es una mercancía sin grupo de mercado.");
        }
        return out;
    }

    private static String origin(ResourceGraph g, Resource r) {
        Recipe recipe = g.recipeOf(r.getCode()).orElse(null);
        if (recipe != null) {
            return "Receta · " + recipe.getBuilding().getName();
        }
        if (r.getExtractionBuilding() != null) {
            return (r.isCultivated() ? "Cultivo · " : "Extracción · ") + r.getExtractionBuilding().getName();
        }
        if (!g.coproductOf(r.getCode()).isEmpty()) {
            return "Coproducto · " + g.coproductOf(r.getCode()).stream().map(Resource::getName)
                    .collect(java.util.stream.Collectors.joining(", "));
        }
        return r.getScope() == ResourceScope.PROGRESS ? "—" : "Sin origen";
    }

    private static String tierTitle(ResourceTier t) {
        return switch (t) {
            case T0 -> "T0 · Infraestructura";
            case T1 -> "T1 · Materias primas";
            case T2 -> "T2 · Materiales refinados";
            case T3 -> "T3 · Componentes industriales";
            case T4 -> "T4 · Productos manufacturados";
            case SPECIAL -> "Especiales · Progreso";
        };
    }

    // ---------- Ficha y cadena ----------

    static ResourceViews.Detail detail(Snapshot s, String code) {
        ResourceGraph g = s.graph();
        Resource r = g.find(code).orElse(null);
        if (r == null) {
            return null;
        }
        int depth = g.depth(code);
        List<AdminView.Stat> facts = List.of(
                new AdminView.Stat("Nivel", r.getTier().getLabel()),
                new AdminView.Stat("Grupo", r.getGroup().getLabel()),
                new AdminView.Stat("Subcategoría", r.getSubcategory().isEmpty() ? "—" : r.getSubcategory()),
                new AdminView.Stat("Unidad", r.getUnit().getLabel()),
                new AdminView.Stat("Ámbito", r.getScope().getLabel()),
                new AdminView.Stat("Grupo de mercado", r.getMarketGroup() == null ? "—" : r.getMarketGroup().getName()),
                new AdminView.Stat("Volatilidad", r.getVolatility() == null ? "—" : r.getVolatility().getLabel()),
                new AdminView.Stat("Valor estratégico", r.getStrategicValue().getLabel()),
                new AdminView.Stat("Familia", r.getFamily() == null ? "No se extrae de fuentes" : r.getFamily().getName()),
                new AdminView.Stat("Almacén", r.getStorageType().getLabel()),
                new AdminView.Stat("Profundidad", String.valueOf(depth)));

        Recipe recipe = g.recipeOf(code).orElse(null);
        List<ResourceViews.Link> inputs = g.inputsOf(code).stream()
                .map(in -> link(g, in.resource(), in.quantity() == null ? "por definir"
                        : EditFields.plain(in.quantity()) + " " + in.resource().getUnit().getLabel()))
                .toList();
        List<ResourceViews.Link> uses = g.usedIn(code).stream()
                .map(p -> link(g, p, g.recipeOf(p.getCode()).map(x -> x.getBuilding().getName()).orElse("")))
                .toList();
        ResourceViews.Chain chain = new ResourceViews.Chain(inputs,
                recipe == null ? null : recipe.getCode(),
                recipe == null ? null : recipe.getBuilding().getName(),
                recipe == null ? "" : recipe.getNotes(),
                r.getExtractionBuilding() == null ? null : r.getExtractionBuilding().getName(),
                uses, layers(g, g.upstream(code)),
                g.rawMaterials(code).stream().map(x -> link(g, x, "")).toList(),
                layers(g, g.downstream(code)),
                g.coproductsOf(code).stream().map(c -> link(g, c.resource(), EditFields.plain(c.quantity()) + " "
                        + c.resource().getUnit().getLabel() + " por lote")).toList(),
                g.coproductOf(code).stream().map(p -> link(g, p, g.recipeOf(p.getCode())
                        .map(x -> x.getBuilding().getName()).orElse(""))).toList());
        return new ResourceViews.Detail(r.getCode(), r.getName(), r.getTier().getLabel(), r.getScope().getLabel(),
                depth, facts, r.getNotes(), chain);
    }

    private static List<ResourceViews.Layer> layers(ResourceGraph g, List<ResourceGraph.Layer> layers) {
        return layers.stream().map(l -> new ResourceViews.Layer(l.depth(),
                l.resources().stream().map(r -> link(g, r, "")).toList())).toList();
    }

    private static ResourceViews.Link link(ResourceGraph g, Resource r, String detail) {
        return new ResourceViews.Link(r.getCode(), r.getName(), r.getTier().getLabel(), g.depth(r.getCode()), detail);
    }

    // ---------- Formularios ----------

    /** Formulario de un recurso existente, con sus valores guardados. */
    static ResourceViews.Form form(Snapshot s, String code) {
        ResourceGraph g = s.graph();
        Resource r = g.find(code).orElse(null);
        if (r == null) {
            return null;
        }
        Recipe recipe = g.recipeOf(code).orElse(null);
        List<ResourceViews.IngredientRow> rows = new ArrayList<>();
        for (ResourceGraph.Input in : g.inputsOf(code)) {
            rows.add(new ResourceViews.IngredientRow(in.resource().getCode(),
                    in.quantity() == null ? "" : EditFields.plain(in.quantity())));
        }
        pad(rows);
        List<ResourceViews.IngredientRow> cops = new ArrayList<>();
        for (ResourceGraph.Output c : g.coproductsOf(code)) {
            cops.add(new ResourceViews.IngredientRow(c.resource().getCode(), EditFields.plain(c.quantity())));
        }
        padCoproducts(cops);
        return new ResourceViews.Form(r.getCode(), false, r.getName(), r.getTier().name(), r.getGroup().name(),
                r.getSubcategory(), r.getUnit().name(), r.getScope().name(),
                r.getMarketGroup() == null ? "" : r.getMarketGroup().getCode(),
                r.getVolatility() == null ? "" : r.getVolatility().name(), r.getStrategicValue().name(),
                r.getExtractionBuilding() == null ? "" : r.getExtractionBuilding().getCode(),
                r.getFamily() == null ? "" : r.getFamily().getCode(),
                r.getChosenStorageType() == null ? "" : r.getChosenStorageType().name(), recipe != null, recipe == null ? null : recipe.getCode(),
                recipe == null ? "" : recipe.getBuilding().getCode(), recipe == null ? "" : recipe.getNotes(),
                r.getNotes(), rows, cops);
    }

    /** Formulario vacío para un recurso nuevo, con el siguiente código libre. */
    static ResourceViews.Form newForm(Snapshot s) {
        List<ResourceViews.IngredientRow> rows = new ArrayList<>();
        pad(rows);
        List<ResourceViews.IngredientRow> cops = new ArrayList<>();
        padCoproducts(cops);
        return new ResourceViews.Form(nextResourceCode(s), true, "", ResourceTier.T1.name(),
                ResourceGroup.RAW_MATERIAL.name(), "", ResourceUnit.UNIT.name(), ResourceScope.GOOD.name(), "",
                Rating.MEDIUM.name(), Rating.MEDIUM.name(), "", "", "", false, null, "", "", "", rows, cops);
    }

    static String nextResourceCode(Snapshot s) {
        return nextCode(Resource.CODE_PREFIX, s.resources().stream().map(Resource::getCode).toList(), 3);
    }

    static String nextRecipeCode(Snapshot s) {
        return nextCode(Recipe.CODE_PREFIX, s.recipes().stream().map(Recipe::getCode).toList(), 3);
    }

    /** Siguiente código libre: el prefijo y el número más alto + 1, con {@code width} cifras (RES063, GM19…). */
    static String nextCode(String prefix, List<String> codes, int width) {
        int max = -1;
        for (String c : codes) {
            if (c != null && c.startsWith(prefix)) {
                try {
                    max = Math.max(max, Integer.parseInt(c.substring(prefix.length())));
                } catch (NumberFormatException e) {
                    // código con otro formato: no cuenta
                }
            }
        }
        return prefix + String.format("%0" + width + "d", max + 1);
    }

    private static void padCoproducts(List<ResourceViews.IngredientRow> rows) {
        while (rows.size() < ResourceForms.MAX_COPRODUCTS) {
            rows.add(new ResourceViews.IngredientRow("", ""));
        }
    }

    private static void pad(List<ResourceViews.IngredientRow> rows) {
        while (rows.size() < ResourceForms.MAX_INGREDIENTS) {
            rows.add(new ResourceViews.IngredientRow("", ""));
        }
    }

    static ResourceViews.Choices choices(Snapshot s) {
        List<ResourceViews.Choice> tiers = new ArrayList<>();
        for (ResourceTier t : ResourceTier.values()) {
            tiers.add(new ResourceViews.Choice(t.name(), t.getLabel()));
        }
        List<ResourceViews.Choice> groups = new ArrayList<>();
        for (ResourceGroup gr : ResourceGroup.values()) {
            groups.add(new ResourceViews.Choice(gr.name(), gr.getLabel()));
        }
        List<ResourceViews.Choice> units = new ArrayList<>();
        for (ResourceUnit u : ResourceUnit.values()) {
            units.add(new ResourceViews.Choice(u.name(), u.getLabel()));
        }
        List<ResourceViews.Choice> scopes = new ArrayList<>();
        for (ResourceScope sc : ResourceScope.values()) {
            scopes.add(new ResourceViews.Choice(sc.name(), sc.getLabel() + " — " + sc.getDescription()));
        }
        List<ResourceViews.Choice> volatilities = new ArrayList<>();
        List<ResourceViews.Choice> strategic = new ArrayList<>();
        for (Rating rt : Rating.values()) {
            if (rt != Rating.SPECIAL) {
                volatilities.add(new ResourceViews.Choice(rt.name(), rt.getLabel()));
            }
            strategic.add(new ResourceViews.Choice(rt.name(), rt.getLabel()));
        }
        List<ResourceViews.Choice> markets = s.marketGroups().stream()
                .map(m -> new ResourceViews.Choice(m.getCode(), m.getName())).toList();
        List<ResourceViews.Choice> buildings = s.buildings().stream()
                .map(b -> new ResourceViews.Choice(b.getCode(), b.getName() + " (" + b.getCode() + ")")).toList();
        List<ResourceViews.Choice> families = s.families().stream()
                .map(f -> new ResourceViews.Choice(f.getCode(), f.getName())).toList();
        List<ResourceViews.Choice> storage = StorageType.choices().stream()
                .map(t -> new ResourceViews.Choice(t.name(), t.getLabel())).toList();
        List<ResourceViews.ChoiceGroup> resources = new ArrayList<>();
        for (ResourceTier t : ResourceTier.values()) {
            List<ResourceViews.Choice> list = s.resources().stream().filter(r -> r.getTier() == t)
                    .map(r -> new ResourceViews.Choice(r.getCode(), r.getName() + " (" + r.getCode() + ")")).toList();
            if (!list.isEmpty()) {
                resources.add(new ResourceViews.ChoiceGroup(tierTitle(t), list));
            }
        }
        return new ResourceViews.Choices(tiers, groups, units, scopes, markets, volatilities, strategic, buildings,
                families, storage, resources, ResourceForms.MAX_INGREDIENTS, ResourceForms.MAX_COPRODUCTS);
    }

    // ---------- Edificios y grupos de mercado ----------

    static List<ResourceViews.BuildingRow> buildings(Snapshot s) {
        ResourceGraph g = s.graph();
        List<ResourceViews.BuildingRow> rows = new ArrayList<>();
        for (ProductionBuilding b : s.buildings()) {
            List<ResourceViews.Link> extracts = s.resources().stream()
                    .filter(r -> r.getExtractionBuilding() != null
                            && Objects.equals(r.getExtractionBuilding().getCode(), b.getCode()))
                    .map(r -> link(g, r, "")).toList();
            List<ResourceViews.Link> makes = s.recipes().stream()
                    .filter(rc -> Objects.equals(rc.getBuilding().getCode(), b.getCode()))
                    .map(Recipe::getProduct).sorted(Comparator.comparing(Resource::getCode))
                    .map(r -> link(g, r, "")).toList();
            rows.add(new ResourceViews.BuildingRow(b.getCode(), b.getName(), b.getFunction(), extracts, makes));
        }
        return rows;
    }

    static List<ResourceViews.MarketGroupRow> marketGroups(Snapshot s) {
        ResourceGraph g = s.graph();
        List<ResourceViews.MarketGroupRow> rows = new ArrayList<>();
        for (MarketGroup m : s.marketGroups()) {
            List<ResourceViews.Link> members = s.resources().stream()
                    .filter(r -> r.getMarketGroup() != null && Objects.equals(r.getMarketGroup().getCode(), m.getCode()))
                    .map(r -> link(g, r, "")).toList();
            rows.add(new ResourceViews.MarketGroupRow(m.getCode(), m.getName(), m.getDemand(), m.getVolatility(),
                    members));
        }
        return rows;
    }
}
