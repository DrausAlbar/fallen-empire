package com.microgames.fallenempire.colony;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Component;

import com.microgames.fallenempire.colony.catalog.ConstructionModifierRepository;
import com.microgames.fallenempire.colony.catalog.ConstructionType;
import com.microgames.fallenempire.colony.catalog.ConstructionTypeRepository;
import com.microgames.fallenempire.colony.rules.BuildCosts;
import com.microgames.fallenempire.colony.rules.DistrictBonus;
import com.microgames.fallenempire.colony.rules.EnergyBalance;
import com.microgames.fallenempire.colony.rules.PopulationRules;
import com.microgames.fallenempire.colony.rules.StabilityRules;
import com.microgames.fallenempire.colony.rules.Workforce;
import com.microgames.fallenempire.colony.rules.ZoneModifiers;
import com.microgames.fallenempire.colony.catalog.ModifierEffect;
import com.microgames.fallenempire.map.PlanetDistrict;
import com.microgames.fallenempire.map.PlanetDistrictRepository;
import com.microgames.fallenempire.economy.catalog.NeedTier;
import com.microgames.fallenempire.economy.catalog.Recipe;
import com.microgames.fallenempire.economy.catalog.RecipeInput;
import com.microgames.fallenempire.economy.catalog.RecipeInputRepository;
import com.microgames.fallenempire.economy.catalog.RecipeOutput;
import com.microgames.fallenempire.economy.catalog.RecipeOutputRepository;
import com.microgames.fallenempire.economy.catalog.RecipeRepository;
import com.microgames.fallenempire.economy.catalog.Resource;
import com.microgames.fallenempire.economy.catalog.ResourceRepository;
import com.microgames.fallenempire.economy.catalog.ResourceScope;
import com.microgames.fallenempire.economy.catalog.StorageType;
import com.microgames.fallenempire.economy.rules.BatchRates;

/**
 * El catálogo que usan la producción y la población (construcciones, recetas por edificio, recursos), leído una vez,
 * y las cuentas comunes de una colonia: energía, trabajadores ({@link Workforce}), capacidad y estabilidad.
 */
@Component
public class ColonyEconomy {

    private final ConstructionTypeRepository types;
    private final RecipeRepository recipes;
    private final RecipeInputRepository inputs;
    private final ResourceRepository resources;
    private final ColonyBuildingRepository buildings;
    private final RecipeOutputRepository outputs;
    private final ConstructionModifierRepository modifiers;
    private final PlanetDistrictRepository districts;

    public ColonyEconomy(ConstructionTypeRepository types, RecipeRepository recipes, RecipeInputRepository inputs,
                         ResourceRepository resources, ColonyBuildingRepository buildings,
                         RecipeOutputRepository outputs, ConstructionModifierRepository modifiers,
                         PlanetDistrictRepository districts) {
        this.outputs = outputs;
        this.modifiers = modifiers;
        this.districts = districts;
        this.types = types;
        this.recipes = recipes;
        this.inputs = inputs;
        this.resources = resources;
        this.buildings = buildings;
    }

    /** Un ingrediente: recurso, cantidad por lote y si sale del almacén (la energía no). */
    public record Ingredient(String code, double quantity, boolean stored) {
    }

    /**
     * Una receta lista para producir; {@code lotsPerPulse}: lotes por nivel y pulso según el nivel del producto
     * ({@link BatchRates}); {@code coproducts}: lo que sale además en cada lote (cantidad por lote).
     */
    public record Line(String code, String productCode, String productName, boolean storedOutput,
                       double outputQuantity, double lotsPerPulse, int pulsesPerBatch, List<Ingredient> ingredients,
                       List<Ingredient> coproducts) {
    }

    /** Un recurso que necesita la población. */
    public record Need(String code, NeedTier tier, double per1000) {

        /** Lo que piden de él esos habitantes en un pulso. */
        public double demand(double population) {
            return PopulationRules.demand(population, per1000, tier);
        }
    }

    /** El catálogo leído; {@code modifiers}: los modificadores de zona de las construcciones; {@code storage}: el tipo de
     * almacén de cada recurso. */
    public record Catalog(Map<String, ConstructionType> types, Map<String, List<Line>> linesByBuilding,
                          List<Need> needs, ZoneModifiers modifiers, Map<String, StorageType> storage) {

        /** El almacén en el que se guarda un recurso. */
        public StorageType storageOf(String code) {
            return storage.getOrDefault(code, StorageType.GOODS);
        }

        public List<Line> lines(String buildingCode) {
            return linesByBuilding.getOrDefault(buildingCode, List.of());
        }
    }

    /** Las cuentas de una colonia en este momento; {@code workforce}: sus grupos y a qué edificio van; {@code productionFactor}: lo que rinde la
     * producción por su estabilidad ({@link StabilityRules#production}); {@code credits} y {@code upkeep}: lo que dan y lo que cuestan
     * de mantenimiento sus edificios en cada pulso; {@code buildings}: lo de cada edificio, por id. */
    public record Status(EnergyBalance energy, Workforce workforce, double capacity, double productionFactor, double credits,
                         double upkeep, Map<Long, Contribution> buildings) {
    }

    /** Lo que un edificio da a la colonia aparte de mercancías: energía (negativa si la gasta), habitantes que aloja,
     * créditos y mantenimiento por pulso. */
    public record Contribution(int energy, double housing, double credits, double upkeep) {

        public static final Contribution NONE = new Contribution(0, 0, 0, 0);
    }

    public Catalog catalog() {
        Map<String, ConstructionType> byCode = new HashMap<>();
        types.findAll().forEach(t -> byCode.put(t.getCode(), t));
        Map<Long, List<RecipeInput>> byRecipe = new HashMap<>();
        inputs.findAll().forEach(i -> byRecipe.computeIfAbsent(i.getRecipe().getId(), k -> new ArrayList<>()).add(i));
        Map<Long, List<RecipeOutput>> byRecipeOut = RecipeOutput.byRecipe(outputs.findAll());
        Map<String, List<Line>> lines = new HashMap<>();
        for (Recipe r : recipes.findAll().stream().sorted(Comparator.comparing(Recipe::getCode)).toList()) {
            List<Ingredient> ings = byRecipe.getOrDefault(r.getId(), List.of()).stream()
                    .sorted(Comparator.comparingInt(RecipeInput::getPosition))
                    .map(i -> new Ingredient(i.getResource().getCode(),
                            i.getQuantity() == null ? 1 : i.getQuantity(), stored(i.getResource())))
                    .toList();
            List<Ingredient> cops = byRecipeOut.getOrDefault(r.getId(), List.of()).stream()
                    .map(o -> new Ingredient(o.getResource().getCode(), o.getQuantity(), stored(o.getResource())))
                    .toList();
            Resource p = r.getProduct();
            lines.computeIfAbsent(r.getBuilding().getCode(), k -> new ArrayList<>()).add(new Line(r.getCode(),
                    p.getCode(), p.getName(), stored(p), r.getOutputQuantity(),
                    BatchRates.lotsPerPulse(p.getTier()), r.getPulsesPerBatch(), ings, cops));
        }
        List<Resource> all = resources.findAll().stream().sorted(Comparator.comparing(Resource::getCode)).toList();
        all.stream().filter(Resource::isCultivated).forEach(r -> lines
                .computeIfAbsent(r.getExtractionBuilding().getCode(), k -> new ArrayList<>()).add(cultivated(r)));
        List<Need> needs = all.stream().filter(r -> r.getNeedTier() != null && r.getNeedPer1000() > 0)
                .map(r -> new Need(r.getCode(), r.getNeedTier(), r.getNeedPer1000())).toList();
        Map<String, StorageType> storage = new HashMap<>();
        all.forEach(r -> storage.put(r.getCode(), r.getStorageType()));
        return new Catalog(byCode, lines, needs, ZoneModifiers.of(modifiers.findAll()), storage);
    }

    /** Lo que se cultiva o se cría sin ingredientes (la granja), como una receta más de su edificio, de unidad en unidad. */
    private static Line cultivated(Resource r) {
        return new Line(r.getCode(), r.getCode(), r.getName(), true, 1,
                r.getExtractionBuilding().getExtractionPerPulse(), 1, List.of(), List.of());
    }

    /** Solo las mercancías se guardan en el almacén: la energía es de la colonia y el progreso no es mercancía. */
    static boolean stored(Resource r) {
        return r.getScope() == ResourceScope.GOOD;
    }

    /** El clima, las características y el terreno de cada distrito natural, por posición (el orbital no tiene). */
    public Map<Integer, List<String>> zonesByPosition(Colony colony) {
        Map<Integer, List<String>> out = new HashMap<>();
        for (PlanetDistrict d : districts.findByPlanetIdOrderByPosition(colony.getPlanet().getId())) {
            List<String> traits = new ArrayList<>(d.zoneCodes());
            traits.add(d.getKindCode());
            out.put(d.getPosition(), traits);
        }
        return out;
    }

    /** Los edificios de la colonia con espacios de trabajo, por orden de id; los que dan energía se llenan antes. */
    public List<Workforce.Post> posts(Colony colony, Catalog c) {
        return posts(buildings.findByColonyIdOrderById(colony.getId()), c);
    }

    private static List<Workforce.Post> posts(List<ColonyBuilding> list, Catalog c) {
        List<Workforce.Post> out = new ArrayList<>();
        for (ColonyBuilding b : list) {
            ConstructionType t = c.types().get(b.getTypeCode());
            if (t != null && t.getJobs() > 0 && b.getLevel() > 0) {
                out.add(new Workforce.Post(b.getId(), t.getJobs() * b.getLevel(), b.getWantedWorkers(),
                        t.getEnergy() > 0));
            }
        }
        return out;
    }

    /** % que suman a la energía o a las viviendas de un edificio el clima, el terreno y su gobierno de distrito. */
    private static int percent(ConstructionType t, ModifierEffect effect, List<String> zones, Catalog c,
                               DistrictBonus district) {
        return c.modifiers().percent(t.getCode(), effect, zones) + district.percent(t, effect);
    }

    public Status status(Colony colony, Catalog c) {
        List<ColonyBuilding> list = buildings.findByColonyIdOrderById(colony.getId());
        Workforce workforce = Workforce.assign(Workforce.groupsOf(colony.getPopulation()), posts(list, c));
        Map<Integer, List<String>> zones = zonesByPosition(colony);
        DistrictBonuses bonuses = DistrictBonuses.of(list, c.types());
        List<EnergyBalance.Source> energy = new ArrayList<>();
        Map<Long, Contribution> each = new LinkedHashMap<>();
        int solar = colony.getPlanet().getSystem().getSolarEnergyPercent();
        for (ColonyBuilding b : list) {
            ConstructionType t = c.types().get(b.getTypeCode());
            if (t == null) {
                continue;
            }
            List<String> z = zones.getOrDefault(b.getPosition(), List.of());
            EnergyBalance.Source source = new EnergyBalance.Source(t.getEnergy(), b.getLevel(), t.isSolar(),
                    percent(t, ModifierEffect.ENERGY, z, c, bonuses.at(b.getPosition())), workforce.staffing(b.getId()));
            energy.add(source);
            each.put(b.getId(), new Contribution(source.net(solar),
                    t.getHousing() * b.getLevel() * ZoneModifiers.factor(percent(t, ModifierEffect.HOUSING, z, c,
                            bonuses.at(b.getPosition()))),
                    (double) t.getCreditsPerLevel() * b.getLevel(), BuildCosts.upkeepPerLevel(t) * b.getLevel()));
        }
        EnergyBalance balance = EnergyBalance.of(energy, solar)
                .withReserve(ColonyStocks.warehouseOf(colony).getEnergyReserve());
        double housing = each.values().stream().mapToDouble(Contribution::housing).sum();
        double credits = each.values().stream().mapToDouble(Contribution::credits).sum();
        double upkeep = each.values().stream().mapToDouble(Contribution::upkeep).sum();
        double capacity = PopulationRules.capacity(colony.getPlanet().isHabitable(),
                colony.getPlanet().getDistrictCount(), housing);
        return new Status(balance, workforce, capacity, StabilityRules.production(colony.getStability()), credits,
                upkeep, each);
    }
}