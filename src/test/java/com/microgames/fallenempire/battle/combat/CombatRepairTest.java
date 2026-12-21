package com.microgames.fallenempire.battle.combat;

import static com.microgames.fallenempire.battle.combat.CombatFixtures.catalog;
import static com.microgames.fallenempire.battle.combat.CombatFixtures.knownTo;
import static com.microgames.fallenempire.battle.combat.CombatFixtures.shipClass;
import static com.microgames.fallenempire.battle.combat.CombatFixtures.side;
import static com.microgames.fallenempire.battle.combat.CombatFixtures.slot;
import static com.microgames.fallenempire.battle.combat.CombatFixtures.stack;
import static com.microgames.fallenempire.battle.combat.CombatFixtures.weapon;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.microgames.fallenempire.battle.combat.CombatFixtures.FixedRandom;
import com.microgames.fallenempire.battle.entities.BattleSide;
import com.microgames.fallenempire.battle.entities.BattleStack;
import com.microgames.fallenempire.battle.entities.ShipClass;
import com.microgames.fallenempire.battle.entities.SideRole;
import com.microgames.fallenempire.battle.entities.StackStatus;
import com.microgames.fallenempire.battle.entities.Weapon;
import com.microgames.fallenempire.battle.mechanics.ammo.Ammo;

/** Bahías de servicio: reparan tras el combate al grupo propio más dañado de su zona, en posición. */
class CombatRepairTest {

    private final CombatEngine engine = new CombatEngine();

    private final BattleSide attacker = side(1L, SideRole.ATTACKER);
    private final BattleSide defender = side(2L, SideRole.DEFENDER);

    private final ShipClass support = shipClass(1L, "SUPPORT", 100, 50, 0, 20, 100, 1.0);
    private final ShipClass ship = shipClass(2L, "SHIP", 100, 50, 0, 50, 100, 1.0);
    private final Weapon bay = serviceBay();

    /** 50 de casco y 50 de escudo por bahía; 1 bahía por nave. */
    private static Weapon serviceBay() {
        Weapon w = weapon(9L, "BAY", 0, 0, 0);
        w.setRepairHull(50);
        w.setRepairShield(50);
        return w;
    }

    @Test
    void theMostDamagedByPercentageGoesFirstAndTheRestPassesToTheNext() {
        BattleStack s = stack(10L, attacker, support, 4, 2);   // repara 100 de casco y 100 de escudo
        s.setHullPool(190);                                    // 95 %
        BattleStack big = stack(11L, attacker, ship, 4, 10);
        big.setHullPool(900);                                  // 90 %: le faltan 100
        big.setShieldPool(400);                                // 80 %: le faltan 100 de escudo
        BattleStack small = stack(12L, attacker, ship, 4, 2);
        small.setHullPool(150);                                // 75 %: el más dañado, le faltan 50

        TurnReport r = resolve(List.of(s, big, small, enemyFarAway()));

        assertEquals(200, small.getHullPool(), 1e-9);   // primero el de menor porcentaje, hasta su máximo
        assertEquals(950, big.getHullPool(), 1e-9);     // lo que sobra, al siguiente
        assertEquals(190, s.getHullPool(), 1e-9);       // ya no queda para ella
        assertEquals(500, big.getShieldPool(), 1e-9);   // el escudo, por su propio porcentaje
        assertTrue(r.repairs().stream().anyMatch(x -> x.supportStackId() == 10L && x.targetStackId() == 12L
                && x.hull() == 50 && x.shield() == 0));
        assertTrue(r.repairs().stream().anyMatch(x -> x.targetStackId() == 11L && x.hull() == 50 && x.shield() == 100));
    }

    @Test
    void aFasterBayRepairsSeveralTimesWithoutSpendingAmmo() {
        bay.setCadence(0.5);                                   // 2 veces por turno (tácticas defensivas)
        bay.setMagazineSize(2);
        BattleStack s = stack(10L, attacker, support, 4, 2);   // 2 veces x 100 de casco
        BattleStack hurt = stack(11L, attacker, ship, 4, 10);
        hurt.setHullPool(500);                                 // le faltan 500
        Ammo.setMagazine(s, 2, 2);
        Ammo.setReserve(s, 2, 100);

        resolve(List.of(s, hurt, enemyFarAway()));

        assertEquals(700, hurt.getHullPool(), 1e-9);
        assertEquals(2, Ammo.magazine(s, 2), 1e-9, "las bahías no gastan munición");
        assertEquals(100, Ammo.reserve(s, 2), 1e-9);
    }

    @Test
    void itRepairsItselfButNeverBringsBackLostShips() {
        BattleStack s = stack(10L, attacker, support, 4, 2);
        s.setHullPool(40);                                     // 2 naves con 20 cada una: le faltan 160

        resolve(List.of(s, enemyFarAway()));

        assertEquals(140, s.getHullPool(), 1e-9);   // +100: se repara a sí misma
        assertEquals(2, s.getShipCount());
        s.setHullPool(195);
        s.setSlot1ReadyAtTurn(0);   // la bahía gastó su munición y recarga: se resuelve como si fuera el turno siguiente
        s.setSlot2ReadyAtTurn(0);
        resolve(List.of(s, enemyFarAway()));
        assertEquals(200, s.getHullPool(), 1e-9);   // como mucho el máximo de las naves que quedan
    }

    @Test
    void onlyGroupsInRangeAndOutOfCombatAreServicedAndOnlyByABayThatIsNotTravelling() {
        BattleStack s = stack(10L, attacker, support, 4, 2);
        BattleStack fighting = stack(11L, attacker, ship, 4, 2);
        fighting.setHullPool(100);
        ActiveCombat.mark(fighting, 1);                          // combate activo: no se le repara
        BattleStack elsewhere = stack(12L, attacker, ship, 3, 2);   // a 400 u: fuera del alcance de la bahía (350)
        elsewhere.setHullPool(100);
        BattleStack onMission = stack(13L, attacker, ship, 4, 2);
        onMission.setHullPool(150);
        onMission.setStatus(StackStatus.ON_MISSION);             // en misión, pero a su alcance y sin combate: sí

        resolve(List.of(s, fighting, elsewhere, onMission, enemyFarAway()));
        assertEquals(100, fighting.getHullPool(), 1e-9);
        assertEquals(100, elsewhere.getHullPool(), 1e-9);
        assertEquals(200, onMission.getHullPool(), 1e-9);

        BattleStack moving = stack(20L, attacker, support, 4, 2);
        moving.setStatus(StackStatus.IN_TRANSIT);
        BattleStack damaged = stack(21L, attacker, ship, 4, 2);
        damaged.setHullPool(100);
        TurnReport r = resolve(List.of(moving, damaged, enemyFarAway()));
        assertEquals(100, damaged.getHullPool(), 1e-9);
        assertTrue(r.repairs().isEmpty());
    }

    @Test
    void theServiceBayNeverFires() {
        BattleStack s = stack(10L, attacker, support, 4, 2);
        BattleStack enemy = stack(20L, defender, ship, 4, 2);

        TurnReport r = resolve(List.of(s, enemy));

        assertTrue(r.volleys().isEmpty());
        assertEquals(200, enemy.getHullPool(), 1e-9);
    }

    private BattleStack enemyFarAway() {
        return stack(99L, defender, ship, 8, 1);
    }

    private TurnReport resolve(List<BattleStack> stacks) {
        CombatState st = new CombatState(1, 4, List.of(attacker, defender), stacks, knownTo(stacks),
                new ArrayList<>(), List.of());
        return engine.resolve(st, catalog(List.of(slot(support, 2, bay, 1))), new FixedRandom());
    }
}
