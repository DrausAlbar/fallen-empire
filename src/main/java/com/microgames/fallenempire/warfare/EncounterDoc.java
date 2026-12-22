package com.microgames.fallenempire.warfare;

import static com.microgames.fallenempire.battle.core.doc.DocText.rule;
import static com.microgames.fallenempire.battle.core.doc.DocText.section;

import java.util.List;

import com.microgames.fallenempire.battle.core.doc.DocSection;

/** Ficha de la pestaña Mecánicas (modo colonias): encuentros entre flotas hostiles (paso 7.1). */
public final class EncounterDoc {

    private EncounterDoc() {
    }

    public static DocSection doc() {
        return section("col-encuentros", "fa-triangle-exclamation", "Encuentros",
                "Hay un encuentro en un sistema cuando están paradas en él flotas de imperios hostiles. Lo abre y lo "
                        + "cierra la etapa de encuentros del pulso, que avisa a cada imperio en su registro.",
                List.of(
                        rule("Hostiles", "todos los imperios distintos", "Hasta la diplomacia (fase 11). La "
                                + "protección imperial no impide combatir."),
                        rule("Flotas que pasan", "no se encuentran", "Solo cuentan las paradas en el sistema al llegar "
                                + "el pulso; las intercepciones llegan con las posturas (7.3)."),
                        rule("Combate", "pendiente (7.2)", "Cada encuentro se resolverá por rondas repartidas en el "
                                + "tiempo.")),
                List.of());
    }
}