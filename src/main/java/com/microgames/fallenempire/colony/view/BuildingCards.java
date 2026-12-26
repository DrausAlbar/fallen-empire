package com.microgames.fallenempire.colony.view;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import com.microgames.fallenempire.colony.ColonyEconomy;
import com.microgames.fallenempire.colony.ColonyFlows;
import com.microgames.fallenempire.colony.ColonyStops;
import com.microgames.fallenempire.colony.catalog.ConstructionType;
import com.microgames.fallenempire.colony.rules.BuildCosts;
import com.microgames.fallenempire.colony.rules.StopReason;
import com.microgames.fallenempire.economy.ReferencePrices;

/**
 * Las cifras con icono de la tarjeta de un edificio: lo que produce y consume por turno de trabajo y lo que cuesta subirlo
 * de nivel. Puras; {@link ColonyViewService} les da los datos.
 */
final class BuildingCards {

    /** Código del icono de los créditos entre los de recursos. */
    static final String CREDITS = "creditos";
    private static final String PER_TURN = " por turno";
    private static final double ZERO = 0.005;
    private static final String BAD = "mal";
    private static final String USES_RESERVES = "Gasta también las reservas de infraestructura cuando se acaba lo del almacén";

    private BuildingCards() {
    }

    /** Lo que hay para pagar obras: los créditos del jugador y las existencias de la colonia. */
    record Funds(long credits, Map<String, Double> stock) {

        static final Funds NONE = new Funds(0, Map.of());
    }

    // ---------- Producción y consumo ----------

    static ColonyViews.Balance balance(ConstructionType t, int level, ColonyFlows.BuildingFlow flow,
                                       ColonyEconomy.Contribution c, FlowCards cards) {
        return new ColonyViews.Balance(produces(t, level, flow, c, cards), consumes(t, flow, c, cards));
    }

    private static List<ColonyViews.Item> produces(ConstructionType t, int level, ColonyFlows.BuildingFlow flow,
                                                   ColonyEconomy.Contribution c, FlowCards cards) {
        List<ColonyViews.Item> out = new ArrayList<>();
        flow.outputs().values().stream().filter(u -> u.wanted() >= ZERO).map(u -> output(u, cards)).forEach(out::add);
        if (c.energy() > 0) {
            out.add(resource(ReferencePrices.ENERGY, "Energía", c.energy(), cards));
        }
        if (c.credits() >= ZERO) {
            out.add(resource(CREDITS, "Créditos", c.credits(), cards));
        }
        if (c.housing() >= ZERO) {
            out.add(general("poblacion", "Habitantes", "Aloja a ", c.housing(), " habitantes"));
        }
        if (t != null && t.getStorage() > 0) {
            out.add(general("logistica", (t.getStorageSpace().isInfrastructure() ? "" : "Almacén: ")
                    + t.getStorageSpace().getLabel(), "Guarda ",
                    (double) t.getStorage() * level, " unidades"));
        }
        return out;
    }

    private static List<ColonyViews.Item> consumes(ConstructionType t, ColonyFlows.BuildingFlow flow,
                                                   ColonyEconomy.Contribution c, FlowCards cards) {
        List<ColonyViews.Item> out = new ArrayList<>();
        flow.inputs().values().stream().filter(u -> u.wanted() >= ZERO).map(u -> input(u, cards)).forEach(out::add);
        if (t != null && t.isUsesReserves()) {
            out.add(new ColonyViews.Item("", "logistica", "Reservas", "reservas", "", USES_RESERVES, null));
        }
        if (c.energy() < 0) {
            out.add(resource(ReferencePrices.ENERGY, "Energía", -c.energy(), cards));
        }
        if (c.upkeep() >= ZERO) {
            out.add(resource(CREDITS, "Mantenimiento", c.upkeep(), cards));
        }
        return out;
    }

    /** Lo que sale de verdad; si faltan ingredientes, en rojo y con lo que podría salir. */
    private static ColonyViews.Item output(ColonyFlows.Use u, FlowCards cards) {
        ColonyViews.FlowCard flow = cards.of(u.code());
        String amount = ColonyOverview.amount(u.amount());
        String note = flow.name() + ": " + amount + PER_TURN;
        return new ColonyViews.Item(u.code(), "", flow.name(), amount, u.missing() ? BAD : "", u.missing()
                ? note + " de " + ColonyOverview.amount(u.wanted()) + " posibles; " + ColonyOverview.STARVED : note, flow);
    }

    /** Lo que necesita para trabajar a pleno; en rojo si no hay bastante. */
    private static ColonyViews.Item input(ColonyFlows.Use u, FlowCards cards) {
        ColonyViews.FlowCard flow = cards.of(u.code());
        String wanted = ColonyOverview.amount(u.wanted());
        String note = flow.name() + ": " + (u.missing() ? "necesita " : "") + wanted + PER_TURN;
        return new ColonyViews.Item(u.code(), "", flow.name(), wanted, u.missing() ? BAD : "",
                u.missing() ? note + " y no hay bastante" : note, flow);
    }

    private static ColonyViews.Item resource(String code, String name, double amount, FlowCards cards) {
        String text = ColonyOverview.amount(amount);
        return new ColonyViews.Item(code, "", name, text, "", name + ": " + text + PER_TURN,
                cards.of(code));
    }

    private static ColonyViews.Item general(String icon, String name, String before, double amount, String after) {
        String text = ColonyOverview.amount(amount);
        return new ColonyViews.Item("", icon, name, text, "", before + text + after, null);
    }

    // ---------- Paradas ----------

    /** Una frase por cada cosa que no puede sacar: "Acero: falta Carbono, Hierro", "Hierro: no cabe en el almacén". */
    static List<String> stops(List<ColonyStops.Stop> stops, Map<String, String> names) {
        Map<String, List<ColonyStops.Stop>> byProduct = new LinkedHashMap<>();
        stops.forEach(s -> byProduct.computeIfAbsent(s.product(), p -> new ArrayList<>()).add(s));
        List<String> out = new ArrayList<>();
        byProduct.forEach((product, its) -> {
            String missing = its.stream().filter(s -> s.reason() == StopReason.INGREDIENT).map(s -> name(names, s.code()))
                    .collect(Collectors.joining(", "));
            List<String> why = new ArrayList<>();
            if (!missing.isEmpty()) {
                why.add("falta " + missing);
            }
            if (its.stream().anyMatch(s -> s.reason() == StopReason.SPACE)) {
                why.add("no cabe en el almacén");
            }
            out.add(name(names, product) + ": " + String.join("; ", why));
        });
        return out;
    }

    // ---------- Coste de una obra ----------

    /** Créditos y mercancías de subir a ese nivel; en rojo lo que no se puede pagar. */
    static List<ColonyViews.Item> costs(ConstructionType t, int level, Funds funds, Map<String, String> names) {
        List<ColonyViews.Item> out = new ArrayList<>();
        out.add(cost(CREDITS, "Créditos", BuildCosts.credits(t, level), funds.credits()));
        BuildCosts.goods(t, level).forEach((code, q) ->
                out.add(cost(code, name(names, code), q, funds.stock().getOrDefault(code, 0.0))));
        return out;
    }

    private static ColonyViews.Item cost(String code, String name, long price, double have) {
        boolean enough = have >= price;
        String note = name + ": " + DomainText.number(price);
        return new ColonyViews.Item(code, "", name, DomainText.number(price), enough ? "" : BAD,
                enough ? note : note + " (hay " + DomainText.number((long) Math.floor(have)) + ")", null);
    }

    private static String name(Map<String, String> names, String code) {
        return names.getOrDefault(code, code);
    }
}
