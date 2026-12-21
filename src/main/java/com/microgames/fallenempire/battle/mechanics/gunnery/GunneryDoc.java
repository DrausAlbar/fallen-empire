package com.microgames.fallenempire.battle.mechanics.gunnery;

import static com.microgames.fallenempire.battle.core.doc.DocText.num;
import static com.microgames.fallenempire.battle.core.doc.DocText.pct;
import static com.microgames.fallenempire.battle.core.doc.DocText.rule;
import static com.microgames.fallenempire.battle.core.doc.DocText.section;

import java.util.List;

import com.microgames.fallenempire.battle.combat.CombatFormulas;
import com.microgames.fallenempire.battle.core.doc.DocSection;

/**
 * Ficha de la pestaña Mecánicas: la puntería.
 * Lee sus constantes en vivo; la herramienta la junta con las demás (admin/MechanicsCatalog). Al cambiar la
 * mecánica, cambiar aquí su texto.
 */
public final class GunneryDoc {

    private GunneryDoc() {
    }

    public static DocSection doc() {
        return section("punteria", "fa-bullseye", "Puntería",
                "Probabilidad de impacto de cada disparo = F_tamaño × F_firma × F_info × F_esquive × precisión, con tope "
                        + "y sin suelo. Cada montura de cada nave tira su dado.",
                List.of(
                        rule("F_tamaño", "1 / (1 + ⅓ × (resolución / tamaño)²)",
                                "Tamaño = firma de serie de la clase, por nave. 75 % con tamaño = resolución; 43 % con la "
                                        + "mitad; con naves más grandes, hasta 100 %: solo resta."),
                        rule("F_firma", "(firma del grupo / firma mínima del arma)^"
                                        + num(CombatFormulas.SIGNATURE_BONUS_EXPONENT),
                                "Entre ×" + num(CombatFormulas.SIGNATURE_BONUS_MIN) + " y ×"
                                        + num(CombatFormulas.SIGNATURE_BONUS_MAX) + ". La firma del grupo es la de "
                                        + "impacto: la física (sin marcha ni emisión) × el factor de naves del impacto."),
                        rule("F_inteligencia", "×" + num(CombatFormulas.MIN_INTEL_ACCURACY) + " en Posicionando → ×"
                                        + num(CombatFormulas.MAX_INTEL_ACCURACY) + " en Completado, en línea recta",
                                "Cada arma decide desde qué inteligencia dispara (inteligencia mínima)."),
                        rule("Evasión del blanco (E)", "velocidad actual / 100 × maniobrabilidad",
                                "La velocidad a la que va: la de su marcha (50, 75 o 100 % de la de la clase) o la de "
                                        + "los postquemadores, con los modificadores de velocidad y evasión."),
                        rule("F_esquive", "1 / (1 + (E·(d+1) / V)²) × 1 / (1 + (E / ((d+1)·T))²)",
                                "d = distancia en unidades / " + num(CombatFormulas.DISTANCE_STEP_UNITS)
                                        + ". V velocidad del proyectil (de lejos el blanco se aparta mientras vuela) y T "
                                        + "seguimiento (de cerca cruza el visor)."),
                        rule("Distancia ideal", "(√(V / T) - 1) × " + num(CombatFormulas.DISTANCE_STEP_UNITS) + " u",
                                "Donde el arma esquiva menos, sea cual sea el blanco; V × T dice lo ágil que puede ser."),
                        rule("Alcance", "unidades del mapa", "Distancia entre las posiciones de los dos grupos; el arma "
                                + "llega hasta su alcance máximo."),
                        rule("Tope", pct(CombatFormulas.MAX_HIT_CHANCE), "Nunca se acierta seguro.")),
                null);
    }
}
