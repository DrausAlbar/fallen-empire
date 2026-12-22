package com.microgames.fallenempire.warfare.rules;

import java.util.List;

/**
 * Una clase de nave para el combate automático (docs/plan-colonias.md 7.2): sus defensas, su firma y tamaño (SMALL,
 * MEDIUM, LARGE), su evasión, su valor (para las posturas) y sus armas.
 */
public record CombatShip(String code, String name, double hull, double shield, double shieldHardness, double armor,
                         double signature, String size, double evasion, double value, List<CombatGun> guns) {

    public CombatShip {
        guns = List.copyOf(guns);
    }

    /** Si dispara: alguna arma con daño. */
    public boolean armed() {
        return guns.stream().anyMatch(g -> g.damage() > 0 && g.shotsPerTick() > 0);
    }
}
