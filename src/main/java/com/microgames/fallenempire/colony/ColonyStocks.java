package com.microgames.fallenempire.colony;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

import org.springframework.stereotype.Component;

import com.microgames.fallenempire.colony.catalog.ConstructionType;
import com.microgames.fallenempire.colony.catalog.ReserveKind;
import com.microgames.fallenempire.colony.rules.StorageLedger;
import com.microgames.fallenempire.colony.rules.Warehouse;

/**
 * Almacenes de las colonias (docs/almacenes.md): el de una subcolonia es el de la colonia de su planeta. La capacidad sale
 * de los edificios de la colonia y de sus subcolonias ({@link Warehouse}); para guardar, {@link #open} da el almacén con
 * su capacidad ya calculada.
 */
@Component
public class ColonyStocks {

    private final ColonyRepository colonies;
    private final ColonyStockRepository stocks;
    private final ColonyBuildingRepository buildings;
    private final ColonyEconomy economy;
    private final ColonySites sites;

    public ColonyStocks(ColonyRepository colonies, ColonyStockRepository stocks, ColonyBuildingRepository buildings,
                        ColonyEconomy economy, ColonySites sites) {
        this.colonies = colonies;
        this.stocks = stocks;
        this.buildings = buildings;
        this.economy = economy;
        this.sites = sites;
    }

    /** La colonia dueña del almacén: la del planeta, si es una subcolonia. */
    public static Colony warehouseOf(Colony colony) {
        return colony.getParent() != null ? colony.getParent() : colony;
    }

    /** Las existencias del almacén. */
    public List<ColonyStock> stock(Colony colony) {
        return stocks.findByColonyIdOrderByResourceCode(warehouseOf(colony).getId());
    }

    /** La colonia del planeta y las de sus lunas: las que comparten el almacén. */
    public List<Colony> sharing(Colony colony) {
        Colony root = warehouseOf(colony);
        return colonies.findByOwnerIdOrderById(root.getOwner().getId()).stream()
                .filter(c -> warehouseOf(c).getId().equals(root.getId())).toList();
    }

    // ---------- Abrir el almacén ----------

    public ColonyStore open(Colony colony) {
        return open(colony, economy.catalog());
    }

    /** El almacén de la colonia, con su capacidad de ahora. */
    public ColonyStore open(Colony colony, ColonyEconomy.Catalog catalog) {
        Colony root = warehouseOf(colony);
        List<Colony> sharing = sharing(root);
        List<ColonyStock> lines = stock(root);
        Warehouse warehouse = warehouse(sharing, catalog);
        return new ColonyStore(root, new StorageLedger(warehouse, catalog::storageOf,
                ReserveNeeds.goals(warehouse, lines, ReserveNeeds.perCycle(sharing, catalog)), lines,
                code -> stocks.save(new ColonyStock(root, code))));
    }

    /** La capacidad que dan los edificios de la colonia y sus subcolonias. */
    private Warehouse warehouse(List<Colony> sharing, ColonyEconomy.Catalog catalog) {
        Warehouse.Builder out = Warehouse.builder();
        for (Colony c : sharing) {
            for (ColonyBuilding b : buildings.findByColonyIdOrderById(c.getId())) {
                ConstructionType t = catalog.types().get(b.getTypeCode());
                if (t != null && b.getLevel() > 0) {
                    out.space(t.getStorageSpace(), (long) t.getStorage() * b.getLevel());
                    produce(out, c, b, t, catalog);
                }
            }
        }
        return out.build();
    }

    /** Los depósitos de un edificio de producción: los de todas sus recetas, o los de lo que extrae. */
    private void produce(Warehouse.Builder out, Colony c, ColonyBuilding b, ConstructionType t,
                         ColonyEconomy.Catalog catalog) {
        Set<String> outputs = new HashSet<>();
        Set<String> inputs = new HashSet<>();
        if (t.isExtraction()) {
            outputs.addAll(sites.extractedCodes(c, b, t));
        } else {
            for (ColonyEconomy.Line line : catalog.lines(t.getProductionBuilding())) {
                if (line.storedOutput()) {
                    outputs.add(line.productCode());
                }
                line.coproducts().stream().filter(ColonyEconomy.Ingredient::stored).forEach(i -> outputs.add(i.code()));
                line.ingredients().stream().filter(ColonyEconomy.Ingredient::stored).forEach(i -> inputs.add(i.code()));
            }
        }
        out.production(b.getLevel(), outputs, inputs);
    }

    // ---------- Una sola operación ----------

    /** Guarda lo que quepa de una mercancía y devuelve lo guardado (lo demás se pierde). */
    public double add(Colony colony, String resourceCode, double amount) {
        return open(colony).add(resourceCode, amount);
    }

    /** Guarda varias mercancías; lo que no cabe se pierde. */
    public void addAll(Colony colony, Map<String, Double> goods) {
        ColonyStore store = open(colony);
        goods.forEach(store::add);
    }

    /** Lo que gasta la población: primero del almacén y, si no llega, de su reserva de infraestructura. */
    public double takeForPeople(Colony colony, String resourceCode, double amount) {
        double taken = takeUpTo(colony, resourceCode, amount);
        if (taken >= amount || ReserveKind.of(resourceCode).filter(ReserveKind::isForPeople).isEmpty()) {
            return taken;
        }
        return taken + stocks.findByColonyIdAndResourceCode(warehouseOf(colony).getId(), resourceCode).map(s -> {
            double rest = Math.min(amount - taken, s.getReserved());
            s.setReserved(s.getReserved() - rest);
            return rest;
        }).orElse(0.0);
    }

    /** Saca lo que haya hasta esa cantidad y devuelve lo sacado. */
    public double takeUpTo(Colony colony, String resourceCode, double amount) {
        Colony root = warehouseOf(colony);
        return stocks.findByColonyIdAndResourceCode(root.getId(), resourceCode).map(s -> {
            double taken = Math.max(0, Math.min(amount, s.getAmount()));
            s.setAmount(s.getAmount() - taken);
            return taken;
        }).orElse(0.0);
    }

    /** Lo que hay de una mercancía. */
    public double amount(Colony colony, String resourceCode) {
        return stocks.findByColonyIdAndResourceCode(warehouseOf(colony).getId(), resourceCode)
                .map(ColonyStock::getAmount).orElse(0.0);
    }

    /** Lo que hay en las reservas de infraestructura, por recurso. */
    Map<String, Double> reserved(Colony colony) {
        Map<String, Double> out = new TreeMap<>();
        stock(colony).stream().filter(s -> s.getReserved() > 0).forEach(s -> out.put(s.getResourceCode(), s.getReserved()));
        return out;
    }

    /** Saca una cantidad si la hay entera. */
    public boolean take(Colony colony, String resourceCode, double amount) {
        Colony root = warehouseOf(colony);
        return stocks.findByColonyIdAndResourceCode(root.getId(), resourceCode).filter(s -> s.getAmount() >= amount)
                .map(s -> {
                    s.setAmount(s.getAmount() - amount);
                    return true;
                }).orElse(false);
    }
}
