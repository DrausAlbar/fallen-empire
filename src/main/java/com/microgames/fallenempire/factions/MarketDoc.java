package com.microgames.fallenempire.factions;

import static com.microgames.fallenempire.battle.core.doc.DocText.rule;
import static com.microgames.fallenempire.battle.core.doc.DocText.section;

import java.util.List;

import com.microgames.fallenempire.battle.core.doc.DocSection;
import com.microgames.fallenempire.economy.rules.ProcessingCost;
import com.microgames.fallenempire.factions.rules.MarketRules;

/** Ficha de la pestaña Mecánicas (modo colonias): estaciones de mercado de las facciones (pasos 8.1–8.2). */
public final class MarketDoc {

    private MarketDoc() {
    }

    private static String percent(double fraction) {
        return Math.round(fraction * 100) + " %";
    }

    public static DocSection doc() {
        return section("col-mercado", "fa-scale-balanced", "Facciones y mercado",
                "El Imperio Caído (en el núcleo imperial) y las tres facciones (cada una en su zona) tienen una estación "
                        + "de mercado en el sistema más cercano al centro de su sector. El mapa la marca con un rombo.",
                List.of(
                        rule("Qué comercian", "el Imperio, T1–T4; las facciones, T1–T2",
                                "Lo que diga cada facción en la herramienta (Mapa → Facciones). La energía y el agua no "
                                        + "se comercian; tampoco lo que no es mercancía."),
                        rule("Precio", "referencia ± " + (long) MarketRules.DEFAULT_SPREAD_PERCENT + " %",
                                "La facción vende por encima y compra por debajo del precio de referencia (margen de "
                                        + "cada facción). Por ahora no cambia con la oferta ni la demanda."),
                        rule("Precio de referencia", "ingredientes + gasto + aumento de valor",
                                "Una materia prima vale su precio base. Un producto, sus ingredientes más la energía y la "
                                        + "mano de obra del lote, y sobre eso un "
                                        + percent(ProcessingCost.REFINED_VALUE) + " (T2), "
                                        + percent(ProcessingCost.COMPONENT_VALUE) + " (T3) o "
                                        + percent(ProcessingCost.FINAL_VALUE) + " (T4). Se ve en Economía → "
                                        + "Producción y precios."),
                        rule("Cómo", "con una flota parada en el sistema de la estación",
                                "Compra a su bodega (un recurso a la vez, hasta llenarla) y vende lo que lleva. Paga y "
                                        + "cobra al momento con los créditos del imperio. No con una flota trabada ni con "
                                        + "orden de logística."),
                        rule("Reputación y encargos", "pendiente (8.3–8.4)", "")),
                List.of());
    }
}