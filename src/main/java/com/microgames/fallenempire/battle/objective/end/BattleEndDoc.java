package com.microgames.fallenempire.battle.objective.end;

import static com.microgames.fallenempire.battle.core.doc.DocText.num;
import static com.microgames.fallenempire.battle.core.doc.DocText.rule;
import static com.microgames.fallenempire.battle.core.doc.DocText.section;

import java.util.List;

import com.microgames.fallenempire.battle.core.doc.DocSection;
import com.microgames.fallenempire.battle.rules.BattleRules;

/**
 * Ficha de la pestaña Mecánicas: el fin de la batalla.
 * Lee sus constantes en vivo; la herramienta la junta con las demás (admin/MechanicsCatalog). Al cambiar la
 * mecánica, cambiar aquí su texto.
 */
public final class BattleEndDoc {

    private BattleEndDoc() {
    }

    public static DocSection doc() {
        return section("fin", "fa-flag-checkered", "Fin de la batalla", null,
                List.of(
                        rule("Derrota", "sin naves", null),
                        rule("Derrota por moral", "moral del bando a 0", "La baja el objetivo en poder del rival. Si "
                                + "los dos bandos caen a la vez, empate."),
                        rule("Límite de rondas", String.valueOf(BattleRules.MAX_ROUNDS),
                                "Gana quien tenga al menos " + num(BattleRules.TURN_LIMIT_HULL_RATIO)
                                        + " veces el casco total del otro; si no, empate.")),
                null);
    }
}
