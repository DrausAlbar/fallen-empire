package com.microgames.fallenempire.battle.mechanics.engagement;

import com.microgames.fallenempire.battle.entities.BattleStack;
import com.microgames.fallenempire.battle.entities.ShipClass;
import com.microgames.fallenempire.battle.combat.CombatCatalog;
import com.microgames.fallenempire.battle.combat.IntelLevel;

/**
 * Lo que la computadora de tiro cree del blanco para valorarlo: su escudo y su blindaje y la vida que le queda. Solo
 * usa lo que la inteligencia deja saber: hasta Escaneando no sabe qué clase es y estima con la nave media de su tamaño
 * (CombatCatalog.sizeProfile); hasta Evaluando no ve su casco ni su escudo y supone las naves enteras.
 *
 * @param shieldPerShip escudo que cree que le queda a cada nave
 * @param maxShield     escudo máximo por nave
 * @param hardness      dureza del escudo
 * @param armor         blindaje
 * @param lifeLeft      casco + escudo que cree que le quedan al grupo: más daño que esto no sirve de nada
 */
public record TargetEstimate(double shieldPerShip, double maxShield, double hardness, double armor, double lifeLeft) {

    /** Estimación del blanco con la inteligencia que se tiene sobre él. */
    public static TargetEstimate of(BattleStack t, double intel, CombatCatalog cat) {
        int ships = Math.max(1, t.getShipCount());
        ShipClass c = t.getShipClass();
        boolean classKnown = intel >= IntelLevel.SCANNING.threshold();
        boolean statusKnown = intel >= IntelLevel.EVALUATING.threshold();
        CombatCatalog.SizeProfile p = classKnown ? CombatCatalog.SizeProfile.of(c) : cat.sizeProfile(c);
        double shieldPerShip = statusKnown ? t.getShieldPool() / ships : p.shield();
        double life = statusKnown ? t.getHullPool() + t.getShieldPool() : ships * (p.hull() + p.shield());
        return new TargetEstimate(shieldPerShip, p.shield(), p.hardness(), p.armor(), life);
    }
}
