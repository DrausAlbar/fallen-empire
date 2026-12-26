package com.microgames.fallenempire.victory;

import static com.microgames.fallenempire.battle.core.doc.DocText.rule;
import static com.microgames.fallenempire.battle.core.doc.DocText.section;

import java.util.List;

import com.microgames.fallenempire.battle.core.doc.DocSection;
import com.microgames.fallenempire.victory.rules.ControlRules;

/** Ficha de la pestaña Mecánicas (modo colonias): poder político y control de sistemas y sectores (paso 9.2). */
public final class ControlDoc {

    private ControlDoc() {
    }

    public static DocSection doc() {
        return section("col-control", "fa-landmark-flag", "Poder político y control",
                "En la etapa de control de cada turno de trabajo se suma el poder político de cada jugador en cada "
                        + "sistema.",
                List.of(
                        rule("Colonia", (long) ControlRules.COLONY_POWER + " + " + ControlRules.POWER_PER_GROUP + " por grupo de población + "
                                + (long) ControlRules.POWER_PER_BUILDING_LEVEL + " por nivel de edificio",
                                "Las subcolonias de las lunas cuentan como colonias."),
                        rule("Base estelar", (long) ControlRules.BASE_POWER_PER_LEVEL + " por nivel", ""),
                        rule("Flotas paradas", (long) ControlRules.POWER_PER_1000_FLEET_VALUE + " por cada 1000 de valor",
                                "Las que están de viaje no cuentan."),
                        rule("Sistema", "de quien tenga más poder", "Con empate, de nadie."),
                        rule("Sector", "de quien tenga más del " + (int) (ControlRules.MAJORITY_SHARE * 100)
                                + " % de su poder", "El núcleo imperial y las zonas de facción no se dominan. Se avisa "
                                + "al ganar y al perder un sector.")),
                List.of());
    }
}