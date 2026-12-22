package com.microgames.fallenempire.warfare.rules;

import java.util.List;

import com.microgames.fallenempire.game.rules.ModuleRegistry;

/** Registro de objetivos de asedio. */
public final class SiegeObjectives {

    public static final String BLOCKADE = "BLOCKADE";
    public static final String RAID = "RAID";
    public static final String CONQUEST = "CONQUEST";

    public static final ModuleRegistry<SiegeObjective> REGISTRY = new ModuleRegistry<>(List.of(
            new PlannedSiegeObjective(BLOCKADE, "Bloquear",
                    "Las flotas en órbita cortan la entrada y salida de mercancías y la logística de la colonia.",
                    new SiegeEffects(true, false, false), "7.5"),
            new PlannedSiegeObjective(RAID, "Saquear",
                    "Se lleva una parte limitada del almacén de la colonia.",
                    new SiegeEffects(true, true, false), "14"),
            new PlannedSiegeObjective(CONQUEST, "Conquistar",
                    "Tras cumplir los objetivos del asedio, la colonia cambia de dueño.",
                    new SiegeEffects(true, false, true), "14")));

    private SiegeObjectives() {
    }
}