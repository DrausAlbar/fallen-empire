package com.microgames.fallenempire.battle.combat;

import static com.microgames.fallenempire.battle.combat.CombatFixtures.catalog;
import static com.microgames.fallenempire.battle.combat.CombatFixtures.heldIntel;
import static com.microgames.fallenempire.battle.combat.CombatFixtures.knownTo;
import static com.microgames.fallenempire.battle.combat.CombatFixtures.shipClass;
import static com.microgames.fallenempire.battle.combat.CombatFixtures.side;
import static com.microgames.fallenempire.battle.combat.CombatFixtures.slot;
import static com.microgames.fallenempire.battle.combat.CombatFixtures.stack;
import static com.microgames.fallenempire.battle.combat.CombatFixtures.weapon;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.microgames.fallenempire.battle.combat.CombatFixtures.FixedRandom;
import com.microgames.fallenempire.battle.entities.BattleActiveModifier;
import com.microgames.fallenempire.battle.entities.BattleSide;
import com.microgames.fallenempire.battle.entities.BattleStack;
import com.microgames.fallenempire.battle.entities.ModifierOperation;
import com.microgames.fallenempire.battle.entities.ModifierSource;
import com.microgames.fallenempire.battle.entities.ModifierStat;
import com.microgames.fallenempire.battle.entities.ShipClass;
import com.microgames.fallenempire.battle.entities.ShipClassWeapon;
import com.microgames.fallenempire.battle.entities.SideRole;
import com.microgames.fallenempire.battle.entities.Weapon;

/** TRACKABILITY (facilidad de fijación): el enemigo fija antes a un grupo expuesto; no cambia la adquisición del propio grupo. */
class CombatExposureTest {

    private final CombatEngine engine = new CombatEngine();

    private final BattleSide attacker = side(1L, SideRole.ATTACKER);
    private final BattleSide defender = side(2L, SideRole.DEFENDER);

    // adquisición 0,4 por turno (x1,25 con información completa: 0,5): sin exposición nadie llega a 1,0
    private final ShipClass ship = shipClass(1L, "SHIP", 100, 50, 10, 50, 1000, 0.4);
    private final Weapon gun = weapon(1L, "GUN", 10, 10, 1);
    private final ShipClassWeapon gunSlot = slot(ship, 1, gun, 2);

    @Test
    void exposureSpeedsUpTheEnemyAcquisitionAgainstThatGroupOnly() {
        BattleStack a = stack(10L, attacker, ship, 3, 5);
        BattleStack d = stack(20L, defender, ship, 4, 5);
        BattleActiveModifier exposed = exposure(defender, d, 2.0);

        CombatState st = new CombatState(1, 4, List.of(attacker, defender), List.of(a, d),
                knownTo(List.of(a, d)), new ArrayList<>(), heldIntel(List.of(attacker, defender), List.of(exposed)));
        engine.resolve(st, catalog(List.of(gunSlot)), new FixedRandom());

        assertEquals(1.0, progress(st, a, d), 1e-9);   // el atacante fija al grupo expuesto el doble de rápido
        assertEquals(0.5, progress(st, d, a), 1e-9);   // el grupo expuesto fija a su ritmo normal
    }

    @Test
    void withoutExposureBothSidesAcquireAtTheirNormalRate() {
        BattleStack a = stack(10L, attacker, ship, 3, 5);
        BattleStack d = stack(20L, defender, ship, 4, 5);

        CombatState st = new CombatState(1, 4, List.of(attacker, defender), List.of(a, d),
                knownTo(List.of(a, d)), new ArrayList<>(), heldIntel(List.of(attacker, defender), List.of()));
        engine.resolve(st, catalog(List.of(gunSlot)), new FixedRandom());

        assertEquals(0.5, progress(st, a, d), 1e-9);
        assertEquals(0.5, progress(st, d, a), 1e-9);
    }

    private static double progress(CombatState st, BattleStack shooter, BattleStack target) {
        return st.acquisitions().stream()
                .filter(x -> x.getAttackerStack() == shooter && x.getTargetStack() == target)
                .findFirst().orElseThrow().getProgress();
    }

    private static BattleActiveModifier exposure(BattleSide side, BattleStack stack, double amount) {
        BattleActiveModifier m = new BattleActiveModifier();
        m.setSide(side);
        m.setStack(stack);
        m.setModifierSource(ModifierSource.ORDER);
        m.setSourceCode("TEST");
        m.setStat(ModifierStat.TRACKABILITY);
        m.setOperation(ModifierOperation.MULTIPLY);
        m.setAmount(amount);
        m.setExpiresAtTurn(99);
        return m;
    }
}
