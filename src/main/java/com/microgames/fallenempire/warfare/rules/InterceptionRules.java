package com.microgames.fallenempire.warfare.rules;

import com.microgames.fallenempire.fleet.rules.FleetStance;

/**
 * Intercepciones (docs/plan-colonias.md 7.3): una flota que solo pasa por un sistema queda detenida en él si hay
 * parada allí una flota hostil, armada, con una postura que intercepta (Combatir con prudencia, Luchar a muerte). Las
 * que se retiran en inferioridad o evitan el combate dejan pasar. Una flota que acaba su viaje en el sistema se para
 * igual y forma el encuentro. Puras.
 */
public final class InterceptionRules {

    private InterceptionRules() {
    }

    /** Si una flota parada detiene a otra que pasa. */
    public static boolean intercepts(long interceptorOwner, FleetStance interceptorStance, boolean interceptorArmed,
                                     long passingOwner) {
        return interceptorArmed && interceptorStance != null && interceptorStance.intercepts()
                && EncounterRules.hostile(interceptorOwner, passingOwner);
    }
}
