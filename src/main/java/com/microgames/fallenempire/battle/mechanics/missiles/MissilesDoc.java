package com.microgames.fallenempire.battle.mechanics.missiles;

import static com.microgames.fallenempire.battle.core.doc.DocText.num;
import static com.microgames.fallenempire.battle.core.doc.DocText.pct;
import static com.microgames.fallenempire.battle.core.doc.DocText.rule;
import static com.microgames.fallenempire.battle.core.doc.DocText.section;

import java.util.List;

import com.microgames.fallenempire.battle.combat.CombatFormulas;
import com.microgames.fallenempire.battle.core.doc.DocSection;

/**
 * Ficha de la pestaña Mecánicas: los misiles.
 * Lee sus constantes en vivo; la herramienta la junta con las demás (admin/MechanicsCatalog). Al cambiar la
 * mecánica, cambiar aquí su texto.
 */
public final class MissilesDoc {

    private MissilesDoc() {
    }

    public static DocSection doc() {
        return section("misiles", "fa-rocket", "Misiles",
                "Misiles y torpedos no usan la puntería: si pasan las defensas, impactan. Se resuelven antes que las demás "
                        + "armas.",
                List.of(
                        rule("Antiaéreo: misiles que atiende", "disparos por tick de su cadencia × monturas × naves",
                                "Lo intentan los antiaéreos del bando del blanco cuyo alcance llega al blanco, del más "
                                        + "avanzado al más retrasado. Cadencia 0,5: 2 misiles por montura. Cada misil "
                                        + "atendido gasta 1 munición y ocupa ese disparo de la montura, que no dispara."),
                        rule("Antiaéreo: intentos por misil", "1 + ⌊distancia / velocidad del misil⌋",
                                "El misil se resuelve en el tick en que se lanza; su vuelo se simula: un intento al "
                                        + "lanzarse y otro por cada tick entero de vuelo (velocidad en unidades por tick, "
                                        + "como las naves): más lejos o más lento, más intentos."),
                        rule("Antiaéreo: derribo", "1 − (1 − " + pct(CombatFormulas.INTERCEPT_ATTEMPT_CHANCE) + ")^intentos",
                                pct(CombatFormulas.interceptChance(CombatFormulas.INTERCEPT_ATTEMPT_CHANCE, 1)) + " con 1 intento, "
                                        + pct(CombatFormulas.interceptChance(CombatFormulas.INTERCEPT_ATTEMPT_CHANCE, 2)) + " con 2, "
                                        + pct(CombatFormulas.interceptChance(CombatFormulas.INTERCEPT_ATTEMPT_CHANCE, 3))
                                        + " con 3."),
                        rule("Bengalas", "Weapon.selfDefense × distancia × velocidad",
                                "Después del antiaéreo, solo contra misiles lanzados a su propio grupo; cada misil gasta 1 "
                                        + "bengala de una nave. Distancia: " + pct(CombatFormulas.MISSILE_DEFENSE_CLOSE_FACTOR)
                                        + " a quemarropa → 100 % a " + num(CombatFormulas.MISSILE_DEFENSE_FULL_DISTANCE)
                                        + " u. Velocidad: " + num(CombatFormulas.MISSILE_REFERENCE_SPEED) + " / velocidad, tope ×"
                                        + num(CombatFormulas.MISSILE_SPEED_MAX_FACTOR) + "."),
                        rule("Impacto", pct(CombatFormulas.MISSILE_HIT_CHANCE), "El que pasa, impacta.")),
                null);
    }
}
