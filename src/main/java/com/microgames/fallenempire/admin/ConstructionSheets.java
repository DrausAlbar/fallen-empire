package com.microgames.fallenempire.admin;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.springframework.stereotype.Component;

import com.microgames.fallenempire.colony.catalog.ConstructionType;
import com.microgames.fallenempire.colony.rules.BuildCosts;
import com.microgames.fallenempire.colony.rules.SpecializationRules;
import com.microgames.fallenempire.economy.catalog.ProductionBuildingRepository;
import com.microgames.fallenempire.economy.catalog.Recipe;
import com.microgames.fallenempire.economy.catalog.RecipeRepository;
import com.microgames.fallenempire.economy.catalog.Resource;
import com.microgames.fallenempire.economy.catalog.ResourceRepository;
import com.microgames.fallenempire.economy.catalog.ResourceScope;
import com.microgames.fallenempire.economy.catalog.ResourceTier;
import com.microgames.fallenempire.economy.rules.BatchRates;
import com.microgames.fallenempire.game.rules.ImperialCalendar;

/**
 * Lo que la pestaña Construcciones calcula de cada edificio para enseñarlo (no se edita aquí): su nivel en
 * el árbol, lo que produce y la tabla de lo que cuesta, tarda y aporta en cada nivel.
 */
@Component
class ConstructionSheets {

    private final ProductionBuildingRepository buildings;
    private final RecipeRepository recipes;
    private final ResourceRepository resources;

    ConstructionSheets(ProductionBuildingRepository buildings, RecipeRepository recipes, ResourceRepository resources) {
        this.buildings = buildings;
        this.recipes = recipes;
        this.resources = resources;
    }

    /** Algo que sale del edificio: recurso, su nivel y cuánto por nivel y pulso. */
    record Product(String code, String name, String tier, String perPulse) {
    }

    /** Un nivel del edificio, con todo lo que suma hasta él (energía, puestos…) y lo que cuesta subir a él. */
    record LevelRow(int level, long credits, String goods, String time, String upkeep, int energy, int jobs, int storage,
                    int housing, int creditsPerPulse, int defenseUnits, String bonus) {
    }

    /** La ficha calculada; {@code extracts}: lo que lista {@code products} es lo que puede sacar, no recetas. */
    record Sheet(String category, String icon, String tier, boolean extracts, boolean specializes, List<Product> products,
                 List<LevelRow> levels, String automaticUpkeep) {
    }

    /** El catálogo de economía leído una vez: lo que extrae y lo que fabrica cada edificio de producción. */
    record Production(Map<String, List<Resource>> extracted, Map<String, List<Recipe>> made,
                      Map<String, List<Resource>> colonyOnly, Map<String, Double> extractionPerPulse, Map<String, String> names) {

        List<Resource> products(ConstructionType t) {
            return t.isExtraction() ? drawn(t)
                    : Stream.concat(recipes(t).stream().map(Recipe::getProduct), cultivated(t).stream()).toList();
        }

        /** Los niveles de lo que produce; una central, el de la energía (T0), que no es una mercancía. */
        List<ResourceTier> tiers(ConstructionType t) {
            List<Resource> goods = products(t);
            return (goods.isEmpty() ? colonyOnly.getOrDefault(t.getProductionBuilding(), List.of()) : goods).stream()
                    .map(Resource::getTier).toList();
        }

        /** Lo que puede sacar un extractor: lo de su edificio o solo su recurso del entorno. */
        private List<Resource> drawn(ConstructionType t) {
            return extracted.getOrDefault(t.getProductionBuilding(), List.of()).stream()
                    .filter(r -> !t.drawsAmbient() || r.getCode().equals(t.getAmbientResource())).toList();
        }

        /** Lo que da sin receta ni yacimiento (la granja). */
        List<Resource> cultivated(ConstructionType t) {
            return t.isExtraction() ? List.of() : extracted.getOrDefault(t.getProductionBuilding(), List.of()).stream()
                    .filter(Resource::isCultivated).toList();
        }

        /** Entre cuántas cosas reparte su trabajo: sus recetas y lo que cultiva. */
        int lines(ConstructionType t) {
            return recipes(t).size() + cultivated(t).size();
        }

        List<Recipe> recipes(ConstructionType t) {
            return t.isExtraction() ? List.of() : made.getOrDefault(t.getProductionBuilding(), List.of());
        }
    }

    Production production() {
        Map<String, List<Resource>> extracted = new HashMap<>();
        List<Resource> all = resources.findAll().stream().sorted(Comparator.comparing(Resource::getCode)).toList();
        Map<String, List<Resource>> colonyOnly = new HashMap<>();
        all.stream().filter(r -> r.getExtractionBuilding() != null).forEach(r -> {
            if (r.getScope() == ResourceScope.GOOD || r.getScope() == ResourceScope.COLONY) {
                (r.getScope() == ResourceScope.GOOD ? extracted : colonyOnly)
                        .computeIfAbsent(r.getExtractionBuilding().getCode(), k -> new ArrayList<>()).add(r);
            }
        });
        Map<String, List<Recipe>> made = new HashMap<>();
        recipes.findAll().stream().filter(r -> r.getBuilding() != null).sorted(Comparator.comparing(Recipe::getCode))
                .forEach(r -> made.computeIfAbsent(r.getBuilding().getCode(), k -> new ArrayList<>()).add(r));
        Map<String, Double> perPulse = new HashMap<>();
        buildings.findAll().forEach(b -> perPulse.put(b.getCode(), b.getExtractionPerPulse()));
        return new Production(extracted, made, colonyOnly, perPulse,
                all.stream().collect(Collectors.toMap(Resource::getCode, Resource::getName, (a, b) -> a)));
    }

    static ConstructionTree.Entry entry(ConstructionType t, Production p) {
        return new ConstructionTree.Entry(t.getCode(), t.getName(), t.getCategory(),
                ConstructionTree.mainTier(p.tiers(t)));
    }

    static Sheet sheet(ConstructionType t, Production p) {
        ConstructionTree.Entry e = entry(t, p);
        boolean specializes = SpecializationRules.available(t, p.lines(t));
        List<LevelRow> levels = new ArrayList<>();
        for (int n = 1; n <= t.getMaxLevel(); n++) {
            levels.add(level(t, n, specializes, p.names()));
        }
        return new Sheet(e.category().getLabel(), e.category().getIcon(), e.tier() == null ? "" : e.tier().getLabel(),
                t.isExtraction(), specializes, products(t, p), levels,
                AdminEconomyService.number(BuildCosts.automaticUpkeep(t)));
    }

    private static LevelRow level(ConstructionType t, int n, boolean specializes, Map<String, String> names) {
        String goods = BuildCosts.goods(t, n).entrySet().stream()
                .map(g -> g.getValue() + " " + names.getOrDefault(g.getKey(), g.getKey()))
                .collect(Collectors.joining(" + "));
        String bonus = specializes && SpecializationRules.bonus(n) > 0
                ? "+" + Math.round(SpecializationRules.bonus(n) * 100) + " %" : "";
        return new LevelRow(n, BuildCosts.credits(t, n), goods, ImperialCalendar.duration(BuildCosts.seconds(t, n)),
                AdminEconomyService.number(BuildCosts.upkeepPerLevel(t) * n), t.getEnergy() * n, t.getJobs() * n,
                t.getStorage() * n, t.getHousing() * n, t.getCreditsPerLevel() * n, t.getDefenseUnits() * n, bonus);
    }

    private static List<Product> products(ConstructionType t, Production p) {
        double perPulse = p.extractionPerPulse().getOrDefault(t.getProductionBuilding(), 0.0);
        if (t.isExtraction()) {
            return p.products(t).stream().map(r -> product(r, perPulse)).toList();
        }
        return Stream.concat(p.recipes(t).stream().map(r -> product(r.getProduct(),
                        BatchRates.lotsPerPulse(r.getProduct().getTier()) * r.getOutputQuantity()
                                / Math.max(1, r.getPulsesPerBatch()))),
                p.cultivated(t).stream().map(r -> product(r, perPulse))).toList();
    }

    private static Product product(Resource r, double perPulse) {
        return new Product(r.getCode(), r.getName(), r.getTier().getLabel(), AdminEconomyService.number(perPulse));
    }
}
