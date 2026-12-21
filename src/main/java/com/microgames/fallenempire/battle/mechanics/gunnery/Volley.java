package com.microgames.fallenempire.battle.mechanics.gunnery;

import com.microgames.fallenempire.battle.entities.BattleStack;
import com.microgames.fallenempire.battle.entities.Weapon;

/**
 * Andanada de un arma de un grupo: impactos reales (cada disparo tira su dado), con el daño por impacto ya
 * multiplicado y con su variación. focusHits = impactos de cada nave que hace fuego focalizado (su paquete);
 * spreadHits = impactos del fuego disperso, cada uno contra una nave al azar.
 */
public record Volley(BattleStack shooter, BattleStack target, Weapon weapon, long shots, long intercepted,
                      long flared, int hits, double damagePerHit, double armorFactor, double penetration,
                      int[] focusHits, int spreadHits) {

    public double rawDamage() {
        return hits * damagePerHit;
    }
}
