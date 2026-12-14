package com.microgames.fallenempire.battle.combat;

import static com.microgames.fallenempire.battle.combat.CombatFixtures.catalog;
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
import com.microgames.fallenempire.battle.entities.BattleVisibility;
import com.microgames.fallenempire.battle.entities.MissionPhase;
import com.microgames.fallenempire.battle.entities.OrderType;
import com.microgames.fallenempire.battle.entities.ShipClass;
import com.microgames.fallenempire.battle.entities.SideRole;
import com.microgames.fallenempire.battle.entities.StackStatus;
import com.microgames.fallenempire.battle.entities.Weapon;

/** Misiones encubiertas (reconocimiento): no inician ataques; si las detectan devuelven el fuego y fracasan. */
class CombatCovertTest {

    private final CombatEngine engine = new CombatEngine();

    private final BattleSide attacker = side(1L, SideRole.ATTACKER);
    private final BattleSide defender = side(2L, SideRole.DEFENDER);

    // casco, escudo, blindaje, firma, sensores, adquisición (1,0: fija el blanco en el mismo turno)
    private final ShipClass scout = shipClass(1L, "SCOUT", 20, 0, 0, 10, 20, 1.0);
    private final ShipClass blindShip = shipClass(2L, "BLIND", 100, 0, 0, 50, 0, 1.0);
    private final ShipClass sharpShip = shipClass(3L, "SHARP", 100, 0, 0, 50, 100, 1.0);

    private final Weapon gun = weapon(1L, "GUN", 1, 1, 0);
    private final CombatCatalog cat = catalog(List.of(
            slot(scout, 1, gun, 1), slot(blindShip, 1, gun, 1), slot(sharpShip, 1, gun, 1)));

    @Test
    void anUndetectedCovertGroupDoesNotStartAnAttack() {
        BattleStack recon = covert(stack(10L, attacker, scout, 5, 2));
        BattleStack enemy = stack(20L, defender, blindShip, 5, 1);          // sin sensores: no lo detecta

        CombatState st = state(recon, enemy);
        TurnReport r = engine.resolve(st, cat, new FixedRandom());

        assertTrue(r.volleys().stream().noneMatch(v -> v.shooterStackId() == 10L));
        assertTrue(r.failedMissionStackIds().isEmpty());
        assertEquals(InfoFormulas.INFO_FLOOR, info(st, defender, recon), 1e-9);
    }

    @Test
    void aDetectedCovertGroupReturnsFireAndItsMissionFails() {
        BattleStack recon = covert(stack(10L, attacker, scout, 5, 2));
        BattleStack enemy = stack(20L, defender, sharpShip, 5, 1);

        CombatState st = state(recon, enemy);
        TurnReport r = engine.resolve(st, cat, new FixedRandom());

        // 10 x 0,85 + (100 x 10/100 x 5) x 0,8 de sigilo = 48,5 -> posición fijada
        assertEquals(48.5, info(st, defender, recon), 1e-9);
        assertTrue(r.volleys().stream().anyMatch(v -> v.shooterStackId() == 10L));
        assertEquals(List.of(10L), r.failedMissionStackIds());
    }

    @Test
    void theDetectionFactorSlowsDownTheEnemyInformation() {
        BattleStack recon = covert(stack(10L, attacker, scout, 5, 2));
        recon.getMissionOrder().setDetectionFactor(0.1);                    // 50 x 0,1 = 5 por turno
        BattleStack enemy = stack(20L, defender, sharpShip, 5, 1);

        CombatState st = state(recon, enemy);
        TurnReport r = engine.resolve(st, cat, new FixedRandom());

        assertEquals(13.5, info(st, defender, recon), 1e-9);
        assertTrue(r.failedMissionStackIds().isEmpty());
    }

    @Test
    void aGroupThatIsNotCovertFiresNormally() {
        BattleStack normal = stack(10L, attacker, scout, 5, 2);
        BattleStack enemy = stack(20L, defender, blindShip, 5, 1);

        TurnReport r = engine.resolve(state(normal, enemy), cat, new FixedRandom());

        assertTrue(r.volleys().stream().anyMatch(v -> v.shooterStackId() == 10L));
    }

    // ---------- Ayudas ----------

    /** Estado con la información del defensor sobre el primer grupo ya en el suelo (como tras lanzar la misión). */
    private CombatState state(BattleStack own, BattleStack enemy) {
        BattleVisibility row = new BattleVisibility();
        row.setObserverSide(defender);
        row.setTargetStack(own);
        row.setInfo(InfoFormulas.INFO_FLOOR);
        row.setLastZone(own.getZoneIndex());
        return new CombatState(1, 4, List.of(attacker, defender), List.of(own, enemy),
                new ArrayList<>(List.of(row)), new ArrayList<>(), List.of());
    }

    private static BattleStack covert(BattleStack s) {
        OrderType recon = new OrderType();
        recon.setCode("RECON");
        recon.setCovert(true);
        recon.setDetectionFactor(0.8);
        s.setMissionOrder(recon);
        s.setMissionPhase(MissionPhase.ON_STATION);
        s.setStatus(StackStatus.ON_MISSION);
        return s;
    }

    private static double info(CombatState st, BattleSide observer, BattleStack target) {
        return st.visibilities().stream()
                .filter(v -> v.getObserverSide() == observer && v.getTargetStack() == target)
                .findFirst().orElseThrow().getInfo();
    }
}
