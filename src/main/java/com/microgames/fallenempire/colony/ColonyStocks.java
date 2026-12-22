package com.microgames.fallenempire.colony;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;

import com.microgames.fallenempire.colony.catalog.ConstructionType;
import com.microgames.fallenempire.colony.catalog.ConstructionTypeRepository;
import com.microgames.fallenempire.colony.rules.Warehouse;

/**
 * Almacenes de las colonias (docs/plan-colonias.md 4.2): el de una subcolonia es el de la colonia de su planeta; la
 * capacidad es la base más la de los almacenes de la colonia y sus subcolonias.
 */
@Component
public class ColonyStocks {

    private final ColonyRepository colonies;
    private final ColonyStockRepository stocks;
    private final ColonyBuildingRepository buildings;
    private final ConstructionTypeRepository types;

    public ColonyStocks(ColonyRepository colonies, ColonyStockRepository stocks, ColonyBuildingRepository buildings,
                        ConstructionTypeRepository types) {
        this.colonies = colonies;
        this.stocks = stocks;
        this.buildings = buildings;
        this.types = types;
    }

    /** La colonia dueña del almacén: la del planeta, si es una subcolonia. */
    public static Colony warehouseOf(Colony colony) {
        return colony.getParent() != null ? colony.getParent() : colony;
    }

    /** Las existencias del almacén. */
    public List<ColonyStock> stock(Colony colony) {
        return stocks.findByColonyIdOrderByResourceCode(warehouseOf(colony).getId());
    }

    public double stored(Colony colony) {
        return stock(colony).stream().mapToDouble(ColonyStock::getAmount).sum();
    }

    /** Capacidad total del almacén. */
    public long capacity(Colony colony) {
        Colony root = warehouseOf(colony);
        Map<String, ConstructionType> byCode = types.findAll().stream()
                .collect(Collectors.toMap(ConstructionType::getCode, Function.identity()));
        long extra = 0;
        for (Colony c : colonies.findByOwnerIdOrderById(root.getOwner().getId())) {
            if (c.getId().equals(root.getId()) || (c.getParent() != null && c.getParent().getId().equals(root.getId()))) {
                for (ColonyBuilding b : buildings.findByColonyIdOrderById(c.getId())) {
                    ConstructionType t = byCode.get(b.getTypeCode());
                    extra += t == null ? 0 : (long) t.getStorage() * b.getLevel();
                }
            }
        }
        return Warehouse.capacity(extra);
    }

    /** Guarda lo que quepa de una mercancía y devuelve lo guardado (lo demás se pierde). */
    public double add(Colony colony, String resourceCode, double amount) {
        Colony root = warehouseOf(colony);
        double accepted = Warehouse.accepted(stored(root), capacity(root), amount);
        if (accepted > 0) {
            ColonyStock s = stocks.findByColonyIdAndResourceCode(root.getId(), resourceCode)
                    .orElseGet(() -> stocks.save(new ColonyStock(root, resourceCode)));
            s.setAmount(s.getAmount() + accepted);
        }
        return accepted;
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