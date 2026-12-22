package com.microgames.fallenempire.economy.rules;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Precio de referencia (docs/plan-colonias.md, P5c): las materias primas sin receta (también la energía y el agua)
 * tienen un precio base; un producto vale lo que cuestan sus ingredientes por unidad producida, más un valor añadido
 * por paso de fabricación. Puro: recibe el catálogo ya leído.
 */
public final class PriceModel {

    /** Valor añadido de cada paso de fabricación sobre el coste de los ingredientes. */
    public static final double VALUE_ADDED = 0.25;
    /** Precio de una materia prima sin precio base escrito. */
    public static final double DEFAULT_BASE_PRICE = 1;
    /** Cantidad de un ingrediente por definir. */
    public static final double DEFAULT_QUANTITY = 1;

    private PriceModel() {
    }

    /** Un ingrediente: recurso y cantidad por lote (null = por definir). */
    public record Input(String code, Double quantity) {
    }

    /** Cómo se obtiene un recurso: su precio base (sin receta) o su receta. */
    public record Node(Double basePrice, boolean hasRecipe, double outputQuantity, List<Input> inputs) {

        public static Node raw(Double basePrice) {
            return new Node(basePrice, false, 1, List.of());
        }
    }

    /** Precio de referencia de cada recurso. Los ciclos (que la herramienta no deja crear) valen el precio por defecto. */
    public static Map<String, Double> prices(Map<String, Node> catalog) {
        Map<String, Double> out = new HashMap<>();
        for (String code : catalog.keySet()) {
            price(code, catalog, out, new java.util.HashSet<>());
        }
        return out;
    }

    private static double price(String code, Map<String, Node> catalog, Map<String, Double> done,
                                java.util.Set<String> visiting) {
        Double known = done.get(code);
        if (known != null) {
            return known;
        }
        Node n = catalog.get(code);
        if (n == null || !visiting.add(code)) {
            return DEFAULT_BASE_PRICE;
        }
        double p;
        if (!n.hasRecipe()) {
            p = n.basePrice() == null ? DEFAULT_BASE_PRICE : n.basePrice();
        } else {
            double cost = 0;
            for (Input i : n.inputs()) {
                double q = i.quantity() == null ? DEFAULT_QUANTITY : i.quantity();
                cost += q * price(i.code(), catalog, done, visiting);
            }
            double out = n.outputQuantity() > 0 ? n.outputQuantity() : 1;
            p = cost / out * (1 + VALUE_ADDED);
        }
        visiting.remove(code);
        done.put(code, p);
        return p;
    }
}