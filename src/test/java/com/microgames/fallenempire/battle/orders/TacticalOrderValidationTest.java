package com.microgames.fallenempire.battle.orders;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import com.microgames.fallenempire.battle.entities.BattleOrder;
import com.microgames.fallenempire.battle.entities.BattleSide;
import com.microgames.fallenempire.battle.entities.BattleStack;
import com.microgames.fallenempire.battle.entities.OrderBehavior;
import com.microgames.fallenempire.battle.entities.OrderType;
import com.microgames.fallenempire.battle.entities.ShipClass;
import com.microgames.fallenempire.battle.entities.SideRole;
import com.microgames.fallenempire.battle.entities.StackStatus;
import com.microgames.fallenempire.battle.maneuvers.StackManeuvers;

/** Validación de las órdenes tácticas: artillería, puntos de mando, grupo entero y transferencia de energía. */
class TacticalOrderValidationTest {

    private final OrderValidator validator = new OrderValidator();

    private final BattleSide side = side();
    private final ShipClass cruiser = shipClass(4L, "CRUISER", 700);
    private final ShipClass capital = shipClass(6L, "CAPITAL", 2500);

    private final OrderType hold = orderType(1L, "HOLD", OrderBehavior.HOLD, 0);
    private final OrderType advance = orderType(2L, "ADVANCE", OrderBehavior.STANDARD, 0);
    private final OrderType withdraw = orderType(3L, "WITHDRAW", OrderBehavior.WITHDRAW, 0);
    private final OrderType barrage = orderType(4L, "BARRAGE", OrderBehavior.BARRAGE, 0);
    private final OrderType attackOrder = orderType(5L, "ATTACK_ORDER", OrderBehavior.EFFECT, 2);
    private final OrderType transfer = orderType(6L, "ENERGY_TRANSFER", OrderBehavior.ENERGY_TRANSFER, 0);

    {
        advance.setZoneOffset(1);
    }

    @Test
    void aPendingBarrageOnlyAllowsHoldOrWithdraw() {
        BattleStack s = stack(1L, cruiser, 3, 10);
        s.setBarrageTurn(7);
        assertEquals(Optional.of(OrderRejection.BARRAGE_PENDING), validator.validate(s, advance, 100, null, ctx()));
        assertEquals(Optional.empty(), validator.validate(s, withdraw, 100, null, ctx()));
        assertEquals(Optional.empty(), validator.validate(s, hold, 100, null, ctx()));

        s.setBarrageTurn(4);   // ya disparó (turno 4 < turno actual 5): vuelve a ser un grupo normal
        assertEquals(Optional.of(OrderRejection.NOTHING_TO_CANCEL), validator.validate(s, withdraw, 100, null, ctx()));
        assertTrue(validator.validate(s, advance, 100, null, ctx()).isEmpty());
    }

    @Test
    void aGroupRunningAnEffectCanOnlyCancelItAndCannotBeReinforced() {
        OrderType reinforce = orderType(7L, "REINFORCE", OrderBehavior.REINFORCE, 0);
        BattleStack s = stack(1L, cruiser, 3, 10);
        s.setEffectUntilTurn(6);   // su efecto dura hasta el turno 6; el actual es el 5
        assertEquals(Optional.of(OrderRejection.EFFECT_ACTIVE), validator.validate(s, advance, 100, null, ctx()));
        assertEquals(Optional.of(OrderRejection.EFFECT_ACTIVE), validator.validate(s, barrage, 100, null, ctx()));
        assertEquals(Optional.empty(), validator.validate(s, hold, 100, null, ctx()));
        assertEquals(Optional.empty(), validator.validate(s, withdraw, 100, null, ctx()));   // la cancela

        BattleStack other = stack(2L, cruiser, 3, 5);
        assertEquals(Optional.of(OrderRejection.TARGET_INVALID), validator.validate(other, reinforce, 100, s, ctx()));

        s.setEffectUntilTurn(4);   // ya terminó
        assertTrue(validator.validate(s, advance, 100, null, ctx()).isEmpty());
        assertEquals(Optional.empty(), validator.validate(other, reinforce, 100, s, ctx()));
    }

    @Test
    void tacticalOrdersUseTheWholeGroupAndCostCommandPoints() {
        BattleStack s = stack(1L, cruiser, 3, 10);
        assertEquals(Optional.of(OrderRejection.PERCENT_INVALID), validator.validate(s, barrage, 50, null, ctx()));
        assertEquals(Optional.empty(), validator.validate(s, barrage, 100, null, ctx()));

        BattleStack c = stack(2L, capital, 3, 1);
        side.setCommandPoints(1);
        assertEquals(Optional.of(OrderRejection.NOT_ENOUGH_COMMAND),
                validator.validate(c, attackOrder, 100, null, ctx()));
        side.setCommandPoints(2);
        assertEquals(Optional.empty(), validator.validate(c, attackOrder, 100, null, ctx()));
    }

    @Test
    void energyGoesToAnotherOwnGroupInRange() {
        side.setCommandPoints(0);                        // ya no cuesta puntos de mando
        BattleStack c = stack(2L, capital, 3, 1);
        BattleStack near = stack(3L, cruiser, 3, 2);
        BattleStack far = stack(4L, cruiser, 5, 2);
        assertEquals(Optional.empty(), validator.validate(c, transfer, 100, near, ctx()));
        assertEquals(Optional.of(OrderRejection.TRANSFER_TARGET_INVALID),
                validator.validate(c, transfer, 100, far, ctx()));
        assertEquals(Optional.of(OrderRejection.TRANSFER_TARGET_INVALID),
                validator.validate(c, transfer, 100, c, ctx()));
    }

    @Test
    void energyGoesToAnyOwnGroupWithinOneZoneAndTheReceiverStaysFree() {
        BattleStack giver = stack(2L, capital, 3, 1);
        BattleStack target = stack(3L, cruiser, 3, 2);
        // Aunque el receptor ya tenga otra orden este turno, puede recibir energía.
        OrderContext busy = new OrderContext(5, Map.of(), Set.of(), 2, hold, List.of(hold), Map.of(),
                Set.of(3L), Set.of());
        assertEquals(Optional.empty(), validator.validate(giver, transfer, 100, target, busy));
        // A 1 zona, sí; a 2, no.
        target.setZoneIndex(4);
        assertEquals(Optional.empty(), validator.validate(giver, transfer, 100, target, ctx()));
        target.setZoneIndex(5);
        assertEquals(Optional.of(OrderRejection.TRANSFER_TARGET_INVALID),
                validator.validate(giver, transfer, 100, target, ctx()));
        // No a un grupo que se está uniendo a otro.
        target.setZoneIndex(3);
        OrderContext reinforcing = new OrderContext(5, Map.of(), Set.of(3L), 2, hold, List.of(hold), Map.of());
        assertEquals(Optional.of(OrderRejection.TRANSFER_TARGET_INVALID),
                validator.validate(giver, transfer, 100, target, reinforcing));
        // El receptor no queda ocupado.
        BattleOrder given = new BattleOrder();
        given.setStack(giver);
        given.setOrderType(transfer);
        given.setTargetStack(target);
        assertTrue(OrderContext.reinforced(List.of(given)).isEmpty());
    }

    @Test
    void theTransferGivesUpToAQuarterAndNeverMoreThanTheTargetMisses() {
        BattleStack c = stack(2L, capital, 3, 1);       // escudo máximo 2500: ofrece 625
        c.setShieldPool(2500);
        BattleStack hurt = stack(3L, cruiser, 3, 2);     // máximo 1400
        hurt.setShieldPool(0);
        assertEquals(625, StackManeuvers.energyTransferAmount(c, hurt), 1e-9);

        hurt.setShieldPool(1300);                        // le faltan 100: el resto se queda en quien la da
        assertEquals(100, StackManeuvers.energyTransferAmount(c, hurt), 1e-9);

        c.setShieldPool(60);                             // no da más del escudo que le queda
        hurt.setShieldPool(0);
        assertEquals(60, StackManeuvers.energyTransferAmount(c, hurt), 1e-9);
    }

    // ---------- Ayudas ----------

    private OrderContext ctx() {
        return new OrderContext(5, Map.of(), Set.of(), 2, hold, List.of(hold), Map.of());
    }

    private static BattleSide side() {
        BattleSide s = new BattleSide();
        ReflectionTestUtils.setField(s, "id", 100L);
        s.setSideRole(SideRole.ATTACKER);
        return s;
    }

    private BattleStack stack(long id, ShipClass cls, int zone, int ships) {
        BattleStack s = new BattleStack();
        ReflectionTestUtils.setField(s, "id", id);
        s.setSide(side);
        s.setShipClass(cls);
        s.setZoneIndex(zone);
        s.setShipCount(ships);
        s.setStatus(StackStatus.IN_POSITION);
        return s;
    }

    private static ShipClass shipClass(long id, String code, int shield) {
        ShipClass c = new ShipClass();
        ReflectionTestUtils.setField(c, "id", id);
        c.setCode(code);
        c.setShield(shield);
        return c;
    }

    private static OrderType orderType(long id, String code, OrderBehavior behavior, int commandPoints) {
        OrderType t = new OrderType();
        ReflectionTestUtils.setField(t, "id", id);
        t.setCode(code);
        t.setBehavior(behavior);
        t.setCommitmentPercent(100);
        t.setCommandPointCost(commandPoints);
        return t;
    }
}
