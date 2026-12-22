package com.microgames.fallenempire.warfare;

import com.microgames.fallenempire.battle.core.doc.DocSection;
import com.microgames.fallenempire.game.rules.ModuleRegistryDoc;
import com.microgames.fallenempire.warfare.rules.ProtectionPolicies;

/** Ficha de la pestaña Mecánicas (modo colonias): la protección de las colonias. */
public final class ProtectionDoc {

    private ProtectionDoc() {
    }

    public static DocSection doc() {
        return ModuleRegistryDoc.section("col-proteccion", "fa-shield-halved", "Protección de colonias",
                "La partida elige su protección al crearse. Decide por los efectos de cada objetivo de asedio: un "
                        + "objetivo nuevo queda cubierto sin tocar las protecciones.",
                ProtectionPolicies.REGISTRY);
    }
}