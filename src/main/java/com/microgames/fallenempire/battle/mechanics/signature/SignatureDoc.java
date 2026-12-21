package com.microgames.fallenempire.battle.mechanics.signature;

import static com.microgames.fallenempire.battle.core.doc.DocText.num;
import static com.microgames.fallenempire.battle.core.doc.DocText.rule;
import static com.microgames.fallenempire.battle.core.doc.DocText.section;

import java.util.List;

import com.microgames.fallenempire.battle.combat.CombatFormulas;
import com.microgames.fallenempire.battle.combat.IntelFormulas;
import com.microgames.fallenempire.battle.core.doc.DocSection;

/**
 * Ficha de la pestaña Mecánicas: la firma como referencia.
 * Lee sus constantes en vivo; la herramienta la junta con las demás (admin/MechanicsCatalog). Al cambiar la
 * mecánica, cambiar aquí su texto.
 */
public final class SignatureDoc {

    private SignatureDoc() {
    }

    public static DocSection doc() {
        return section("firma", "fa-signal", "La firma como referencia",
                "La firma es el tamaño de la nave y la medida de todo lo demás: lo que cuesta, lo rápida que es, lo "
                        + "fácil que es acertarle y lo fácil que es verla. Escala actual: caza ligero 120, pesado 600, "
                        + "destructor 2400, crucero 4800, nave de apoyo 8000, acorazado 14600, capital 15000.",
                List.of(
                        rule("Valor (coste)", "≈ 1,15 × firma", "Se guarda en cada clase y se ajusta a mano; reparte "
                                + "puntos entre ataque, resistencia y utilidad (pestaña Resumen)."),
                        rule("Velocidad", "100 × √(empuje total / firma)", "El doble de velocidad pide 4 veces el "
                                + "empuje; los propulsores van en unidades de firma."),
                        rule("Puntería", "resolución del arma frente a la firma", "La resolución es la firma del "
                                + "blanco para el que está hecha el arma: contra él, 75 % de base."),
                        rule("Detección", "señal: firma del grupo frente a la que necesita el radar", "El cono va en "
                                + "unidades de firma: es la firma que el radar necesita a distancia 0."),
                        rule("Firma de impacto", "firma física × (naves / referencia)^"
                                + num(CombatFormulas.IMPACT_GROUP_EXPONENT) + " frente a la firma mínima del arma",
                                "Sin marcha, postquemadores ni emisión: lo grande se acierta mejor. Referencia: pequeñas "
                                + CombatFormulas.GROUP_REFERENCE_SMALL + ", medianas " + CombatFormulas.GROUP_REFERENCE_MEDIUM
                                + ", grandes " + CombatFormulas.GROUP_REFERENCE_LARGE + " naves."),
                        rule("Firma física", "firma × modificadores de firma", "El tamaño: no cambia con la marcha "
                                + "ni con los sensores. En tránsito ×" + num(CombatFormulas.TRANSIT_SIGNATURE_MULTIPLIER)
                                + " (también las emisiones)."),
                        rule("Firma del grupo (detección y control de zona)", "firma × naves^"
                                + num(IntelFormulas.GROUP_EXPONENT), "Cada vez que se dobla el número de naves, ×"
                                + num(Math.round(Math.pow(2, IntelFormulas.GROUP_EXPONENT) * 100) / 100.0)
                                + ". No depende del tamaño de las naves: 10 cazas ligeros, "
                                + num(Math.round(120 * IntelFormulas.groupFactor(10))) + ".")),
                null);
    }
}
