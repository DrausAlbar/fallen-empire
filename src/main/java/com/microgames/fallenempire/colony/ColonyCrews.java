package com.microgames.fallenempire.colony;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;

import com.microgames.fallenempire.colony.catalog.ConstructionType;
import com.microgames.fallenempire.colony.rules.RecipeCrews;
import com.microgames.fallenempire.colony.rules.Workforce;

/**
 * En qué receta trabaja cada grupo de trabajadores de una colonia ({@link RecipeCrews}): junta lo que hay en el almacén,
 * lo que extrae y las recetas de sus edificios. No se guarda; se calcula igual para producir y para la página.
 */
@Component
public class ColonyCrews {

    /** Lo que tiene que haber de una mercancía para contar con ella. */
    private static final double MIN_STOCK = 1;

    private final ColonyBuildingRepository buildings;
    private final ColonySites sites;
    private final ColonyStocks stocks;

    public ColonyCrews(ColonyBuildingRepository buildings, ColonySites sites, ColonyStocks stocks) {
        this.buildings = buildings;
        this.sites = sites;
        this.stocks = stocks;
    }

    /** Un edificio con recetas; {@code reserved}: lo que tiene seguro de las reservas de infraestructura, si puede gastarlas. */
    private record Factory(ColonyBuilding building, List<ColonyEconomy.Line> lines, Set<String> reserved) {

        /** Sus recetas, sin los ingredientes que ya tiene en las reservas. */
        RecipeCrews.Chain chain(ColonyEconomy.Line l) {
            RecipeCrews.Chain all = ColonyCrews.chain(l);
            return new RecipeCrews.Chain(all.ingredients().stream().filter(c -> !reserved.contains(c)).toList(),
                    all.products());
        }
    }

    /** Los grupos de cada receta, por id de edificio; solo los edificios con recetas y espacios de trabajo. */
    public Map<Long, Map<String, Integer>> of(Colony colony, ColonyEconomy.Catalog catalog, Workforce workforce) {
        Map<String, Double> stock = new HashMap<>();
        stocks.stock(colony).forEach(s -> stock.merge(s.getResourceCode(), s.getAmount(), Double::sum));
        Set<String> start = new HashSet<>();
        stock.forEach((code, amount) -> {
            if (amount >= MIN_STOCK) {
                start.add(code);
            }
        });
        List<Factory> factories = new ArrayList<>();
        for (ColonyBuilding b : buildings.findByColonyIdOrderById(colony.getId())) {
            ConstructionType t = catalog.types().get(b.getTypeCode());
            if (t == null || b.getLevel() <= 0) {
                continue;
            }
            if (t.isExtraction()) {
                start.addAll(sites.extractedCodes(colony, b, t));
            } else {
                List<ColonyEconomy.Line> lines = catalog.lines(t.getProductionBuilding());
                if (!lines.isEmpty()) {
                    factories.add(new Factory(b, lines, t.isUsesReserves() ? reserved(colony) : Set.of()));
                }
            }
        }
        Set<String> reachable = RecipeCrews.reachable(start,
                factories.stream().flatMap(f -> f.lines().stream().map(f::chain)).toList());
        return assign(factories, workforce, reachable, stock);
    }

    private Set<String> reserved(Colony colony) {
        return stocks.reserved(colony).entrySet().stream().filter(e -> e.getValue() >= MIN_STOCK).map(Map.Entry::getKey)
                .collect(Collectors.toSet());
    }

    /** Primero los repartidos a mano, para que los automáticos cuenten con ellos. */
    private static Map<Long, Map<String, Integer>> assign(List<Factory> factories, Workforce workforce,
                                                          Set<String> reachable, Map<String, Double> stock) {
        Map<Long, Map<String, Integer>> out = new HashMap<>();
        Map<String, Integer> busy = new HashMap<>();
        for (Factory f : factories.stream()
                .sorted(Comparator.comparing((Factory x) -> x.building().getAllocation().isEmpty())).toList()) {
            ColonyBuilding b = f.building();
            if (workforce.spaces().containsKey(b.getId())) {
                List<RecipeCrews.Task> tasks = f.lines().stream().map(l -> new RecipeCrews.Task(l.code(),
                        l.productCode(), reachable.containsAll(f.chain(l).ingredients()),
                        l.code().equals(b.getSpecialization()), stock.getOrDefault(l.productCode(), 0.0))).toList();
                out.put(b.getId(), RecipeCrews.assign(workforce.assignedTo(b.getId()), b.getAllocation(), tasks, busy));
            }
        }
        return out;
    }

    /** La energía no se guarda: no cuenta como ingrediente. */
    private static RecipeCrews.Chain chain(ColonyEconomy.Line l) {
        List<String> products = new ArrayList<>(List.of(l.productCode()));
        l.coproducts().forEach(c -> products.add(c.code()));
        return new RecipeCrews.Chain(l.ingredients().stream().filter(ColonyEconomy.Ingredient::stored)
                .map(ColonyEconomy.Ingredient::code).toList(), products);
    }
}
