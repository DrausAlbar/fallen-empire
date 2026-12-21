package com.microgames.fallenempire.battle.objective;

import static com.microgames.fallenempire.battle.core.doc.DocText.num;
import static com.microgames.fallenempire.battle.core.doc.DocText.rule;
import static com.microgames.fallenempire.battle.core.doc.DocText.section;

import java.util.List;

import com.microgames.fallenempire.battle.core.ObjectiveRules;
import com.microgames.fallenempire.battle.core.doc.DocSection;

/**
 * Ficha de la pestaña Mecánicas: el objetivo de la batalla.
 * Lee sus constantes en vivo; la herramienta la junta con las demás (admin/MechanicsCatalog). Al cambiar la
 * mecánica, cambiar aquí su texto.
 */
public final class ObjectiveDoc {

    private ObjectiveDoc() {
    }

    public static DocSection doc() {
        return section("objetivo", "fa-flag", "Objetivo de la batalla",
                "Las reglas son del tipo de partida (ObjectiveSettings en fe_game_type): la partida las copia al "
                        + "crearse y cada batalla al empezar. Los valores de abajo son los de la Partida normal.",
                List.of(
                        rule("Tipo de partida", "Partida normal: con objetivo", "Un tipo sin objetivo solo se gana "
                                + "destruyendo la flota (o al límite de rondas)."),
                        rule("Zona", "Tierra de nadie (zona " + ObjectiveRules.OBJECTIVE_ZONE + ")",
                                "La zona central del eje."),
                        rule("Firma en la zona", "firma de serie de los grupos parados", "Firma de la clase × factor "
                                + "del número de naves, sin modificadores, marcha ni emisión. Solo cuentan los grupos "
                                + "quietos en la zona: los que van de paso, no (ZoneControl)."),
                        rule("Tomar el control", ObjectiveRules.CAPTURE_TICKS + " ticks seguidos por delante",
                                "Quien tiene más firma en la zona sin controlarla cuenta los ticks; si lo alcanzan, lo "
                                        + "superan o se va, vuelve a empezar. Al llegar la toma y el rival la pierde. "
                                        + "El control sigue aunque la zona se vacíe (Capture)."),
                        rule("Moral", num(ObjectiveRules.START_MORALE) + " al empezar", "Al cerrar cada ronda, el "
                                + "bando sin el control pierde " + num(ObjectiveRules.MORALE_LOSS_PER_ROUND)
                                + " de moral si el rival lo tiene (MoraleDrain). A 0 pierde la batalla."),
                        rule("Moral de clase y grupo", "sin uso todavía", "Cada clase tiene su moral (100 por "
                                + "defecto) y cada grupo empieza con la de su clase, pero aún no cambia ni decide "
                                + "nada.")),
                null);
    }
}
