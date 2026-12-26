package com.microgames.fallenempire.fleet;

import static com.microgames.fallenempire.battle.core.doc.DocText.rule;
import static com.microgames.fallenempire.battle.core.doc.DocText.section;

import java.util.List;

import com.microgames.fallenempire.battle.core.doc.DocSection;
import com.microgames.fallenempire.colony.rules.PopulationRules;
import com.microgames.fallenempire.fleet.rules.ColonizationRules;

/** Ficha de la pestaña Mecánicas (modo colonias): colonización, subcolonias y base estelar (paso 9.1). */
public final class ColonizationDoc {

    private ColonizationDoc() {
    }

    public static DocSection doc() {
        return section("col-colonizacion", "fa-flag", "Colonización",
                "Las colonias nuevas las funda la nave colonia; las lunas y la base estelar, obras del distrito orbital "
                        + "de una colonia.",
                List.of(
                        rule("Colonizar", "flota parada con nave colonia", "Se gasta una nave colonia en un planeta "
                                + "libre de su sistema (no una luna, ni el natal de un sector inicial, ni en el núcleo "
                                + "imperial o las zonas de facción). La colonia nace con su distrito orbital, que es la "
                                + "base del planeta."),
                        rule("Colonos", (long) ColonizationRules.SETTLERS + " en un planeta habitable, "
                                + (long) PopulationRules.MIN_POPULATION + " en los demás", "En un planeta no habitable "
                                + "solo se queda ese mínimo, que vive en su distrito orbital."),
                        rule("Colonia lunar", "obra del distrito orbital, nivel único", "Al terminar funda la "
                                + "subcolonia de la luna libre de ese planeta, que se ve como una sección del planeta. "
                                + "Sin nave colonia."),
                        rule("Base estelar", "obra del distrito orbital, una por sistema", "Al terminar crea la base "
                                + "estelar del sistema, cerca de la estrella, si aún no tiene. Da el poder político del "
                                + "sistema (paso 9.2).")),
                List.of());
    }
}