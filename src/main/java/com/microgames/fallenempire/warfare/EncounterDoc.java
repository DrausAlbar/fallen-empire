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
                        + "cierra la etapa de encuentros del turno de trabajo, que avisa a cada imperio en su "
                        + "registro.",
                List.of(
                        rule("Hostiles", "solo los imperios en guerra", "Sin tratados los imperios son neutrales y "
                                + "sus flotas se cruzan sin combatir (ficha Diplomacia). Los neutrales presentes no "
                                + "entran en el combate. La protección imperial no impide combatir."),
                        rule("Flotas que pasan", "interceptadas o no", "Una flota de paso queda detenida si en el "
                                + "sistema hay una flota hostil armada que intercepta (Combatir con prudencia, Luchar a "
                                + "muerte); si no, sigue su viaje."),
                        rule("Trabadas", "paradas frente a flotas hostiles", "No se dividen ni se unen y la logística no "
                                + "las mueve; el jugador solo puede retirarlas a un sistema vecino: salen tras la próxima "
                                + "ronda, en la que no disparan."),
                        rule("Combate", "una ronda por turno", "Combate automático (ficha propia) mientras siga "
                                + "abierto; se cierra cuando ya no hay flotas hostiles paradas frente a frente, con el "
                                + "número de rondas en el aviso.")),
                List.of());
    }
}