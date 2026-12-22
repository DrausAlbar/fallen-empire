package com.microgames.fallenempire.warfare;

import com.microgames.fallenempire.battle.core.doc.DocSection;
import com.microgames.fallenempire.game.rules.ModuleRegistryDoc;
import com.microgames.fallenempire.warfare.rules.SiegeObjectives;

/** Ficha de la pestaña Mecánicas (modo colonias): los objetivos de asedio. */
public final class SiegeDoc {

    private SiegeDoc() {
    }

    public static DocSection doc() {
        return ModuleRegistryDoc.section("col-asedio", "fa-anchor", "Objetivos de asedio",
                "Una flota parada y armada declara en la pantalla de flotas su intención contra una colonia de su "
                        + "sistema cuyo dueño está en guerra con ella; la protección de la partida decide si se permite. La intención se borra al "
                        + "ponerse en marcha la flota, y se anula sola si deja de valer (la flota pierde sus armas, la "
                        + "colonia cambia). El bloqueo rige mientras las flotas que lo declaran dominen la órbita: sin "
                        + "flotas armadas ni defensas en servicio del dueño en el sistema. Una colonia bloqueada no "
                        + "carga ni descarga mercancía por logística. Se avisa al empezar y al terminar.",
                SiegeObjectives.REGISTRY);
    }
}