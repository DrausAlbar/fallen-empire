package com.microgames.fallenempire.fleet;

import static com.microgames.fallenempire.battle.core.doc.DocText.rule;
import static com.microgames.fallenempire.battle.core.doc.DocText.section;

import java.util.List;

import com.microgames.fallenempire.battle.core.doc.DocSection;
import com.microgames.fallenempire.fleet.rules.InactivityRules;
import com.microgames.fallenempire.game.services.PlayerActivity;

/** Ficha de la pestaña Mecánicas (modo colonias): jugadores inactivos (paso 9.4). */
public final class InactivityDoc {

    private InactivityDoc() {
    }

    public static DocSection doc() {
        return section("col-inactividad", "fa-bed", "Jugadores inactivos",
                "Cada página de una partida que abre un jugador cuenta como visita (se guarda como mucho una vez cada "
                        + PlayerActivity.THROTTLE.toMinutes() + " minutos reales).",
                List.of(
                        rule("Inactivo", "tras " + InactivityRules.INACTIVE_AFTER_CYCLES + " ciclos sin visitas",
                                "Se cuenta desde la última visita o, si nunca entró, desde que se unió."),
                        rule("Flotas", InactivityRules.DEFENSIVE.getLabel(),
                                "Solo las flotas paradas sin tarea; las de logística siguen con la suya."),
                        rule("Vuelta", "deja de estar inactivo en el turno de trabajo siguiente",
                                "Las posturas se quedan como estén. Si no vuelve, pasará a pirata (fase 10)."),
                        rule("Clasificación", "se marca como inactivo", "Sigue puntuando.")),
                List.of());
    }
}