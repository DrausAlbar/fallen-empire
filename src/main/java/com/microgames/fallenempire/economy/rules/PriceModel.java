package com.microgames.fallenempire.economy.rules;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Precio de referencia (docs/plan-colonias.md, P5c): las materias primas sin receta (también la energía y el agua)
 * tienen un precio base; un producto vale lo que cuestan sus ingredientes por unidad producida, más el gasto de energía y
 * mano de obra, más un aumento de valor según su nivel ({@link ProcessingCost}). Si la receta da coproductos, lo que valen se descuenta del coste del producto
 * ({@link #productCost}). Puro: recibe el catálogo ya leído.
 */
public final class PriceModel {

    /** Precio de una materia prima sin precio base escrito. */
    public static final double DEFAULT_BASE_PRICE = 1;
    /** Cantidad de un ingrediente por definir. */
    public static final double DEFAULT_QUANTITY = 1;
    /**
     * Parte del coste de la receta que paga siempre el producto, por mucho que valgan sus coproductos: sin ella, unos
     * coproductos caros dejarían el producto más barato que su materia prima.
     */
    public static final double MIN_PRODUCT_SHARE = 0.9;

    private PriceModel() {
    }

    /** Un ingrediente: recurso y cantidad por lote (null = por definir). */
    public record Input(String code, Double quantity) {
    }

    /**
     * Cómo se obtiene un recurso: su precio base (sin receta) o su receta, con sus coproductos (cantidad por lote), el
     * gasto de fabricar un lote y el aumento de valor (0,1 = 10 %).
     */
    public record Node(Double basePrice, boolean hasRecipe, double outputQuantity, List<Input> inputs,
                       List<Input> coproducts, double processing, double valueAdded) {

        public static Node raw(Double basePrice) {
            return new Node(basePrice, false, 1, List.of(), List.of(), 0, 0);
        }

        public static Node made(double outputQuantity, List<Input> inputs, List<Input> coproducts, double processing,
                                double valueAdded) {
            return new Node(null, true, outputQuantity, inputs, coproducts, processing, valueAdded);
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
            double product = productCost(cost, coproductValue(n, catalog, done, visiting));
            p = (product + n.processing()) / out * (1 + n.valueAdded());
        }
        visiting.remove(code);
        done.put(code, p);
        return p;
    }

    /**
     * Coste que carga el producto (método del crédito por subproducto): el de los ingredientes menos lo que valen sus
     * coproductos, sin bajar de {@value #MIN_PRODUCT_SHARE} del coste.
     */
    public static double productCost(double ingredientsCost, double coproductValue) {
        return Math.max(ingredientsCost - coproductValue, ingredientsCost * MIN_PRODUCT_SHARE);
    }

    /** Lo que valen los coproductos de un lote, cada uno a su propio precio (el de su receta o su precio base). */
    private static double coproductValue(Node n, Map<String, Node> catalog, Map<String, Double> done,
                                         java.util.Set<String> visiting) {
        double value = 0;
        for (Input c : n.coproducts()) {
            double q = c.quantity() == null ? DEFAULT_QUANTITY : c.quantity();
            value += q * price(c.code(), catalog, done, visiting);
        }
        return value;
    }
}