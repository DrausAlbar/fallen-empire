package com.microgames.fallenempire.colony;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import org.springframework.stereotype.Component;


/**
 * Lo que produce y gasta una colonia de cada mercancía en un pulso, de media: extracción, recetas y población. Es una
 * previsión para la página de la colonia: recorre los edificios en el mismo orden que la etapa de producción y, si a una
 * receta le faltan ingredientes (contando lo que hay en el almacén), solo cuenta lo que puede fabricar. No cambia nada.
 */
@Component
public class ColonyFlows {

    private static final double EPSILON = 1e-6;

    private final ColonyOutput output;
    private final ColonyEconomy economy;
    private final ColonyStocks stocks;

    public ColonyFlows(ColonyOutput output, ColonyEconomy economy, ColonyStocks stocks) {
        this.output = output;
        this.economy = economy;
        this.stocks = stocks;
    }

    /**
     * Una mercancía: lo que sale y lo que se gasta por pulso, y lo que saldría si no faltaran ingredientes.
     */
    public record Flow(String code, double produced, double consumed, double potential) {

        public double net() {
            return produced - consumed;
        }

        private Flow plus(Flow o) {
            return new Flow(code, produced + o.produced, consumed + o.consumed, potential + o.potential);
        }

        /** Si se fabrica menos de lo posible por falta de ingredientes. */
        public boolean starved() {
            return potential > produced + EPSILON;
        }
    }

    /**
     * Una mercancía en un edificio, por pulso. {@code amount}: lo que sale o se gasta; {@code wanted}: lo que saldría o se
     * gastaría si no faltara nada; {@code missing}: si no hay bastante (de un producto, si le faltan ingredientes).
     */
    public record Use(String code, double amount, double wanted, boolean missing) {

        private Use plus(Use o) {
            return new Use(code, amount + o.amount, wanted + o.wanted, missing || o.missing);
        }
    }

    /** Lo que sale de un edificio y lo que gasta, por código, en el orden de sus recetas. */
    public record BuildingFlow(Map<String, Use> outputs, Map<String, Use> inputs) {

        public static final BuildingFlow NONE = new BuildingFlow(Map.of(), Map.of());

        private static BuildingFlow empty() {
            return new BuildingFlow(new LinkedHashMap<>(), new LinkedHashMap<>());
        }
    }

    /** La previsión del pulso: el total de la colonia por mercancía y lo de cada edificio que rinde algo, por id. */
    public record Report(Map<String, Flow> total, Map<Long, BuildingFlow> buildings) {
    }

    /** Lo que gana o pierde por pulso el almacén de una colonia, sumando sus lunas. */
    public Map<String, Double> storeNet(Colony colony, ColonyEconomy.Catalog catalog) {
        Map<String, Double> out = new TreeMap<>();
        storeFlows(colony, catalog).forEach((code, f) -> out.put(code, f.net()));
        return out;
    }

    /** Lo que se produce y se gasta por pulso en las colonias que comparten el almacén de esa. */
    public Map<String, Flow> storeFlows(Colony colony, ColonyEconomy.Catalog catalog) {
        Map<String, Flow> out = new TreeMap<>();
        for (Colony c : stocks.sharing(colony)) {
            of(c, catalog).forEach((code, f) -> out.merge(code, f, Flow::plus));
        }
        return out;
    }

    /** Las cuentas del pulso mientras se recorren los edificios. */
    private final class Tally {

        private final Colony colony;
        private final Map<String, Double> available = new TreeMap<>();
        private final Map<String, Double> reserved;                     // lo que queda en las reservas de infraestructura
        private final Map<String, double[]> totals = new TreeMap<>();   // producido, gastado, posible
        private final Map<Long, BuildingFlow> buildings = new LinkedHashMap<>();

        Tally(Colony colony) {
            this.colony = colony;
            this.reserved = stocks.reserved(colony);
        }

        double available(String code) {
            return available.computeIfAbsent(code, c -> stocks.amount(colony, c));
        }

        /** Lo que hay para un edificio: con las reservas, si puede gastarlas. */
        double available(String code, boolean reserves) {
            return available(code) + (reserves ? reserved.getOrDefault(code, 0.0) : 0);
        }

        BuildingFlow building(long id) {
            return buildings.computeIfAbsent(id, x -> BuildingFlow.empty());
        }

        void produce(BuildingFlow b, String code, double amount, double potential) {
            b.outputs().merge(code, new Use(code, amount, potential, potential > amount + EPSILON), Use::plus);
            available.put(code, available(code) + amount);
            double[] t = total(code);
            t[0] += amount;
            t[2] += potential;
        }

        void consume(BuildingFlow b, String code, double amount, double wanted, boolean reserves) {
            b.inputs().merge(code, new Use(code, amount, wanted, wanted > available(code, reserves) + EPSILON),
                    Use::plus);
            double rest = Math.max(0, amount - available(code));
            if (reserves && rest > 0) {
                reserved.merge(code, -rest, Double::sum);
            }
            consume(code, amount);
        }

        void consume(String code, double amount) {
            available.put(code, Math.max(0, available(code) - amount));
            total(code)[1] += amount;
        }

        private double[] total(String code) {
            return totals.computeIfAbsent(code, c -> new double[3]);
        }
    }

    /** Las mercancías que la colonia produce, gasta o podría producir, por código. */
    public Map<String, Flow> of(Colony colony, ColonyEconomy.Catalog catalog) {
        return report(colony, catalog).total();
    }

    /** Lo mismo, con lo de cada edificio. */
    public Report report(Colony colony, ColonyEconomy.Catalog catalog) {
        Tally tally = new Tally(colony);
        for (ColonyOutput.Work w : output.plan(colony, catalog, output.extractionRates())) {
            BuildingFlow building = tally.building(w.building().getId());
            w.extracted().forEach((code, amount) -> tally.produce(building, code, amount, amount));
            w.batches().forEach(b -> manufacture(tally, building, b, w.reserves()));
        }
        for (ColonyEconomy.Need n : catalog.needs()) {
            tally.consume(n.code(), n.demand(colony.getPopulation()));
        }
        Map<String, Flow> out = new TreeMap<>();
        tally.totals.forEach((code, t) -> {
            if (t[0] > EPSILON || t[1] > EPSILON || t[2] > EPSILON) {
                out.put(code, new Flow(code, t[0], t[1], t[2]));
            }
        });
        return new Report(out, tally.buildings);
    }

    private static void manufacture(Tally tally, BuildingFlow building, ColonyOutput.Batch b, boolean reserves) {
        double wanted = b.lotsPerPulse();
        if (wanted <= 0) {
            return;
        }
        double made = Math.min(wanted, possible(tally, b.line().ingredients(), reserves));
        for (ColonyEconomy.Ingredient i : b.line().ingredients()) {
            if (i.stored()) {
                tally.consume(building, i.code(), i.quantity() * made, i.quantity() * wanted, reserves);
            }
        }
        if (b.line().storedOutput()) {
            tally.produce(building, b.line().productCode(), b.line().outputQuantity() * made,
                    b.line().outputQuantity() * wanted);
        }
        for (ColonyEconomy.Ingredient c : b.line().coproducts()) {
            if (c.stored()) {
                tally.produce(building, c.code(), c.quantity() * made, c.quantity() * made);
            }
        }
    }

    /** Lotes para los que hay ingredientes. */
    private static double possible(Tally tally, List<ColonyEconomy.Ingredient> ingredients, boolean reserves) {
        double out = Double.MAX_VALUE;
        for (ColonyEconomy.Ingredient i : ingredients) {
            if (i.stored() && i.quantity() > 0) {
                out = Math.min(out, tally.available(i.code(), reserves) / i.quantity());
            }
        }
        return out;
    }
}
