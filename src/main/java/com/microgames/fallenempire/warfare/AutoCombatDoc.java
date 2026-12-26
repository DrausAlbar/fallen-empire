package com.microgames.fallenempire.warfare;

import static com.microgames.fallenempire.battle.core.doc.DocText.rule;
import static com.microgames.fallenempire.battle.core.doc.DocText.section;

import java.util.List;

import com.microgames.fallenempire.battle.core.doc.DocSection;
import com.microgames.fallenempire.warfare.rules.AutoCombatFormulas;
import com.microgames.fallenempire.warfare.rules.RetreatRules;

/** Ficha de la pestaña Mecánicas (modo colonias): combate automático por rondas (paso 7.2). */
public final class AutoCombatDoc {

    private AutoCombatDoc() {
    }

    public static DocSection doc() {
        return section("col-combate-auto", "fa-explosion", "Combate automático",
                "En cada turno de trabajo, cada encuentro abierto resuelve una ronda con las clases y armas del "
                        + "catálogo de "
                        + "batalla, sin zonas ni distancias. Se calibra en Flotas → Combate automático contra el duelo "
                        + "táctico. Números provisionales.",
                List.of(
                        rule("Ronda", AutoCombatFormulas.ROUND_TICKS + " ticks de fuego en "
                                + AutoCombatFormulas.ROUND_STEPS + " pasos", "Todos disparan a la vez; entre paso y "
                                + "paso se cuentan las bajas y el fuego baja con ellas. Disparos sostenidos de cada "
                                + "arma con su cadencia, cargador y recarga; munición sin límite por ahora."),
                        rule("Reparto del fuego", "firma × naves", "Cada arma reparte su fuego entre los grupos "
                                + "hostiles según su peso; ×" + AutoCombatFormulas.PREFERRED_TARGET_WEIGHT
                                + " contra su tamaño preferido."),
                        rule("Impacto", "tamaño × firma del grupo × esquive", "Como en el táctico, a la distancia "
                                + "ideal del arma y con la inteligencia de referencia (×"
                                + AutoCombatFormulas.INTEL_ACCURACY + "); como mucho "
                                + Math.round(AutoCombatFormulas.MAX_HIT_CHANCE * 100) + " %. Misiles: "
                                + Math.round(AutoCombatFormulas.MISSILE_HIT_CHANCE * 100) + " % (resume bengalas y "
                                + "antiaéreos)."),
                        rule("Daño", "escudo → blindaje → casco", Math.round(AutoCombatFormulas.SHIELD_AFFECTED_SHARE
                                * 100) + " % va al escudo, reducido por su dureza; el resto y lo que el escudo no cubre "
                                + "pasan al casco por el blindaje. Los escudos se llenan al empezar cada ronda; el daño "
                                + "al casco que no basta para destruir una nave se guarda."),
                        rule("Suerte", "±" + Math.round(AutoCombatFormulas.LUCK_SPREAD * 100) + " % por grupo y paso",
                                "El único azar, el del turno de trabajo."),
                        rule("Evitar el combate", "inferioridad al empezar la ronda", "Se retira sin disparar y "
                                + "recibe el " + Math.round(AutoCombatFormulas.RETREAT_EXPOSURE * 100) + " % del fuego "
                                + "que le toca."),
                        rule("Combatir con prudencia", "pierde el " + Math.round(RetreatRules.PRUDENT_LOSS_SHARE * 100)
                                + " % de su valor", "Se retira tras la ronda."),
                        rule("Retirarse en inferioridad", "lo hostil vale ×" + RetreatRules.RETREAT_INFERIORITY,
                                "Se retira tras la ronda."),
                        rule("Luchar a muerte", "nunca se retira", "Combate hasta el final."),
                        rule("Retirada por orden", "a un sistema vecino", "El jugador puede retirar una flota trabada: "
                                + "aguanta la ronda siguiente sin disparar (" + Math.round(
                                AutoCombatFormulas.RETREAT_EXPOSURE * 100) + " % del fuego) y sale tras ella."),
                        rule("Refuerzos", "se unen en la ronda siguiente", "Una flota que llega a un combate empezado "
                                + "combate desde el turno de trabajo siguiente; el informe lo avisa a los dos bandos."),
                        rule("Retirada", "al sistema propio más cercano", "Viaja un salto hacia el sistema con colonia "
                                + "propia más cercano (si no, al vecino más cercano). Una flota sin naves se pierde con "
                                + "su carga.")),
                List.of());
    }
}
