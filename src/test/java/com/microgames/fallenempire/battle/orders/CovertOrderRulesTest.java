package com.microgames.fallenempire.battle.orders;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import com.microgames.fallenempire.battle.entities.BattleSide;
import com.microgames.fallenempire.battle.entities.BattleStack;
import com.microgames.fallenempire.battle.entities.MissionPhase;
import com.microgames.fallenempire.battle.entities.OrderBehavior;
import com.microgames.fallenempire.battle.entities.OrderType;
import com.microgames.fallenempire.battle.entities.ShipClass;
import com.microgames.fallenempire.battle.entities.SideRole;
import com.microgames.fallenempire.battle.entities.StackStatus;
import com.microgames.fallenempire.battle.maneuvers.StackManeuvers;

/**
 * Misiones encubiertas: no salen con el grupo detectado, el bombardeo espera a sus torpedos, la recarga se pausa
 * durante la misión y la retirada de emergencia se reconoce para penalizar las órdenes.
 */
class CovertOrderRulesTest {

    private final OrderValidator validator = new OrderValidator();

    private final BattleSide side = side();
    private final ShipClass heavyFighter = shipClass(2L);

    private final OrderType hold = orderType(1L, "HOLD", OrderBehavior.HOLD);
    private final OrderType bombard = orderType(11L, "BOMBARD", OrderBehavior.STANDARD);

    {
        bombard.setZoneOffset(1);
        bombard.setCovert(true);
        bombard.setCovertStrike(true);
        bombard.setAutoReturn(true);
    }

    @Test
    void theBombardOnlyLeavesWhileTheGroupIsHidden() {
        BattleStack s = stack(1L, 3);
        assertEquals(Optional.of(OrderRejection.NOT_HIDDEN),
                validator.validate(s, bombard, 100, null, ctx(Map.of(1L, 20.0))));   // solo contacto: ya lo ven
        assertEquals(Optional.of(OrderRejection.NOT_HIDDEN),
                validator.validate(s, bombard, 100, null, ctx(Map.of(1L, 40.0))));
        assertEquals(Optional.empty(), validator.validate(s, bombard, 100, null, ctx(Map.of(1L, 14.0))));   // furtivo
        assertEquals(Optional.empty(), validator.validate(s, bombard, 100, null, ctx(Map.of())));
    }

    @Test
    void aReconIsBlockedOnlyOnceTheEnemyHasTheGroupLocated() {
        OrderType recon = orderType(12L, "RECON", OrderBehavior.STANDARD);
        recon.setZoneOffset(1);
        recon.setCovert(true);
        recon.setAutoReturn(true);
        BattleStack s = stack(1L, 3);
        assertEquals(Optional.empty(), validator.validate(s, recon, 100, null, ctx(Map.of(1L, 20.0))));
        assertEquals(Optional.of(OrderRejection.DETECTED),
                validator.validate(s, recon, 100, null, ctx(Map.of(1L, 30.0))));
    }

    @Test
    void theBombardWaitsForItsTorpedoes() {
        BattleStack s = stack(1L, 3);
        s.setSlot2ReadyAtTurn(7);   // turno actual 5
        assertEquals(Optional.of(OrderRejection.WEAPON_RELOADING),
                validator.validate(s, bombard, 100, null, ctx(Map.of())));
        s.setSlot2ReadyAtTurn(5);
        assertEquals(Optional.empty(), validator.validate(s, bombard, 100, null, ctx(Map.of())));
    }

    @Test
    void weaponReloadsStartWhenTheMissionEnds() {
        BattleStack s = stack(1L, 6);
        s.setMissionOrder(bombard);
        s.setMissionPhase(MissionPhase.ON_STATION);
        // Torpedo (recarga 3) disparado en el turno 8: listo en el 12. Autocañón (recarga 0): listo en el 9.
        s.setSlot2ReadyAtTurn(12);
        s.setSlot1ReadyAtTurn(9);

        StackManeuvers.holdWeaponReloads(s, 9);    // final del turno 8: la misión sigue
        assertEquals(9, s.getSlot1ReadyAtTurn(), "un arma sin recarga no se retrasa");
        s.setMissionPhase(MissionPhase.RETURNING);
        StackManeuvers.holdWeaponReloads(s, 10);
        StackManeuvers.holdWeaponReloads(s, 11);
        // La misión termina al final del turno 11 (libre en el 12): sin pausa ese turno.
        assertEquals(15, s.getSlot2ReadyAtTurn(), "3 turnos de recarga contados desde el 12");

        BattleStack free = stack(2L, 3);
        free.setSlot2ReadyAtTurn(12);
        StackManeuvers.holdWeaponReloads(free, 9);
        assertEquals(12, free.getSlot2ReadyAtTurn(), "fuera de misión la recarga sigue");

        OrderType recon = orderType(12L, "RECON", OrderBehavior.STANDARD);
        recon.setCovert(true);
        recon.setAutoReturn(true);
        BattleStack scout = stack(3L, 8);
        scout.setMissionOrder(recon);
        scout.setMissionPhase(MissionPhase.ON_STATION);
        scout.setSlot2ReadyAtTurn(12);
        StackManeuvers.holdWeaponReloads(scout, 9);
        assertEquals(12, scout.getSlot2ReadyAtTurn(), "en el reconocimiento las armas recargan");
    }

    @Test
    void onlyTheEmergencyWithdrawalCounts() {
        BattleStack s = stack(1L, 4);
        s.setMissionPhase(MissionPhase.RETURNING);
        s.setStatus(StackStatus.IN_TRANSIT);
        assertTrue(StackManeuvers.inEmergencyWithdrawal(s), "retirada: vuelve en tránsito y sin orden");

        s.setStatus(StackStatus.ON_MISSION);
        assertFalse(StackManeuvers.inEmergencyWithdrawal(s), "el repliegue controlado sigue combatiendo");

        s.setStatus(StackStatus.IN_TRANSIT);
        s.setMissionOrder(bombard);
        assertFalse(StackManeuvers.inEmergencyWithdrawal(s), "la vuelta normal de una misión");
    }

    // ---------- Ayudas ----------

    private OrderContext ctx(Map<Long, Double> exposure) {
        return new OrderContext(5, Map.of(), Set.of(), 2, hold, List.of(hold), Map.of(), Set.of(), Set.of(),
                exposure);
    }

    private static BattleSide side() {
        BattleSide s = new BattleSide();
        ReflectionTestUtils.setField(s, "id", 100L);
        s.setSideRole(SideRole.ATTACKER);
        return s;
    }

    private BattleStack stack(long id, int zone) {
        BattleStack s = new BattleStack();
        ReflectionTestUtils.setField(s, "id", id);
        s.setSide(side);
        s.setShipClass(heavyFighter);
        s.setZoneIndex(zone);
        s.setShipCount(6);
        s.setStatus(StackStatus.IN_POSITION);
        return s;
    }

    private static ShipClass shipClass(long id) {
        ShipClass c = new ShipClass();
        ReflectionTestUtils.setField(c, "id", id);
        c.setCode("HEAVY_FIGHTER");
        return c;
    }

    private static OrderType orderType(long id, String code, OrderBehavior behavior) {
        OrderType t = new OrderType();
        ReflectionTestUtils.setField(t, "id", id);
        t.setCode(code);
        t.setBehavior(behavior);
        t.setCommitmentPercent(100);
        return t;
    }
}
