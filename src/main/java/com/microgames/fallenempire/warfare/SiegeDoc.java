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
                "La flota atacante declara su intención al asediar una colonia; la protección de la partida decide "
                        + "si se permite.",
                SiegeObjectives.REGISTRY);
    }
}