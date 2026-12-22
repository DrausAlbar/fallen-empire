package com.microgames.fallenempire.factions.rules;

import java.util.List;

import com.microgames.fallenempire.game.rules.ModuleRegistry;

/** Registro de comportamientos de facción. */
public final class FactionBehaviors {

    public static final String TRADER = "TRADER";
    public static final String PIRATE = "PIRATE";
    public static final String EXPANSIONIST = "EXPANSIONIST";

    public static final ModuleRegistry<FactionBehavior> REGISTRY = new ModuleRegistry<>(List.of(
            new PlannedFactionBehavior(TRADER, "Comerciante",
                    "Las tres facciones del Imperio: no atacan ni se expanden; comercian en sus zonas y dan "
                            + "beneficios y puntos según la reputación.",
                    "8.1"),
            new PlannedFactionBehavior(PIRATE, "Piratas",
                    "IA que asalta cargueros y colonias débiles en zonas sin patrullar; los imperios inactivos que "
                            + "no vuelven pasan a ser piratas.",
                    "10"),
            new PlannedFactionBehavior(EXPANSIONIST, "Expansionista",
                    "Controla sectores e intenta expandirse.",
                    "18")));

    private FactionBehaviors() {
    }
}