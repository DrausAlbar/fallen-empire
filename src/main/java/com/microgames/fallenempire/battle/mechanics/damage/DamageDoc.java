package com.microgames.fallenempire.battle.mechanics.damage;

import static com.microgames.fallenempire.battle.core.doc.DocText.pct;
import static com.microgames.fallenempire.battle.core.doc.DocText.rule;
import static com.microgames.fallenempire.battle.core.doc.DocText.section;

import java.util.List;

import com.microgames.fallenempire.battle.combat.CombatFormulas;
import com.microgames.fallenempire.battle.core.doc.DocSection;

/**
 * Ficha de la pestaña Mecánicas: el daño, el escudo y el blindaje.
 * Lee sus constantes en vivo; la herramienta la junta con las demás (admin/MechanicsCatalog). Al cambiar la
 * mecánica, cambiar aquí su texto.
 */
public final class DamageDoc {

    private DamageDoc() {
    }

    public static DocSection doc() {
        return section("dano", "fa-burst", "Daño, escudo y blindaje",
                "Cada grupo atacado se convierte en naves virtuales con la vida media del grupo; cada impacto cae en "
                        + "una de ellas con el daño del arma, sin dado.",
                List.of(
                        rule("Fuego focalizado", pct(CombatFormulas.FOCUS_FRACTION) + " de las naves",
                                "Redondeando hacia abajo: sus impactos van en paquete contra una nave; lo que sobra "
                                        + "al destruirla se pierde. El resto, cada impacto a una nave al azar."),
                        rule("Escudo", pct(CombatFormulas.SHIELD_AFFECTED_SHARE) + " del impacto × penetración / dureza",
                                "Esa parte va al escudo, reducida por su dureza (tope 100 %; la dureza baja con el escudo "
                                        + "que le queda). Si el escudo no la cubre entera, lo que falta pasa al casco."),
                        rule("Paso al casco", pct(CombatFormulas.SHIELD_BLEED_SHARE) + " del impacto",
                                "Siempre, aunque quede escudo; en el casco actúa el blindaje."),
                        rule("Blindaje", pct(1 - CombatFormulas.ARMOR_AFFECTED_SHARE) + " + "
                                        + pct(CombatFormulas.ARMOR_AFFECTED_SHARE) + " × penetración / blindaje",
                                "Sobre lo que llega al casco: esa parte siempre entra; el blindaje solo reduce el resto.")),
                null);
    }
}
