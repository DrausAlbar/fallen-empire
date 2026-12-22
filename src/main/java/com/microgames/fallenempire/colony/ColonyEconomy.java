package com.microgames.fallenempire.colony;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Component;

import com.microgames.fallenempire.colony.catalog.ConstructionType;
import com.microgames.fallenempire.colony.catalog.ConstructionTypeRepository;
import com.microgames.fallenempire.colony.rules.ColonyLayout;
import com.microgames.fallenempire.colony.rules.EnergyBalance;
import com.microgames.fallenempire.colony.rules.PopulationRules;
import com.microgames.fallenempire.economy.catalog.NeedTier;
import com.microgames.fallenempire.economy.catalog.Recipe;
import com.microgames.fallenempire.economy.catalog.RecipeInput;
import com.microgames.fallenempire.economy.catalog.RecipeInputRepository;
import com.microgames.fallenempire.economy.catalog.RecipeRepository;
import com.microgames.fallenempire.economy.catalog.Resource;
import com.microgames.fallenempire.economy.catalog.ResourceRepository;
import com.microgames.fallenempire.economy.catalog.ResourceScope;

/**
 * El catálogo que usan la producción y la población (construcciones, recetas por edificio, recursos), leído una vez,
 * y las cuentas comunes de una colonia: energía, puestos, capacidad, trabajadores y estabilidad.
 */
@Component
public class ColonyEconomy {

    private final ConstructionTypeRepository types;
    private final RecipeRepository recipes;
    private final RecipeInputRepository inputs;
    private final ResourceRepository resources;
    private final ColonyBuildingRepository buildings;

    public ColonyEconomy(ConstructionTypeRepository types, RecipeRepository recipes, RecipeInputRepository inputs,
                         ResourceRepository resources, ColonyBuildingRepository buildings) {
        this.types = types;
        this.recipes = recipes;
        this.inputs = inputs;
        this.resources = resources;
        this.buildings = buildings;
    }

    /** Un ingrediente: recurso, cantidad por lote y si sale del almacén (la energía no). */
    public record Ingredient(String code, double quantity, boolean stored) {
    }

    /** Una receta lista para producir. */
    public record Line(String code, String productCode, String productName, boolean storedOutput,
                       double outputQuantity, int pulsesPerBatch, List<Ingredient> ingredients) {
    }

    /** Un recurso que necesita la población. */
    public record Need(String code, NeedTier tier, double per1000) {
    }

    /** El catálogo leído. */
    public record Catalog(Map<String, ConstructionType> types, Map<String, List<Line>> linesByBuilding,
                          List<Need> needs) {

        public List<Line> lines(String buildingCode) {
            return linesByBuilding.getOrDefault(buildingCode, List.of());
        }
    }

    /** Las cuentas de una colonia en este momento. */
    public record Status(EnergyBalance energy, double jobs, double capacity, double staffing, double stability) {
    }

    public Catalog catalog() {
        Map<String, ConstructionType> byCode = new HashMap<>();
        types.findAll().forEach(t -> byCode.put(t.getCode(), t));
        Map<Long, List<RecipeInput>> byRecipe = new HashMap<>();
        inputs.findAll().forEach(i -> byRecipe.computeIfAbsent(i.getRecipe().getId(), k -> new ArrayList<>()).add(i));
        Map<String, List<Line>> lines = new HashMap<>();
        for (Recipe r : recipes.findAll().stream().sorted(Comparator.comparing(Recipe::getCode)).toList()) {
            List<Ingredient> ings = byRecipe.getOrDefault(r.getId(), List.of()).stream()
                    .sorted(Comparator.comparingInt(RecipeInput::getPosition))
                    .map(i -> new Ingredient(i.getResource().getCode(),
                            i.getQuantity() == null ? 1 : i.getQuantity(), stored(i.getResource())))
                    .toList();
            Resource p = r.getProduct();
            lines.computeIfAbsent(r.getBuilding().getCode(), k -> new ArrayList<>()).add(new Line(r.getCode(),
                    p.getCode(), p.getName(), stored(p), r.getOutputQuantity(), r.getPulsesPerBatch(), ings));
        }
        List<Need> needs = resources.findAll().stream().filter(r -> r.getNeedTier() != null && r.getNeedPer1000() > 0)
                .sorted(Comparator.comparing(Resource::getCode))
                .map(r -> new Need(r.getCode(), r.getNeedTier(), r.getNeedPer1000())).toList();
        return new Catalog(byCode, lines, needs);
    }

    /** Solo las mercancías se guardan en el almacén: la energía es de la colonia y el progreso no es mercancía. */
    static boolean stored(Resource r) {
        return r.getScope() == ResourceScope.GOOD;
    }

    public Status status(Colony colony, Catalog c) {
        List<ColonyBuilding> list = buildings.findByColonyIdOrderById(colony.getId());
        List<EnergyBalance.Source> energy = new ArrayList<>();
        energy.add(new EnergyBalance.Source(ColonyLayout.ORBITAL_ENERGY, 1));
        double jobs = 0;
        double housing = 0;
        for (ColonyBuilding b : list) {
            ConstructionType t = c.types().get(b.getTypeCode());
            if (t == null) {
                continue;
            }
            energy.add(new EnergyBalance.Source(t.getEnergy(), b.getLevel()));
            jobs += (double) t.getJobs() * b.getLevel();
            housing += (double) t.getHousing() * b.getLevel();
        }
        EnergyBalance balance = EnergyBalance.of(energy, colony.getPlanet().getSystem().getSolarEnergyPercent());
        double capacity = PopulationRules.capacity(colony.getPlanet().getHabitabilityPercent(),
                colony.getPlanet().getDistrictCount(), housing);
        return new Status(balance, jobs, capacity, PopulationRules.staffing(colony.getPopulation(), jobs),
                PopulationRules.stability(colony.getComfortMet()));
    }
}