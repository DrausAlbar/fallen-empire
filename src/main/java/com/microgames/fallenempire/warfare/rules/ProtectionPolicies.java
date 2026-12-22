package com.microgames.fallenempire.warfare.rules;

import java.util.List;

import com.microgames.fallenempire.game.rules.ModuleRegistry;
import com.microgames.fallenempire.game.rules.ProtectionMode;

/**
 * Registro de protecciones. Las de novatos, periodos de paz y lucha de facciones llegan en 7.6 y 14: su clase, su
 * valor en {@link ProtectionMode} y una línea aquí.
 */
public final class ProtectionPolicies {

    public static final ModuleRegistry<ProtectionPolicy> REGISTRY = new ModuleRegistry<>(List.of(
            new ImperialProtection(),
            new NoProtection()));

    private ProtectionPolicies() {
    }

    /** La protección de un modo; toda {@link ProtectionMode} tiene la suya (lo comprueban los tests). */
    public static ProtectionPolicy forMode(ProtectionMode mode) {
        return REGISTRY.find(mode.name())
                .orElseThrow(() -> new IllegalStateException("Protección sin pieza: " + mode));
    }
}