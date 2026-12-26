package com.microgames.fallenempire.fleet.rules;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/**
 * Reglas de los astilleros (docs/plan-colonias.md 5.2): una nave tras otra; cada nivel del astillero divide lo que
 * tarda cada nave. Se paga todo el pedido al encargarlo y se devuelve lo que falte por construir si se cancela.
 */
public final class ShipyardRules {

    /** Pedidos en la cola de un astillero. */
    public static final int MAX_QUEUE = 5;
    /** Naves de un pedido. */
    public static final int MAX_QUANTITY = 50;
    /** Lo mínimo que tarda una nave, sea cual sea el nivel. */
    public static final long MIN_SECONDS = 600;

    /**
     * Clases que ofrecen los astilleros por ahora (26-12-2026, decisión del usuario: solo el carguero ligero, para
     * probar). Las demás siguen en el catálogo sin cambios y las que ya hay en el mapa funcionan; para volver a ofrecer
     * una, añadir aquí su código.
     */
    public static final Set<String> OFFERED_CLASSES = Set.of(ShipRecipes.LIGHT_HAULER);
    public static final String NOT_OFFERED = "Esa nave no está disponible por ahora.";

    private ShipyardRules() {
    }

    /** Si los astilleros ofrecen esa clase. */
    public static boolean offered(String classCode) {
        return classCode != null && OFFERED_CLASSES.contains(classCode);
    }

    /** Segundos de juego de una nave con un astillero de ese nivel (al menos nivel 1). */
    public static long seconds(int buildSeconds, int level) {
        return Math.max(MIN_SECONDS, Math.round((double) buildSeconds / Math.max(1, level)));
    }

    /** Mercancías de n naves. */
    public static Map<String, Integer> times(Map<String, Integer> unit, int n) {
        Map<String, Integer> out = new LinkedHashMap<>();
        unit.forEach((code, q) -> out.put(code, q * n));
        return out;
    }

    /** Problema de un pedido o null. */
    public static String quantityProblem(int quantity, int queued) {
        if (quantity < 1 || quantity > MAX_QUANTITY) {
            return "Pide de 1 a " + MAX_QUANTITY + " naves.";
        }
        if (queued >= MAX_QUEUE) {
            return "La cola del astillero está llena (" + MAX_QUEUE + ").";
        }
        return null;
    }
}