package com.microgames.fallenempire.colony;

import java.util.List;
import java.util.Set;
import java.util.TreeSet;

import org.springframework.stereotype.Component;

/**
 * Los recursos que se esperan en un almacén (docs/almacenes.md): lo que producen ahora sus colonias, lo que traen de fuera
 * ({@link IncomingGoods}), lo comprado que está en camino y lo que tiene parado a algún edificio ({@link ColonyStops}). Uno que está a 0 y no se espera se
 * puede quitar de la lista ({@link StorageService#remove}).
 */
@Component
public class ExpectedGoods {

    private static final double EPSILON = 1e-6;

    private final ColonyStocks stocks;
    private final ColonyFlows flows;
    private final ColonyStops stops;
    private final List<IncomingGoods> incoming;

    public ExpectedGoods(ColonyStocks stocks, ColonyFlows flows, ColonyStops stops, List<IncomingGoods> incoming) {
        this.stocks = stocks;
        this.flows = flows;
        this.stops = stops;
        this.incoming = incoming;
    }

    /** Sus códigos, para el almacén de esa colonia. */
    public Set<String> of(Colony colony, ColonyEconomy.Catalog catalog) {
        Colony root = ColonyStocks.warehouseOf(colony);
        Set<String> out = new TreeSet<>();
        for (Colony c : stocks.sharing(root)) {
            flows.of(c, catalog).forEach((code, f) -> {
                if (f.produced() > EPSILON) {
                    out.add(code);
                }
            });
        }
        stops.ofStore(root).forEach(s -> out.add(s.code()));
        incoming.forEach(i -> out.addAll(i.incoming(root)));
        stocks.stock(root).stream().filter(s -> s.getBlocked() > 0).forEach(s -> out.add(s.getResourceCode()));
        return out;
    }
}
