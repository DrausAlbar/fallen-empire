package com.microgames.fallenempire.warfare;

import static com.microgames.fallenempire.battle.core.doc.DocText.rule;
import static com.microgames.fallenempire.battle.core.doc.DocText.section;

import java.util.List;

import com.microgames.fallenempire.battle.core.doc.DocSection;
import com.microgames.fallenempire.warfare.rules.DefenseRules;

/** Ficha de la pestaña Mecánicas (modo colonias): defensas planetarias y orbitales (paso 7.4). */
public final class DefenseDoc {

    private DefenseDoc() {
    }

    public static DocSection doc() {
        return section("col-defensas", "fa-shield-halved", "Defensas",
                "Las construcciones de tipo Defensa (batería planetaria en distritos naturales, menos en capas de nubes; plataforma orbital "
                        + "en el distrito orbital) ponen unidades de una clase estática del catálogo de naves en los "
                        + "combates de su sistema, del lado del dueño de la colonia.",
                List.of(
                        rule("Unidades", "nivel × unidades por nivel − destruidas", "La clase y las unidades por "
                                + "nivel se eligen en la ficha de la construcción (herramienta, Colonias → Construcciones)."),
                        rule("Encuentros", "cuentan como presencia", "Una flota hostil parada en el sistema de una "
                                + "colonia con defensas armadas abre un encuentro aunque no haya flotas del dueño."),
                        rule("Combate", "como una flota de la colonia", "Disparan y reciben fuego con las fórmulas "
                                + "del combate automático y suman valor en los cálculos de retirada. Nunca se retiran ni "
                                + "interceptan."),
                        rule("Reparación", DefenseRules.REPAIR_UNITS_PER_PULSE + " unidad por turno y edificio",
                                "Solo en turnos sin combate en el sistema. El edificio nunca pierde niveles."),
                        rule("Astilleros", "no construyen clases estáticas", "Las clases de velocidad 0 (las de "
                                + "las defensas) no se encargan en astilleros.")),
                List.of());
    }
}