package com.microgames.fallenempire.victory;

import com.microgames.fallenempire.battle.core.doc.DocSection;
import com.microgames.fallenempire.game.rules.ModuleRegistryDoc;
import com.microgames.fallenempire.victory.rules.PointsRules;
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
                "La partida elige su tipo de victoria al crearse. Tras el control, cada sector dominado da "
                        + PointsRules.SECTOR_POINTS_PER_PULSE + " punto por turno a su dueño; al final de cada "
                        + "turno de trabajo, "
                        + "la condición mira los puntos de cada imperio (los de una alianza se suman y ganan juntos), la meta y si "
                        + "se acabó el tiempo. Si alguien "
                        + "gana, la partida termina y todos reciben la clasificación final en su registro.",
                VictoryConditions.REGISTRY);
    }
}