package com.microgames.fallenempire.admin;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.microgames.fallenempire.economy.catalog.NeedTier;
import com.microgames.fallenempire.economy.catalog.ProductionBuilding;
import com.microgames.fallenempire.economy.catalog.ProductionBuildingRepository;
import com.microgames.fallenempire.economy.ReferencePrices;
import com.microgames.fallenempire.economy.catalog.Recipe;
import com.microgames.fallenempire.economy.catalog.RecipeInput;
import com.microgames.fallenempire.economy.catalog.RecipeInputRepository;
import com.microgames.fallenempire.economy.catalog.RecipeOutput;
import com.microgames.fallenempire.economy.catalog.RecipeOutputRepository;
import com.microgames.fallenempire.economy.catalog.RecipeRepository;
import com.microgames.fallenempire.economy.catalog.Resource;
import com.microgames.fallenempire.economy.catalog.ResourceRepository;
import com.microgames.fallenempire.economy.catalog.ResourceScope;
import com.microgames.fallenempire.economy.catalog.ResourceTier;
import com.microgames.fallenempire.economy.rules.BatchRates;
import com.microgames.fallenempire.economy.rules.PriceModel;
import com.microgames.fallenempire.economy.rules.ProcessingCost;

/**
 * Pestaña Economía → Producción y precios (docs/plan-colonias.md 4.6b): precios base de las materias primas, lotes
 * de cada receta (cantidad y pulsos), extracción por pulso y necesidades de la población, con el precio de
 * referencia calculado ({@link PriceModel}). Cada bloque se guarda entero: si un valor no vale, no se guarda nada.
 */
@Service
public class AdminEconomyService {

    private final ResourceRepository resources;
    private final RecipeRepository recipes;
    private final RecipeInputRepository inputs;
    private final ProductionBuildingRepository buildings;
    private final RecipeOutputRepository outputs;

    public AdminEconomyService(ResourceRepository resources, RecipeRepository recipes, RecipeInputRepository inputs,
                               ProductionBuildingRepository buildings, RecipeOutputRepository outputs) {
        this.outputs = outputs;
        this.resources = resources;
        this.recipes = recipes;
        this.inputs = inputs;
        this.buildings = buildings;
    }

    public record Option(String value, String label) {
    }

    public record RawRow(String code, String name, String tier, String basePrice, String price) {
    }

    public record RecipeRow(String code, String product, String building, String output, int pulses, String perPulse,
                            String ingredients, String price, String coproducts) {
    }

    public record ExtractionRow(String code, String name, String perPulse, String resources) {
    }

    public record NeedRow(String code, String name, String tier, String per1000) {
    }

    public record Page(List<RawRow> raws, List<RecipeRow> recipes, List<ExtractionRow> extraction,
                       List<NeedRow> needs, List<Option> tiers, String valueAdded, int minProductSharePercent) {
    }

    @Transactional(readOnly = true)
    public Page page() {
        List<Resource> all = resources.findAll().stream().sorted(Comparator.comparing(Resource::getCode)).toList();
        List<Recipe> allRecipes = recipes.findAll().stream().sorted(Comparator.comparing(Recipe::getCode)).toList();
        Map<Long, List<RecipeInput>> byRecipe = new HashMap<>();
        inputs.findAll().forEach(i -> byRecipe.computeIfAbsent(i.getRecipe().getId(), k -> new ArrayList<>()).add(i));
        byRecipe.values().forEach(l -> l.sort(Comparator.comparingInt(RecipeInput::getPosition)));
        Map<Long, List<RecipeOutput>> outputsByRecipe = RecipeOutput.byRecipe(outputs.findAll());
        Map<String, Double> prices = PriceModel.prices(ReferencePrices.nodes(all, allRecipes, byRecipe,
                outputsByRecipe));
        Set<Long> withRecipe = new HashSet<>();
        allRecipes.forEach(r -> withRecipe.add(r.getProduct().getId()));

        // Materias primas: sin receta, o extraíbles aunque tengan receta (el vegetal de la granja hidropónica).
        List<RawRow> raws = all.stream()
                .filter(r -> (!withRecipe.contains(r.getId()) || r.getExtractionBuilding() != null)
                        && r.getScope() != ResourceScope.PROGRESS)
                .map(r -> new RawRow(r.getCode(), r.getName(), r.getTier().name(), number(r.getBasePrice()),
                        money(prices.get(r.getCode()))))
                .toList();
        List<RecipeRow> recipeRows = allRecipes.stream().map(r -> new RecipeRow(r.getCode(), r.getProduct().getName(),
                r.getBuilding().getName(), number(r.getOutputQuantity()), r.getPulsesPerBatch(),
                number(BatchRates.lotsPerPulse(r.getProduct().getTier()) * r.getOutputQuantity()
                        / Math.max(1, r.getPulsesPerBatch())),
                ingredients(byRecipe.getOrDefault(r.getId(), List.of())),
                money(prices.get(r.getProduct().getCode())),
                coproducts(outputsByRecipe.getOrDefault(r.getId(), List.of())))).toList();
        Map<String, List<String>> extracted = new HashMap<>();
        all.stream().filter(r -> r.getExtractionBuilding() != null).forEach(r -> extracted
                .computeIfAbsent(r.getExtractionBuilding().getCode(), k -> new ArrayList<>()).add(r.getName()));
        List<ExtractionRow> extraction = buildings.findAll().stream()
                .filter(b -> extracted.containsKey(b.getCode()))
                .sorted(Comparator.comparing(ProductionBuilding::getCode))
                .map(b -> new ExtractionRow(b.getCode(), b.getName(), number(b.getExtractionPerPulse()),
                        String.join(", ", extracted.get(b.getCode()))))
                .toList();
        List<NeedRow> needs = all.stream().filter(r -> r.getScope() == ResourceScope.GOOD)
                .map(r -> new NeedRow(r.getCode(), r.getName(), r.getNeedTier() == null ? "" : r.getNeedTier().name(),
                        number(r.getNeedPer1000())))
                .toList();
        List<Option> tiers = Arrays.stream(NeedTier.values()).map(t -> new Option(t.name(), t.getLabel())).toList();
        return new Page(raws, recipeRows, extraction, needs, tiers, valueAdded(),
                (int) Math.round(PriceModel.MIN_PRODUCT_SHARE * 100));
    }

    /** El aumento de valor de cada nivel de producto, para la explicación de la pestaña. */
    private static String valueAdded() {
        return Stream.of(ResourceTier.T2, ResourceTier.T3, ResourceTier.T4)
                .map(t -> t.name() + " " + Math.round(ProcessingCost.valueAdded(t) * 100) + " %")
                .collect(Collectors.joining(", "));
    }

    /** Precio de referencia de cada recurso (por código). */
    @Transactional(readOnly = true)
    public Map<String, Double> prices() {
        List<Resource> all = resources.findAll();
        List<Recipe> allRecipes = recipes.findAll();
        Map<Long, List<RecipeInput>> byRecipe = new HashMap<>();
        inputs.findAll().forEach(i -> byRecipe.computeIfAbsent(i.getRecipe().getId(), k -> new ArrayList<>()).add(i));
        return PriceModel.prices(ReferencePrices.nodes(all, allRecipes, byRecipe,
                RecipeOutput.byRecipe(outputs.findAll())));
    }

    @Transactional
    public List<String> saveRaw(Map<String, String> form) {
        List<String> errors = new ArrayList<>();
        Map<Resource, Double> values = new HashMap<>();
        for (Resource r : resources.findAll()) {
            String raw = form.get("price_" + r.getCode());
            if (raw == null) {
                continue;
            }
            if (raw.isBlank()) {
                values.put(r, null);
                continue;
            }
            Double v = parse(raw, 0, "el precio base de " + r.getName(), errors);
            if (v != null) {
                values.put(r, v);
            }
        }
        if (errors.isEmpty()) {
            values.forEach(Resource::setBasePrice);
        }
        return errors;
    }

    @Transactional
    public List<String> saveRecipes(Map<String, String> form) {
        List<String> errors = new ArrayList<>();
        List<Runnable> changes = new ArrayList<>();
        for (Recipe r : recipes.findAll()) {
            String out = form.get("out_" + r.getCode());
            String pulses = form.get("pulses_" + r.getCode());
            if (out == null || pulses == null) {
                continue;
            }
            Double o = parse(out, 0.001, "la cantidad por lote de " + r.getCode(), errors);
            Double p = parse(pulses, 1, "los turnos por lote de " + r.getCode(), errors);
            if (p != null && p != Math.floor(p)) {
                errors.add("Los turnos por lote de " + r.getCode() + " tienen que ser un número entero.");
            } else if (o != null && p != null) {
                changes.add(() -> {
                    r.setOutputQuantity(o);
                    r.setPulsesPerBatch(p.intValue());
                });
            }
        }
        if (errors.isEmpty()) {
            changes.forEach(Runnable::run);
        }
        return errors;
    }

    @Transactional
    public List<String> saveExtraction(Map<String, String> form) {
        List<String> errors = new ArrayList<>();
        Map<ProductionBuilding, Double> values = new HashMap<>();
        for (ProductionBuilding b : buildings.findAll()) {
            String raw = form.get("ext_" + b.getCode());
            if (raw != null) {
                Double v = parse(raw, 0, "la extracción de " + b.getName(), errors);
                if (v != null) {
                    values.put(b, v);
                }
            }
        }
        if (errors.isEmpty()) {
            values.forEach(ProductionBuilding::setExtractionPerPulse);
        }
        return errors;
    }

    @Transactional
    public List<String> saveNeeds(Map<String, String> form) {
        List<String> errors = new ArrayList<>();
        List<Runnable> changes = new ArrayList<>();
        for (Resource r : resources.findAll()) {
            String tier = form.get("tier_" + r.getCode());
            String amount = form.get("need_" + r.getCode());
            if (tier == null || amount == null) {
                continue;
            }
            NeedTier t = null;
            if (!tier.isBlank()) {
                t = Arrays.stream(NeedTier.values()).filter(x -> x.name().equals(tier)).findFirst().orElse(null);
                if (t == null) {
                    errors.add("Ese nivel de necesidad no existe.");
                    continue;
                }
            }
            Double a = amount.isBlank() ? Double.valueOf(0) : parse(amount, 0, "el consumo de " + r.getName(), errors);
            if (a == null) {
                continue;
            }
            if (t != null && a <= 0) {
                errors.add(r.getName() + ": una necesidad necesita un consumo mayor que 0.");
                continue;
            }
            NeedTier tt = t;
            changes.add(() -> {
                r.setNeedTier(tt);
                r.setNeedPer1000(tt == null ? 0 : a);
            });
        }
        if (errors.isEmpty()) {
            changes.forEach(Runnable::run);
        }
        return errors;
    }

    private static Double parse(String raw, double min, String label, List<String> errors) {
        try {
            double v = Double.parseDouble(raw.strip().replace(',', '.'));
            if (Double.isNaN(v) || Double.isInfinite(v) || v < min) {
                errors.add("Pon un número de " + number(min) + " o más en " + label + ".");
                return null;
            }
            return v;
        } catch (NumberFormatException e) {
            errors.add("Pon un número en " + label + ".");
            return null;
        }
    }

    private static String ingredients(List<RecipeInput> list) {
        List<String> parts = new ArrayList<>();
        for (RecipeInput i : list) {
            parts.add((i.getQuantity() == null ? "?" : number(i.getQuantity())) + " × " + i.getResource().getName());
        }
        return String.join(" + ", parts);
    }

    private static String coproducts(List<RecipeOutput> list) {
        List<String> parts = new ArrayList<>();
        for (RecipeOutput o : list) {
            parts.add(number(o.getQuantity()) + " × " + o.getResource().getName());
        }
        return String.join(" + ", parts);
    }

    static String number(Double v) {
        if (v == null) {
            return "";
        }
        return v == Math.floor(v) && Math.abs(v) < 1e12 ? String.valueOf(v.longValue())
                : String.format(Locale.ROOT, "%.3f", v).replaceAll("0+$", "").replaceAll("\\.$", "");
    }

    private static String money(Double v) {
        return v == null ? "" : String.format(Locale.ROOT, "%.2f", v);
    }
}