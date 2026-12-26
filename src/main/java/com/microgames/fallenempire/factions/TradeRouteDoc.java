package com.microgames.fallenempire.factions;

import static com.microgames.fallenempire.battle.core.doc.DocText.rule;
import static com.microgames.fallenempire.battle.core.doc.DocText.section;

import java.util.List;

import com.microgames.fallenempire.battle.core.doc.DocSection;
import com.microgames.fallenempire.factions.rules.TradeRouteRules;
import com.microgames.fallenempire.game.rules.ImperialCalendar;

/** Ficha de la pestaña Mecánicas (modo colonias): rutas comerciales de las colonias con el Imperio Caído. */
public final class TradeRouteDoc {

    private TradeRouteDoc() {
    }

    public static DocSection doc() {
        return section("col-rutas-comerciales", "fa-right-left", "Rutas comerciales",
                "Una colonia compra y vende al Imperio Caído desde su página de Comercio, sin naves: el viaje es "
                        + "simulado. Primera versión.",
                List.of(
                        rule("Rutas", TradeRouteRules.ROUTES + " por jugador, entre todas sus colonias",
                                "Cada compra o venta ocupa una, con un solo recurso y hasta " + TradeRouteRules.CAPACITY
                                        + " unidades. Queda libre al terminar. No se puede cancelar."),
                        rule("Duración", ImperialCalendar.duration(TradeRouteRules.SECONDS),
                                "La misma para comprar y vender y para cualquier colonia."),
                        rule("Comprar", "se paga al encargar",
                                "Hace falta sitio libre en el almacén (no cuenta el de las reservas). Queda bloqueado "
                                        + "hasta que llega la mercancía: ni la producción ni la logística lo usan, y el "
                                        + "límite no puede bajar de ahí."),
                        rule("Vender", "se cobra al terminar",
                                "La mercancía sale del almacén al momento. El precio es el de cuando se encargó."),
                        rule("Precio", "el de la estación imperial",
                                "El de referencia con el margen del Imperio Caído (Mapa → Facciones), y los recursos de "
                                        + "sus niveles.")),
                List.of());
    }
}
