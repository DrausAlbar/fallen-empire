package com.microgames.fallenempire.battle.combat;

import static com.microgames.fallenempire.battle.combat.CombatFixtures.catalog;
import static com.microgames.fallenempire.battle.combat.CombatFixtures.shipClass;
import static com.microgames.fallenempire.battle.combat.CombatFixtures.side;
import static com.microgames.fallenempire.battle.combat.CombatFixtures.slot;
import static com.microgames.fallenempire.battle.combat.CombatFixtures.stack;
import static com.microgames.fallenempire.battle.combat.CombatFixtures.weapon;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.microgames.fallenempire.battle.entities.BattleSide;
import com.microgames.fallenempire.battle.entities.BattleStack;
import com.microgames.fallenempire.battle.entities.ShipClass;
import com.microgames.fallenempire.battle.entities.ShipSize;
import com.microgames.fallenempire.battle.entities.SideRole;
import com.microgames.fallenempire.battle.entities.Weapon;
import com.microgames.fallenempire.battle.mechanics.engagement.TargetEstimate;

/** Lo que la computadora de tiro cree del blanco según la inteligencia que tiene sobre él. */
class TargetEstimateTest {

    private final BattleSide defender = side(2L, SideRole.DEFENDER);
    private final ShipClass support = medium(1L, "SUPPORT", 1000, 400, 60, 10);
    private final ShipClass cruiser = medium(2L, "CRUISER", 600, 200, 20, 30);
    private final Weapon gun = weapon(9L, "GUN", 10, 10, 1);
    private final CombatCatalog cat = catalog(List.of(slot(support, 1, gun, 1), slot(cruiser, 1, gun, 1)));

    private static ShipClass medium(long id, String code, int hull, int shield, double hardness, int armor) {
        ShipClass c = shipClass(id, code, hull, shield, armor, 100, 100, 1.0);
        c.setShieldHardness(hardness);
        c.setSize(ShipSize.MEDIUM);
        return c;
    }

    @Test
    void withoutKnowingTheClassItAssumesTheAverageShipOfItsSize() {
        BattleStack s = stack(10L, defender, support, 4, 2);
        TargetEstimate e = TargetEstimate.of(s, 60, cat);              // Analizando: tamaño, no clase
        assertEquals(300, e.maxShield(), 1e-9);                        // media de 400 y 200
        assertEquals(40, e.hardness(), 1e-9);
        assertEquals(20, e.armor(), 1e-9);
        assertEquals(2 * (800 + 300), e.lifeLeft(), 1e-9, "supone las naves enteras");
    }

    @Test
    void knowingTheClassAndThenItsStatusSharpensTheEstimate() {
        BattleStack s = stack(10L, defender, support, 4, 2);
        s.setHullPool(500);
        s.setShieldPool(100);
        TargetEstimate scanned = TargetEstimate.of(s, 80, cat);        // Escaneando: su clase
        assertEquals(400, scanned.maxShield(), 1e-9);
        assertEquals(2 * 1400, scanned.lifeLeft(), 1e-9, "aún no ve su casco ni su escudo");
        TargetEstimate evaluated = TargetEstimate.of(s, 90, cat);      // Evaluando: casco y escudo
        assertEquals(50, evaluated.shieldPerShip(), 1e-9);
        assertEquals(600, evaluated.lifeLeft(), 1e-9);
    }

    @Test
    void aOneShipGroupIsWorthNoMoreThanTheLifeItHasLeft() {
        TargetEstimate lone = TargetEstimate.of(stack(11L, defender, cruiser, 4, 1), 95, cat);
        assertEquals(800, lone.lifeLeft(), 1e-9);   // el daño esperado de más no cuenta al valorarlo
    }
}
