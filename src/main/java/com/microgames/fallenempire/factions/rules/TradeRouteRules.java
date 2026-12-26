package com.microgames.fallenempire.factions.rules;

import java.util.ArrayList;
import java.util.List;

import com.microgames.fallenempire.game.rules.ImperialCalendar;

/**
 * Rutas comerciales de las colonias con el Imperio Caído (primera versión, decidida con el usuario el 25-12-2026). Cada
 * compra o venta ocupa una ruta, con un solo recurso, y la deja libre al terminar. El viaje es simulado: no hay naves en
 * el mapa ni riesgo, y no se puede cancelar. Los precios son los de la estación imperial ({@link MarketRules}).
 * <ul>
 * <li><b>Compra</b>: se paga al encargarla y bloquea su sitio en el almacén hasta que llega.</li>
 * <li><b>Venta</b>: la mercancía sale al momento del almacén y los créditos llegan al final, al precio de cuando se
 * encargó.</li>
 * </ul>
 * Puras.
 */
public final class TradeRouteRules {

    /** Rutas de cada jugador, entre todas sus colonias. */
    public static final int ROUTES = 3;
    /** Lo más que lleva una ruta. */
    public static final int CAPACITY = 1000;
    /** Lo que tarda una compra o una venta, en segundos de juego. */
    public static final long SECONDS = ImperialCalendar.JORNADA_SECONDS;

    public static final String NO_ROUTE = "Tus " + ROUTES + " rutas comerciales están ocupadas.";
    public static final String BAD_AMOUNT = "Elige una cantidad entera entre 1 y " + CAPACITY + ".";
    public static final String NOT_TRADED = "El Imperio Caído no comercia ese recurso.";
    public static final String NO_SPACE = "No hay tanto sitio libre para ese recurso en el almacén.";
    public static final String NO_STOCK = "No hay tanto de ese recurso en el almacén.";
    public static final String NO_REVENUE = "Esa venta no llega a 1 crédito.";

    private static final double EPSILON = 1e-6;

    private TradeRouteRules() {
    }

    /** Errores al comprar: la ruta, la cantidad, el sitio en el almacén y los créditos. */
    public static List<String> buy(int routesInUse, boolean traded, int amount, double room, long cost, long credits) {
        List<String> out = common(routesInUse, traded, amount);
        if (!out.isEmpty()) {
            return out;
        }
        if (amount > room + EPSILON) {
            out.add(NO_SPACE);
        }
        if (cost > credits) {
            out.add(MarketRules.NO_CREDITS);
        }
        return out;
    }

    /** Errores al vender: la ruta, la cantidad, lo que hay en el almacén y que dé algún crédito. */
    public static List<String> sell(int routesInUse, boolean traded, int amount, double stored, long revenue) {
        List<String> out = common(routesInUse, traded, amount);
        if (!out.isEmpty()) {
            return out;
        }
        if (amount > stored) {
            out.add(NO_STOCK);
        } else if (revenue <= 0) {
            out.add(NO_REVENUE);
        }
        return out;
    }

    private static List<String> common(int routesInUse, boolean traded, int amount) {
        List<String> out = new ArrayList<>();
        if (routesInUse >= ROUTES) {
            out.add(NO_ROUTE);
        }
        if (amount < 1 || amount > CAPACITY) {
            out.add(BAD_AMOUNT);
        }
        if (!traded) {
            out.add(NOT_TRADED);
        }
        return out;
    }

    /** Lo que lleva hecho una ruta, de 0 a 100. */
    public static int percent(long startedAt, long endsAt, long now) {
        if (endsAt <= startedAt) {
            return 100;
        }
        return (int) Math.max(0, Math.min(100, (now - startedAt) * 100 / (endsAt - startedAt)));
    }
}
