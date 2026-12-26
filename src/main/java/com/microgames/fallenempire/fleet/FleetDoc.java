package com.microgames.fallenempire.fleet;

import static com.microgames.fallenempire.battle.core.doc.DocText.rule;
import static com.microgames.fallenempire.battle.core.doc.DocText.section;

import java.util.Arrays;
import java.util.List;

import com.microgames.fallenempire.battle.core.doc.DocSection;
import com.microgames.fallenempire.fleet.rules.FleetStance;
import com.microgames.fallenempire.fleet.rules.InitialFleet;
import com.microgames.fallenempire.fleet.rules.ShipCostDraft;
import com.microgames.fallenempire.fleet.rules.ShipRecipes;
import com.microgames.fallenempire.fleet.rules.ShipyardRules;
import com.microgames.fallenempire.fleet.rules.TravelRules;

/**
 * Ficha de la pestaña Mecánicas (modo colonias): flotas del mapa y su movimiento. Lee sus constantes en vivo; al
 * cambiar estas reglas, cambiar aquí su texto.
 */
public final class FleetDoc {

    private FleetDoc() {
    }

    public static DocSection doc() {
        return section("col-flotas", "fa-rocket", "Flotas, astilleros y movimiento",
                "Una flota está en un sistema o viaja por las rutas, por el camino más corto, a la velocidad de su "
                        + "nave más lenta (la velocidad de la clase en el catálogo de batalla). Cada tramo termina con "
                        + "un evento de llegada; detenerla la deja en el siguiente sistema.",
                List.of(
                        rule("Tiempo de un tramo", "longitud × " + (long) TravelRules.SECONDS_PER_UNIT_AT_SPEED_1
                                + " / velocidad s", "Mínimo " + TravelRules.MIN_LEG_SECONDS + " s de juego."),
                        rule("Flota inicial", InitialFleet.ships().toString(), "En el sistema del planeta natal, al "
                                + "nacer el imperio."),
                        rule("Coste de una nave", "valor × " + ShipCostDraft.GOODS_PER_VALUE + " mercancías, × "
                                + ShipCostDraft.CREDITS_PER_VALUE + " cr, × " + (long) ShipCostDraft.SECONDS_PER_VALUE
                                + " s", "Borrador de cada clase según su valor (Flotas → Coste de naves). Militares: "
                                + "placas, blindajes, armas, láser, escudos, propulsores, sensores y computadoras; las "
                                + "civiles, placas, piezas mecánicas, componentes y propulsores. El carguero ligero tiene "
                                + "receta propia: " + units(ShipRecipes.LIGHT_HAULER) + "."),
                        rule("Naves disponibles", String.join(", ", ShipyardRules.OFFERED_CLASSES), "Lo único que "
                                + "ofrecen los astilleros por ahora, para probar. Las demás clases siguen en el "
                                + "catálogo sin cambios."),
                        rule("Astillero", "tiempo de la nave / nivel", "Toda colonia nace con uno a nivel 1 en el distrito "
                                + "orbital; es único y no se demuele. Se paga "
                                + "todo el pedido al encargarlo (créditos del imperio y mercancías del almacén); una "
                                + "nave tras otra, cada una se une a la flota de la colonia. Hasta "
                                + ShipyardRules.MAX_QUEUE + " pedidos de " + ShipyardRules.MAX_QUANTITY
                                + " naves; cancelar devuelve lo de las que faltan."),
                        rule("Mantenimiento", "valor × " + ShipCostDraft.UPKEEP_PER_VALUE + " cr por nave y turno",
                                "Se paga en cada turno de trabajo. Con créditos en negativo no se puede encargar "
                                        + "nada."),
                        rule("Dividir y unir", "solo paradas", "Al dividir queda al menos una nave; se unen flotas "
                                + "propias paradas en el mismo sistema."),
                        rule("Visión", "donde están sus flotas", "Si viaja, el último sistema que dejó. También "
                                + "se ve lo que ven los aliados y quien comparte visión por tratado.")),
                Arrays.stream(FleetStance.values()).map(s -> "Postura: " + s.getLabel() + ". " + s.getDescription())
                        .toList());
    }

    /** "12 mercancías, 77 unidades y 3000 cr". */
    private static String units(String classCode) {
        ShipCostDraft.Draft d = ShipRecipes.of(classCode).orElseThrow();
        return d.inputs().size() + " mercancías, " + d.inputs().values().stream().mapToInt(Integer::intValue).sum()
                + " unidades y " + d.credits() + " cr";
    }
}