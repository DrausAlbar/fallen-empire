package com.microgames.fallenempire.factions;

import com.microgames.fallenempire.battle.core.doc.DocSection;
import com.microgames.fallenempire.factions.rules.FactionBehaviors;
import com.microgames.fallenempire.game.rules.ModuleRegistryDoc;

/** Ficha de la pestaña Mecánicas (modo colonias): el comportamiento de las facciones no jugadoras. */
public final class FactionsDoc {

    private FactionsDoc() {
    }

    public static DocSection doc() {
        return ModuleRegistryDoc.section("col-facciones", "fa-flag", "Facciones no jugadoras",
                "Cada facción del mapa tiene un comportamiento que decide qué hace en cada turno de trabajo.",
                FactionBehaviors.REGISTRY);
    }
}