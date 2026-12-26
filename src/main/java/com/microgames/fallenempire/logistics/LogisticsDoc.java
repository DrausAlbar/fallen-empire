package com.microgames.fallenempire.logistics;

import static com.microgames.fallenempire.battle.core.doc.DocText.rule;
import static com.microgames.fallenempire.battle.core.doc.DocText.section;

import java.util.Arrays;
import java.util.List;

import com.microgames.fallenempire.battle.core.doc.DocSection;
import com.microgames.fallenempire.logistics.rules.LogisticsProblem;
import com.microgames.fallenempire.logistics.rules.LogisticsRules;

/**
 * Ficha de la pestaña Mecánicas (modo colonias): órdenes logísticas. Lee sus constantes en vivo; al cambiar estas
 * reglas, cambiar aquí su texto.
 */
public final class LogisticsDoc {

    private LogisticsDoc() {
    }

    public static DocSection doc() {
        return section("col-logistica", "fa-truck-ramp-box", "Logística",
                "Una orden logística lleva una mercancía de una colonia propia a otra con una flota de carga asignada, "
                        + "hasta una cantidad por ciclo imperial y dejando un mínimo en el origen. La flota va y viene "
                        + "sola por las rutas; la mercancía viaja a bordo de verdad.",
                List.of(
                        rule("Carga de un viaje", "mín(bodega, cupo que falta, origen − mínimo)", "La bodega es la "
                                + "suma de la carga de sus naves. El cupo vuelve a 0 al empezar cada ciclo."),
                        rule("En cada turno de trabajo", "cargar → viajar → descargar → volver", "En la etapa de "
                                + "logística, "
                                + "las órdenes de más prioridad primero (de " + LogisticsRules.MIN_PRIORITY + " a "
                                + LogisticsRules.MAX_PRIORITY + "); con poca mercancía en un origen, cargan antes."),
                        rule("Destino lleno", "lo que no cabe sigue a bordo", "Se descarga cuando haya sitio."),
                        rule("Sitio en el destino", "obligatorio para crear la orden", "Si la mercancía no tiene límite en "
                                + "el almacén de destino, la orden no se crea hasta que se le asigne espacio, y eso se puede "
                                + "hacer en el mismo formulario."),
                        rule("Bloqueo", "ni carga ni descarga", "Si el origen o el destino está bloqueado (asedio), la "
                                + "flota espera hasta que acabe el bloqueo."),
                        rule("Flota asignada", "ocupada y en postura Evitar combate", "No se le pueden dar otras "
                                + "órdenes; borrar la orden la deja libre (descarga en una colonia propia si está en "
                                + "su sistema)."),
                        rule("Límite", LogisticsRules.MAX_ORDERS + " órdenes por imperio", "")),
                Arrays.stream(LogisticsProblem.values()).filter(LogisticsProblem::isFailing)
                        .map(p -> "Motivo de fallo: " + p.getLabel()).toList());
    }
}