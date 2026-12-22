package com.microgames.fallenempire.warfare;

import com.microgames.fallenempire.battle.core.doc.DocSection;
import com.microgames.fallenempire.game.rules.ModuleRegistryDoc;
import com.microgames.fallenempire.warfare.rules.BattleResolvers;

/** Ficha de la pestaña Mecánicas (modo colonias): cómo se resuelven los encuentros entre flotas. */
public final class BattleResolverDoc {

    private BattleResolverDoc() {
    }

    public static DocSection doc() {
        return ModuleRegistryDoc.section("col-combate", "fa-explosion", "Resolución de combates",
                "Cuando flotas hostiles coinciden en un sistema, el modo de juego decide cómo se resuelve el "
                        + "encuentro.",
                BattleResolvers.REGISTRY);
    }
}