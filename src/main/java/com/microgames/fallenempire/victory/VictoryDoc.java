package com.microgames.fallenempire.victory;

import com.microgames.fallenempire.battle.core.doc.DocSection;
import com.microgames.fallenempire.game.rules.ModuleRegistryDoc;
import com.microgames.fallenempire.victory.rules.VictoryConditions;

/**
 * Ficha de la pestaña Mecánicas (modo colonias): las condiciones de victoria. Lee el registro en vivo; al cambiar
 * una condición, cambiar su descripción en su clase.
 */
public final class VictoryDoc {

    private VictoryDoc() {
    }

    public static DocSection doc() {
        return ModuleRegistryDoc.section("col-victoria", "fa-trophy", "Victoria",
                "La partida elige su tipo de victoria al crearse; el pulso consulta la condición con los puntos de "
                        + "cada imperio, la meta y si se acabó el tiempo.",
                VictoryConditions.REGISTRY);
    }
}