package com.microgames.fallenempire.economy.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.microgames.fallenempire.economy.catalog.ResourceTier;

/** Precio de referencia: coste de los ingredientes más el valor añadido, menos lo que valen los coproductos. */
class PriceModelTest {

    private static final double VALUE = 0.2;
    private static final double VA = 1 + VALUE;

    @Test
    void unProductoValeSusIngredientesMasElValorAnadido() {
        Map<String, Double> p = PriceModel.prices(Map.of(
                "ORE", PriceModel.Node.raw(2.0),
                "METAL", PriceModel.Node.made(2, List.of(new PriceModel.Input("ORE", 3.0)), List.of(), 4, VALUE)));
        assertEquals((6 + 4) / 2.0 * VA, p.get("METAL"), 1e-9, "ingredientes + gasto, entre lo que sale");
    }

    @Test
    void loQueValenLosCoproductosSeDescuentaDelProducto() {
        Map<String, Double> p = PriceModel.prices(Map.of(
                "ORE", PriceModel.Node.raw(2.0),
                "ACID", PriceModel.Node.raw(4.0),
                "METAL", PriceModel.Node.made(1, List.of(new PriceModel.Input("ORE", 3.0)),
                        List.of(new PriceModel.Input("ACID", 0.1)), 0, VALUE)));
        assertEquals((6 - 0.1 * 4) * VA, p.get("METAL"), 1e-9, "6 de mena − 0,4 de ácido");
        assertEquals(4.0, p.get("ACID"), 1e-9, "el coproducto conserva su propio precio");
    }

    @Test
    void elProductoPagaSiempreUnaParteDelCoste() {
        assertEquals(6 * PriceModel.MIN_PRODUCT_SHARE, PriceModel.productCost(6, 100), 1e-9);
        assertEquals(5.5, PriceModel.productCost(6, 0.5), 1e-9);
    }

    @Test
    void loAvanzadoCargaMasGastoYMasValor() {
        assertEquals((2 * ProcessingCost.WAGE_PER_GROUP + 4 * 2) / 5, ProcessingCost.perLot(ResourceTier.T2, 1, 2), 1e-9);
        assertTrue(ProcessingCost.perLot(ResourceTier.T3, 1, 2) > ProcessingCost.perLot(ResourceTier.T2, 1, 2));
        assertEquals(3 * ProcessingCost.perLot(ResourceTier.T4, 1, 2), ProcessingCost.perLot(ResourceTier.T4, 3, 2), 1e-9);
        assertTrue(ProcessingCost.valueAdded(ResourceTier.T4) > ProcessingCost.valueAdded(ResourceTier.T2));
    }
}
