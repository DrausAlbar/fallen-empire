package com.microgames.fallenempire.admin;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import com.microgames.fallenempire.economy.catalog.Rating;
import com.microgames.fallenempire.economy.catalog.Resource;
import com.microgames.fallenempire.economy.catalog.ResourceGraph;
import com.microgames.fallenempire.economy.catalog.ResourceGroup;
import com.microgames.fallenempire.economy.catalog.ResourceScope;
import com.microgames.fallenempire.economy.catalog.ResourceTier;
import com.microgames.fallenempire.economy.catalog.ResourceUnit;
import com.microgames.fallenempire.economy.catalog.StorageType;

/**
 * Formulario de un recurso de la pestaña Recursos: lee lo enviado, lo valida contra el catálogo actual y devuelve un
 * borrador listo para guardar o la lista de errores (si hay alguno no se guarda nada). Sin base de datos.
 *
 * Campos: name, tier, group, subcategory, unit, scope, marketGroup, volatility, strategicValue, extractionBuilding,
 * family (familia de los extraíbles, vacía si no sale de las fuentes de los planetas), notes, hasRecipe, building, recipeNotes y, por cada fila de ingrediente i (1..MAX_INGREDIENTS), ing{i} (código del
 * recurso) y qty{i} (cantidad por lote, vacía = por definir).
 */
final class ResourceForms {

    /** Filas de ingrediente del formulario (las recetas del catálogo tienen de 2 a 5). */
    static final int MAX_INGREDIENTS = 8;
    /** Filas de coproducto del formulario. */
    static final int MAX_COPRODUCTS = 3;

    private ResourceForms() {
    }

    /** Ingrediente leído: código del recurso y cantidad por lote (null = por definir). */
    record DraftInput(String code, Double quantity) {
    }

    /** Recurso leído y válido; los grupos de mercado y edificios van por código. */
    record Draft(String name, ResourceTier tier, ResourceGroup group, String subcategory, ResourceUnit unit,
                 ResourceScope scope, String marketGroup, Rating volatility, Rating strategicValue,
                 String extractionBuilding, String family, StorageType storageType, String notes, boolean hasRecipe,
                 String building, String recipeNotes, List<DraftInput> inputs, List<DraftInput> coproducts) {
    }

    record Result(Draft draft, List<String> errors) {
    }

    /** Lo que hace falta saber del catálogo para validar. */
    record Catalog(ResourceGraph graph, Set<String> buildingCodes, Set<String> marketGroupCodes,
                   Set<String> familyCodes) {
    }

    /** Lee y valida el formulario del recurso {@code code} (el propuesto, si es nuevo). */
    static Result read(Map<String, String> form, String code, Catalog catalog) {
        List<String> errors = new ArrayList<>();

        String name = text(form, "name");
        if (name.isEmpty() || name.length() > Resource.MAX_NAME) {
            errors.add("El nombre debe tener entre 1 y " + Resource.MAX_NAME + " caracteres.");
        } else if (catalog.graph().resources().stream()
                .anyMatch(r -> !r.getCode().equals(code) && r.getName().equalsIgnoreCase(name))) {
            errors.add("Ya hay un recurso llamado \"" + name + "\".");
        }
        ResourceTier tier = parse(ResourceTier.class, form.get("tier"), "Nivel", errors);
        ResourceGroup group = parse(ResourceGroup.class, form.get("group"), "Grupo", errors);
        ResourceUnit unit = parse(ResourceUnit.class, form.get("unit"), "Unidad", errors);
        ResourceScope scope = parse(ResourceScope.class, form.get("scope"), "Ámbito", errors);
        Rating strategic = parse(Rating.class, form.get("strategicValue"), "Valor estratégico", errors);
        String subcategory = limited(form, "subcategory", "La subcategoría", Resource.MAX_SUBCATEGORY, errors);
        String notes = limited(form, "notes", "Las observaciones", Resource.MAX_NOTES, errors);

        // Mercado: solo las mercancías llevan grupo de mercado y volatilidad.
        String market = null;
        Rating volatility = null;
        if (scope != null && scope.isTradable()) {
            market = text(form, "marketGroup");
            if (market.isEmpty()) {
                errors.add("Una mercancía necesita grupo de mercado.");
            } else if (!catalog.marketGroupCodes().contains(market)) {
                errors.add("Ese grupo de mercado no existe.");
            }
            volatility = parse(Rating.class, form.get("volatility"), "Volatilidad", errors);
            if (volatility == Rating.SPECIAL) {
                errors.add("La volatilidad va de Baja a Muy alta.");
            }
        }

        String extraction = text(form, "extractionBuilding");
        if (!extraction.isEmpty() && !catalog.buildingCodes().contains(extraction)) {
            errors.add("El edificio de extracción no existe.");
        }
        String family = text(form, "family");
        if (!family.isEmpty() && !catalog.familyCodes().contains(family)) {
            errors.add("Esa familia de recursos no existe.");
        }

        StorageType storage = text(form, "storageType").isEmpty() ? null
                : parse(StorageType.class, form.get("storageType"), "Almacén", errors);

        boolean hasRecipe = "true".equals(form.get("hasRecipe"));
        String building = null;
        String recipeNotes = "";
        List<DraftInput> inputs = List.of();
        List<DraftInput> coproducts = List.of();
        if (hasRecipe) {
            building = text(form, "building");
            if (building.isEmpty()) {
                errors.add("La receta necesita un edificio que la fabrique.");
            } else if (!catalog.buildingCodes().contains(building)) {
                errors.add("El edificio de la receta no existe.");
            }
            recipeNotes = limited(form, "recipeNotes", "Las notas de la receta", Resource.MAX_NOTES, errors);
            inputs = ingredients(form, code, catalog, errors);
            coproducts = coproducts(form, code, catalog, inputs, errors);
        }

        Draft draft = errors.isEmpty()
                ? new Draft(name, tier, group, subcategory, unit, scope, market, volatility, strategic,
                        extraction.isEmpty() ? null : extraction, family.isEmpty() ? null : family, storage, notes, hasRecipe, building, recipeNotes, inputs,
                        coproducts)
                : null;
        return new Result(draft, List.copyOf(errors));
    }

    /** Lo enviado, tal cual, para volver a mostrar el formulario con sus errores. */
    static ResourceViews.Form echo(Map<String, String> form, String code, boolean isNew, String recipeCode) {
        List<ResourceViews.IngredientRow> rows = new ArrayList<>();
        for (int i = 1; i <= MAX_INGREDIENTS; i++) {
            rows.add(new ResourceViews.IngredientRow(text(form, "ing" + i), text(form, "qty" + i)));
        }
        List<ResourceViews.IngredientRow> cops = new ArrayList<>();
        for (int i = 1; i <= MAX_COPRODUCTS; i++) {
            cops.add(new ResourceViews.IngredientRow(text(form, "cop" + i), text(form, "copqty" + i)));
        }
        return new ResourceViews.Form(code, isNew, text(form, "name"), text(form, "tier"), text(form, "group"),
                text(form, "subcategory"), text(form, "unit"), text(form, "scope"), text(form, "marketGroup"),
                text(form, "volatility"), text(form, "strategicValue"), text(form, "extractionBuilding"),
                text(form, "family"), text(form, "storageType"), "true".equals(form.get("hasRecipe")), recipeCode, text(form, "building"), text(form, "recipeNotes"),
                text(form, "notes"), rows, cops);
    }

    // ---------- Piezas ----------

    private static List<DraftInput> ingredients(Map<String, String> form, String code, Catalog catalog,
                                                List<String> errors) {
        List<DraftInput> inputs = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (int i = 1; i <= MAX_INGREDIENTS; i++) {
            String ing = text(form, "ing" + i);
            String qty = text(form, "qty" + i);
            if (ing.isEmpty()) {
                if (!qty.isEmpty()) {
                    errors.add("Ingrediente " + i + ": tiene cantidad pero no recurso.");
                }
                continue;
            }
            Resource r = catalog.graph().find(ing).orElse(null);
            if (r == null) {
                errors.add("Ingrediente " + i + ": ese recurso no existe.");
                continue;
            }
            if (ing.equals(code)) {
                errors.add("Un recurso no puede ser ingrediente de su propia receta.");
                continue;
            }
            if (!seen.add(ing)) {
                errors.add("\"" + r.getName() + "\" está repetido en la receta.");
                continue;
            }
            if (r.getScope() == ResourceScope.PROGRESS) {
                errors.add("\"" + r.getName() + "\" es de progreso: no puede ser ingrediente.");
                continue;
            }
            inputs.add(new DraftInput(ing, quantity(qty, "Ingrediente " + i, true, errors)));
        }
        if (inputs.isEmpty()) {
            errors.add("La receta necesita al menos un ingrediente.");
        } else if (catalog.graph().wouldCreateCycle(code, inputs.stream().map(DraftInput::code).toList())) {
            errors.add("La receta cerraría un ciclo: algún ingrediente ya necesita este recurso para fabricarse.");
        }
        return inputs;
    }

    /**
     * Coproductos: otro recurso, no el producto ni un ingrediente, sin repetir, que no sea de progreso, con cantidad
     * por lote (obligatoria) y que no necesite el producto para fabricarse (su precio se descuenta del producto).
     */
    private static List<DraftInput> coproducts(Map<String, String> form, String code, Catalog catalog,
                                               List<DraftInput> inputs, List<String> errors) {
        List<DraftInput> out = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        inputs.forEach(i -> seen.add(i.code()));
        for (int i = 1; i <= MAX_COPRODUCTS; i++) {
            String cop = text(form, "cop" + i);
            String qty = text(form, "copqty" + i);
            if (cop.isEmpty()) {
                if (!qty.isEmpty()) {
                    errors.add("Coproducto " + i + ": tiene cantidad pero no recurso.");
                }
                continue;
            }
            Resource r = catalog.graph().find(cop).orElse(null);
            if (r == null) {
                errors.add("Coproducto " + i + ": ese recurso no existe.");
            } else if (cop.equals(code)) {
                errors.add("Un recurso no puede ser coproducto de su propia receta.");
            } else if (!seen.add(cop)) {
                errors.add("\"" + r.getName() + "\" ya está en la receta: un coproducto no puede ser ingrediente ni repetirse.");
            } else if (r.getScope() == ResourceScope.PROGRESS) {
                errors.add("\"" + r.getName() + "\" es de progreso: no puede ser coproducto.");
            } else if (catalog.graph().wouldCreateCycle(code, List.of(cop))) {
                errors.add("\"" + r.getName() + "\" necesita este recurso para fabricarse: no puede ser su coproducto.");
            } else {
                Double q = quantity(qty, "Coproducto " + i, false, errors);
                if (q == null && qty.isEmpty()) {
                    errors.add("Coproducto " + i + ": necesita su cantidad por lote.");
                } else if (q != null) {
                    out.add(new DraftInput(cop, q));
                }
            }
        }
        return out;
    }

    private static Double quantity(String raw, String label, boolean optional, List<String> errors) {
        if (raw.isEmpty()) {
            return null;
        }
        try {
            double v = Double.parseDouble(raw.replace(',', '.'));
            if (Double.isFinite(v) && v > 0) {
                return v;
            }
        } catch (NumberFormatException e) {
            // cae al error de abajo
        }
        errors.add(label + ": la cantidad debe ser un número mayor que 0" + (optional ? " (o vacía, por definir)." : "."));
        return null;
    }

    private static <E extends Enum<E>> E parse(Class<E> type, String raw, String label, List<String> errors) {
        if (raw == null || raw.isBlank()) {
            errors.add(label + ": elige una opción.");
            return null;
        }
        try {
            return Enum.valueOf(type, raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            errors.add(label + ": opción no válida.");
            return null;
        }
    }

    private static String limited(Map<String, String> form, String key, String label, int max, List<String> errors) {
        String v = text(form, key);
        if (v.length() > max) {
            errors.add(label + ": como mucho " + max + " caracteres.");
        }
        return v;
    }

    private static String text(Map<String, String> form, String key) {
        String v = form.get(key);
        return v == null ? "" : v.trim();
    }
}
