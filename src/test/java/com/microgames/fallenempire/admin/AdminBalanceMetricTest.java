package com.microgames.fallenempire.admin;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.microgames.fallenempire.battle.entities.ShipClass;
import com.microgames.fallenempire.battle.entities.ShipClassWeapon;
import com.microgames.fallenempire.battle.entities.ShipSize;
import com.microgames.fallenempire.battle.entities.Weapon;

/** Métrica de la tabla de equilibrio: grupos de igual valor, ticks para destruirse y escalas. */
class AdminBalanceMetricTest {

    @Test
    void anEqualValueGroupHoldsAsManyShipsAsTheBudgetAllows() {
        ShipClass fighter = ship(ShipSize.SMALL, 120);
        fighter.setValue(150);
        assertEquals(BalanceFormulas.BALANCE_BUDGET / 150, BalanceFormulas.groupShips(fighter), 1e-9);
    }

    @Test
    void equalValueGroupsTradeLifeForDamage() {
        Weapon cannon = weapon(ShipSize.SMALL, 0);           // sin resolución ni agilidad del blanco: acierta el 95 %
        cannon.setDamage(50);
        cannon.setMagazineSize(1);
        cannon.setCadence(1);
        ShipClass fighter = ship(ShipSize.SMALL, 120);
        fighter.setHull(100);                                // 2 impactos
        fighter.setValue(BalanceFormulas.BALANCE_BUDGET / 10);   // 10 naves por grupo
        ShipClassWeapon slot = new ShipClassWeapon();
        slot.setShipClass(fighter);
        slot.setWeapon(cannon);
        slot.setMounts(1);
        // 10 naves × 1 disparo × 0,95 × 50 de daño útil contra 10 × 100 de vida
        assertEquals(1000 / (10 * 0.95 * 50), BalanceFormulas.equalValueTicks(fighter, List.of(slot), fighter), 1e-9);
    }

    @Test
    void theSignatureAxisIsLogarithmic() {
        assertEquals(0, BalanceFormulas.signatureAxisPercent(100));
        assertEquals(100, BalanceFormulas.signatureAxisPercent(20000));
        assertEquals(43, BalanceFormulas.signatureAxisPercent(1000));
    }

    @Test
    void fasterKillsAreHotter() {
        assertEquals(100, BalanceFormulas.killHeat(1));
        assertEquals(0, BalanceFormulas.killHeat(1000));
        assertEquals(0, BalanceFormulas.killHeat(-1));
        assertTrue(BalanceFormulas.killHeat(10) > BalanceFormulas.killHeat(100));
    }

    private static ShipClass ship(ShipSize size, int signature) {
        ShipClass c = new ShipClass();
        c.setSize(size);
        c.setSignature(signature);
        c.setSpeed(0);   // sin agilidad: solo cuenta la firma
        return c;
    }

    private static Weapon weapon(ShipSize preferred, double resolution) {
        Weapon w = new Weapon();
        w.setPreferredSize(preferred);
        w.setResolution(resolution);
        w.setProjectileSpeed(10);
        w.setTrackingSpeed(10);
        w.setRangeUnits(650);
        return w;
    }
}
