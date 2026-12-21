package com.microgames.fallenempire.battle.orders;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import com.microgames.fallenempire.battle.entities.BattleSide;
import com.microgames.fallenempire.battle.entities.BattleStack;
import com.microgames.fallenempire.battle.entities.OrderBehavior;
import com.microgames.fallenempire.battle.entities.OrderType;
import com.microgames.fallenempire.battle.entities.ShipClass;
import com.microgames.fallenempire.battle.entities.SideRole;
import com.microgames.fallenempire.battle.entities.StackStatus;
import com.microgames.fallenempire.battle.missions.bombing.Bombing;

/** Requisitos de la misión de bombardeo en OrderValidator: sigilo, combustible y objetivo. */
class BombingOrderRulesTest {

    private final OrderValidator validator = new OrderValidator();

    private final OrderType hold = orderType(1L, "HOLD", OrderBehavior.HOLD);
    private final OrderType bombing = orderType(31L, Bombing.ORDER_CODE, OrderBehavior.BOMBING);
    private final BattleSide own = side(100L, SideRole.ATTACKER);
    private final BattleSide enemySide = side(200L, SideRole.DEFENDER);

    {
        bombing.setAutoReturn(true);
        bombing.setDurationTurns(Bombing.STRIKE_TICKS);
    }

    @Test
    void itTakesAnEnemyGroupItAnalyses() {
        BattleStack s = stack(1L, own, 3, 100);
        BattleStack target = stack(9L, enemySide, 6, 100);
        assertEquals(Optional.empty(), validator.validate(s, bombing, 100, target, null, ctx(60.0, 0.0)));
        assertEquals(Optional.of(OrderRejection.BOMBING_TARGET_INVALID),
                validator.validate(s, bombing, 100, target, null, ctx(59.0, 0.0)), "por debajo de Analizando");
        assertEquals(Optional.of(OrderRejection.BOMBING_TARGET_INVALID),
                validator.validate(s, bombing, 100, null, null, ctx(60.0, 0.0)), "sin objetivo");
    }

    @Test
    void itCannotTargetItsOwnSideOrADeadGroup() {
        BattleStack s = stack(1L, own, 3, 100);
        BattleStack ally = stack(9L, own, 3, 100);
        assertEquals(Optional.of(OrderRejection.BOMBING_TARGET_INVALID),
                validator.validate(s, bombing, 100, ally, null, ctx(100.0, 0.0)));
        BattleStack dead = stack(9L, enemySide, 6, 100);
        dead.setShipCount(0);
        assertEquals(Optional.of(OrderRejection.BOMBING_TARGET_INVALID),
                validator.validate(s, bombing, 100, dead, null, ctx(100.0, 0.0)));
    }

    @Test
    void itOnlyLeavesUnseenAndWithHalfItsFuel() {
        BattleStack target = stack(9L, enemySide, 6, 100);
        assertEquals(Optional.of(OrderRejection.EXPOSED),
                validator.validate(stack(1L, own, 3, 100), bombing, 100, target, null, ctx(60.0, 20.0)));
        assertEquals(Optional.of(OrderRejection.LOW_FUEL),
                validator.validate(stack(1L, own, 3, 49), bombing, 100, target, null, ctx(60.0, 0.0)));
    }

    // ---------- Ayudas ----------

    /** targetIntel: la nuestra sobre el objetivo (id 9); exposure: la del enemigo sobre el bombardero (id 1). */
    private OrderContext ctx(double targetIntel, double exposure) {
        return new OrderContext(5, Map.of(), Set.of(), 2, hold, List.of(hold), Map.of(9L, targetIntel), Set.of(),
                Set.of(), Map.of(1L, exposure), Set.of());
    }

    private static BattleSide side(long id, SideRole role) {
        BattleSide side = new BattleSide();
        ReflectionTestUtils.setField(side, "id", id);
        side.setSideRole(role);
        return side;
    }

    private static BattleStack stack(long id, BattleSide side, int zone, double fuel) {
        ShipClass c = new ShipClass();
        ReflectionTestUtils.setField(c, "id", 3L);
        c.setCode("HEAVY_FIGHTER");
        BattleStack s = new BattleStack();
        ReflectionTestUtils.setField(s, "id", id);
        s.setSide(side);
        s.setShipClass(c);
        s.setZoneIndex(zone);
        s.setShipCount(6);
        s.setFuel(fuel);
        s.setStatus(StackStatus.IN_POSITION);
        return s;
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
