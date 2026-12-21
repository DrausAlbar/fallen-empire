package com.microgames.fallenempire.battle.rules;

import static com.microgames.fallenempire.battle.core.doc.DocText.rule;
import static com.microgames.fallenempire.battle.core.doc.DocText.section;

import java.util.List;

import com.microgames.fallenempire.battle.core.doc.DocSection;

/**
 * Ficha de la pestaña Mecánicas: el tiempo de la batalla (BattleRules).
 * Lee sus constantes en vivo; la herramienta la junta con las demás (admin/MechanicsCatalog). Al cambiar la
 * mecánica, cambiar aquí su texto.
 */
public final class TimeDoc {

    private TimeDoc() {
    }

    public static DocSection doc() {
        return section("tiempo", "fa-clock", "Tiempo: tick, ronda y fase",
                "El tick es la unidad mínima: todo lo que va \"por turno\" (velocidad, inteligencia, recargas, "
                        + "enfriamientos, regeneración) va por tick, sea cual sea la velocidad de la partida.",
                List.of(
                        rule("Tick", BattleRules.TICK_SECONDS + " s reales", "Cada tick se resuelve entero en el servidor."),
                        rule("Ronda", BattleRules.TICKS_PER_ROUND + " ticks (" + BattleRules.TICKS_PER_ROUND
                                * BattleRules.TICK_SECONDS / 60 + " min)", "El informe de batalla es por ronda."),
                        rule("Fase", BattleRules.ROUNDS_PER_PHASE + " rondas (" + BattleRules.TICKS_PER_PHASE
                                + " ticks)", "La estrategia del bando se elige por fase y da 1 punto de mando."),
                        rule("Límite", BattleRules.MAX_ROUNDS + " rondas (" + BattleRules.MAX_TICKS + " ticks)",
                                "Ver \"Fin de la batalla\"."),
                        rule("Determinismo", "Random(semilla × 1 000 003 + tick)",
                                "Un único generador por tick para órdenes y combate: mismo estado y semilla, mismo "
                                        + "resultado.")),
                null);
    }
}
