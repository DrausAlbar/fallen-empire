package com.microgames.fallenempire.colony;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Component;

import com.microgames.fallenempire.colony.rules.Shares;
import com.microgames.fallenempire.colony.rules.StopReason;

/**
 * Los edificios parados por el almacén: recetas con el lote hecho que no salen porque falta un ingrediente o no cabe el
 * producto, y extractores cuyo yacimiento ya no cabe. No cuenta los coproductos: se pierden sin parar nada. Se calcula con
 * lo que hay en el momento; no cambia nada. Los avisos al jugador, en {@link StopNotices}.
 */
@Component
public class ColonyStops {

    private static final double EPSILON = 1e-6;

    private final ColonyOutput output;
    private final ColonyStocks stocks;
    private final ColonyEconomy economy;

    public ColonyStops(ColonyOutput output, ColonyStocks stocks, ColonyEconomy economy) {
        this.output = output;
        this.stocks = stocks;
        this.economy = economy;
    }

    /** Un edificio que no saca {@code product}, por el recurso {@code code} (el que falta, o el mismo si no cabe). */
    public record Stop(ColonyBuilding building, String product, StopReason reason, String code) {
    }

    /** Lo parado en todas las colonias que comparten el almacén de esa. */
    public List<Stop> ofStore(Colony colony) {
        ColonyEconomy.Catalog catalog = economy.catalog();
        ColonyStore store = stocks.open(colony, catalog);
        Map<String, Double> rates = output.extractionRates();
        return stocks.sharing(colony).stream().flatMap(c -> of(output.plan(c, catalog, rates), store).stream()).toList();
    }

    /** Lo parado entre esos edificios, con ese almacén. */
    static List<Stop> of(List<ColonyOutput.Work> plan, ColonyStore store) {
        List<Stop> out = new ArrayList<>();
        for (ColonyOutput.Work w : plan) {
            // el primero es el yacimiento; el otro, su coproducto
            w.extracted().entrySet().stream().limit(1).filter(e -> store.room(e.getKey()) + EPSILON < e.getValue())
                    .forEach(e -> out.add(new Stop(w.building(), e.getKey(), StopReason.SPACE, e.getKey())));
            recipes(w, store, out);
        }
        return out;
    }

    private static void recipes(ColonyOutput.Work w, ColonyStore store, List<Stop> out) {
        Map<String, Double> progress = Shares.parse(w.building().getProgress());
        for (ColonyOutput.Batch b : w.batches()) {
            ColonyEconomy.Line line = b.line();
            if (b.lotsPerPulse() <= 0 || progress.getOrDefault(line.code(), 0.0) < 1 - EPSILON) {
                continue; // sin trabajadores, o con el lote a medias
            }
            if (store.batchesThatFit(line) < 1) {
                out.add(new Stop(w.building(), line.productCode(), StopReason.SPACE, line.productCode()));
            }
            line.ingredients().stream().filter(i -> store.batchesWith(i, w.reserves()) < 1).forEach(i ->
                    out.add(new Stop(w.building(), line.productCode(), StopReason.INGREDIENT, i.code())));
        }
    }
}
