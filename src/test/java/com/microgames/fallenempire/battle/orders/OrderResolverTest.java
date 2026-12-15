package com.microgames.fallenempire.battle.orders;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import com.microgames.fallenempire.battle.entities.BattleOrder;
import com.microgames.fallenempire.battle.entities.BattleSide;
import com.microgames.fallenempire.battle.entities.BattleStack;
import com.microgames.fallenempire.battle.entities.MissionPhase;
import com.microgames.fallenempire.battle.entities.OrderBehavior;
import com.microgames.fallenempire.battle.entities.OrderSource;
import com.microgames.fallenempire.battle.entities.OrderType;
import com.microgames.fallenempire.battle.entities.ShipClass;
import com.microgames.fallenempire.battle.entities.SideRole;
import com.microgames.fallenempire.battle.entities.StackStatus;

class OrderResolverTest {

    private final OrderResolver resolver = new OrderResolver(new OrderValidator());

    private final ShipClass fighter = shipClass(1L, "LIGHT_FIGHTER");
    private final ShipClass cruiser = shipClass(4L, "CRUISER");

    private final OrderType hold = orderType(1L, "HOLD", OrderBehavior.HOLD, 100, 0);
    private final OrderType assault = orderType(2L, "ASSAULT", OrderBehavior.STANDARD, 100, 1);
    private final OrderType fallBack = orderType(3L, "FALL_BACK", OrderBehavior.FALL_BACK, 100, -1);
    private final OrderType reinforce = orderType(4L, "REINFORCE", OrderBehavior.REINFORCE, 100, 0);
    private final OrderType recon = orderType(5L, "RECON", OrderBehavior.STANDARD, 25, 2);
    private final OrderType withdraw = orderType(7L, "RETIRADA", OrderBehavior.WITHDRAW, 100, -1);

    // ---------- Orden pedida ----------

    @Test
    void validRequestedOrderIsUsed() {
        BattleStack s = stack(1L, SideRole.ATTACKER, fighter, 2, 10, StackStatus.IN_POSITION);
        ResolvedOrder r = resolve(s, request(s, assault, 50, null), ctx());
        assertEquals("ASSAULT", r.orderType().getCode());
        assertEquals(50, r.percent());
        assertEquals(OrderSource.PLAYER, r.source());
        assertNull(r.rejected());
    }

    @Test
    void orderOnCooldownDegradesToHold() {
        BattleStack s = stack(1L, SideRole.ATTACKER, fighter, 2, 10, StackStatus.IN_POSITION);
        OrderContext c = ctx(Map.of(1L, Map.of(2L, 9)), Set.of(), 1, List.of(hold));
        ResolvedOrder r = resolve(s, request(s, assault, 100, null), c);
        assertEquals("HOLD", r.orderType().getCode());
        assertEquals(OrderSource.FALLBACK, r.source());
        assertEquals(OrderRejection.ON_COOLDOWN, r.rejected());
    }

    @Test
    void invalidRequestFallsBackToDefaultOrder() {
        BattleStack s = stack(1L, SideRole.ATTACKER, fighter, 2, 10, StackStatus.IN_POSITION);
        s.setDefaultOrder(hold);
        OrderContext c = ctx(Map.of(1L, Map.of(2L, 9)), Set.of(), 1, List.of());
        ResolvedOrder r = resolve(s, request(s, assault, 100, null), c);
        assertEquals("HOLD", r.orderType().getCode());
        assertEquals(OrderSource.FALLBACK, r.source());
    }

    @Test
    void noRequestAndNoDefaultPicksOnlyFromValidRandomPool() {
        // La clase del grupo no puede recibir RECON: el pool válido se queda solo con HOLD.
        recon.getAllowedClasses().add(fighter);
        BattleStack s = stack(1L, SideRole.ATTACKER, cruiser, 2, 10, StackStatus.IN_POSITION);
        OrderContext c = ctx(Map.of(), Set.of(), 1, List.of(hold, recon));
        for (long seed = 0; seed < 20; seed++) {
            ResolvedOrder r = resolver.resolve(s, null, c, new Random(seed));
            assertEquals("HOLD", r.orderType().getCode());
            assertEquals(OrderSource.RANDOM, r.source());
        }
    }

    @Test
    void randomChoiceIsReproducibleWithSameSeed() {
        BattleStack s = stack(1L, SideRole.ATTACKER, fighter, 2, 10, StackStatus.IN_POSITION);
        OrderContext c = ctx(Map.of(), Set.of(), 1, List.of(hold, recon));
        String first = resolver.resolve(s, null, c, new Random(42)).orderType().getCode();
        String second = resolver.resolve(s, null, c, new Random(42)).orderType().getCode();
        assertEquals(first, second);
    }

    @Test
    void emptyPoolEndsInHold() {
        BattleStack s = stack(1L, SideRole.ATTACKER, fighter, 2, 10, StackStatus.IN_POSITION);
        ResolvedOrder r = resolver.resolve(s, null, ctx(Map.of(), Set.of(), 1, List.of()), new Random(1));
        assertEquals("HOLD", r.orderType().getCode());
        assertEquals(OrderSource.DEFAULT, r.source());
    }

    // ---------- Grupos en misión ----------

    @Test
    void busyStackContinuesItsMission() {
        BattleStack s = stack(1L, SideRole.ATTACKER, fighter, 2, 5, StackStatus.ON_MISSION);
        ResolvedOrder r = resolve(s, request(s, assault, 100, null), ctx());
        assertTrue(r.continuesMission());
        assertEquals(OrderRejection.STACK_BUSY, r.rejected());
    }

    @Test
    void busyStackAcceptsOnlyTheWithdrawal() {
        BattleStack s = stack(1L, SideRole.ATTACKER, fighter, 2, 5, StackStatus.IN_TRANSIT);
        s.setMissionPhase(MissionPhase.OUTBOUND);
        s.setOriginZone(2);
        ResolvedOrder r = resolve(s, request(s, withdraw, 100, null), ctx());
        assertEquals("RETIRADA", r.orderType().getCode());
        // el repliegue es solo para grupos en posición
        assertEquals(OrderRejection.STACK_BUSY, resolve(s, request(s, fallBack, 100, null), ctx()).rejected());
    }

    @Test
    void aGroupInPositionHasNothingToWithdrawFrom() {
        BattleStack s = stack(1L, SideRole.ATTACKER, fighter, 2, 5, StackStatus.IN_POSITION);
        ResolvedOrder r = resolve(s, request(s, withdraw, 100, null), ctx());
        assertEquals(OrderRejection.NOTHING_TO_CANCEL, r.rejected());
    }

    @Test
    void aRetreatOrAReturnCannotBeCancelled() {
        BattleStack s = stack(1L, SideRole.ATTACKER, fighter, 2, 5, StackStatus.IN_TRANSIT);
        s.setMissionPhase(MissionPhase.RETURNING);
        s.setOriginZone(1);
        ResolvedOrder r = resolve(s, request(s, withdraw, 100, null), ctx());
        assertTrue(r.continuesMission());
        assertEquals(OrderRejection.STACK_BUSY, r.rejected());
    }

    @Test
    void fallBackGoesToAChosenZoneBehindTheGroup() {
        BattleStack s = stack(1L, SideRole.ATTACKER, fighter, 3, 10, StackStatus.IN_POSITION);
        BattleOrder far = request(s, fallBack, 50, null);
        far.setTargetZone(0);
        ResolvedOrder r = resolve(s, far, ctx());
        assertEquals("FALL_BACK", r.orderType().getCode());
        assertEquals(0, r.targetZone());

        BattleOrder ahead = request(s, fallBack, 100, null);
        ahead.setTargetZone(4);
        assertEquals(OrderRejection.RETREAT_ZONE_INVALID, resolve(s, ahead, ctx()).rejected());
        BattleOrder same = request(s, fallBack, 100, null);
        same.setTargetZone(3);
        assertEquals(OrderRejection.RETREAT_ZONE_INVALID, resolve(s, same, ctx()).rejected());
    }

    @Test
    void reconGoesOneOrTwoZonesAheadAsChosen() {
        OrderType scouting = orderType(8L, "RECON2", OrderBehavior.STANDARD, 100, 1);
        scouting.setMaxZoneOffset(2);
        BattleStack s = stack(1L, SideRole.ATTACKER, fighter, 3, 10, StackStatus.IN_POSITION);

        for (int zone : new int[] { 4, 5 }) {
            BattleOrder order = request(s, scouting, 100, null);   // cualquier porcentaje, hasta el 100 %
            order.setTargetZone(zone);
            ResolvedOrder r = resolve(s, order, ctx());
            assertEquals("RECON2", r.orderType().getCode());
            assertEquals(zone, r.targetZone());
        }
        BattleOrder tooFar = request(s, scouting, 100, null);
        tooFar.setTargetZone(6);
        assertEquals(OrderRejection.INVALID_DESTINATION, resolve(s, tooFar, ctx()).rejected());
        BattleOrder behind = request(s, scouting, 100, null);
        behind.setTargetZone(2);
        assertEquals(OrderRejection.INVALID_DESTINATION, resolve(s, behind, ctx()).rejected());
    }

    @Test
    void aGroupInItsOwnReserveCannotFallBack() {
        BattleStack attacker = stack(1L, SideRole.ATTACKER, fighter, 0, 10, StackStatus.IN_POSITION);
        assertEquals(OrderRejection.RETREAT_ZONE_INVALID,
                resolve(attacker, request(attacker, fallBack, 100, null), ctx()).rejected());
        BattleStack defender = stack(2L, SideRole.DEFENDER, fighter, 8, 10, StackStatus.IN_POSITION);
        assertEquals(OrderRejection.RETREAT_ZONE_INVALID,
                resolve(defender, request(defender, fallBack, 100, null), ctx()).rejected());
    }

    // ---------- Validaciones concretas ----------

    @Test
    void classNotAllowedIsRejected() {
        recon.getAllowedClasses().add(fighter);
        BattleStack s = stack(1L, SideRole.ATTACKER, cruiser, 2, 10, StackStatus.IN_POSITION);
        ResolvedOrder r = resolve(s, request(s, recon, 25, null), ctx());
        assertEquals(OrderRejection.CLASS_NOT_ALLOWED, r.rejected());
    }

    @Test
    void percentAboveOrderMaximumIsRejected() {
        BattleStack s = stack(1L, SideRole.ATTACKER, fighter, 2, 10, StackStatus.IN_POSITION);
        ResolvedOrder r = resolve(s, request(s, recon, 50, null), ctx());   // RECON admite como máximo 25
        assertEquals(OrderRejection.PERCENT_INVALID, r.rejected());
    }

    @Test
    void singleShipCanStillExecuteTheMinimumPercent() {
        BattleStack s = stack(1L, SideRole.ATTACKER, fighter, 2, 1, StackStatus.IN_POSITION);
        ResolvedOrder r = resolve(s, request(s, recon, 25, null), ctx());
        assertEquals("RECON", r.orderType().getCode());
    }

    @Test
    void destinationOutsideTheFieldIsRejectedForTheDefender() {
        // El defensor avanza hacia índices menores: desde la zona 0 no hay "siguiente".
        BattleStack s = stack(1L, SideRole.DEFENDER, fighter, 0, 10, StackStatus.IN_POSITION);
        ResolvedOrder r = resolve(s, request(s, assault, 100, null), ctx());
        assertEquals(OrderRejection.INVALID_DESTINATION, r.rejected());
    }

    @Test
    void splittingIsRejectedWhenTheSideIsAtTheGroupLimit() {
        BattleStack s = stack(1L, SideRole.ATTACKER, fighter, 2, 10, StackStatus.IN_POSITION);
        OrderContext full = ctx(Map.of(), Set.of(), 30, List.of(hold));
        assertEquals(OrderRejection.GROUP_LIMIT, resolve(s, request(s, assault, 50, null), full).rejected());
        assertEquals("ASSAULT", resolve(s, request(s, assault, 100, null), full).orderType().getCode());
    }

    // ---------- Reforzar ----------

    @Test
    void reinforceNeedsSameClassSameZoneAndFreeTarget() {
        BattleStack a = stack(1L, SideRole.ATTACKER, fighter, 2, 3, StackStatus.IN_POSITION);
        BattleStack b = stack(2L, SideRole.ATTACKER, fighter, 2, 5, StackStatus.IN_POSITION);
        assertEquals("REINFORCE", resolve(a, request(a, reinforce, 100, b), ctx()).orderType().getCode());

        BattleStack otherZone = stack(3L, SideRole.ATTACKER, fighter, 3, 5, StackStatus.IN_POSITION);
        assertEquals(OrderRejection.TARGET_INVALID, resolve(a, request(a, reinforce, 100, otherZone), ctx()).rejected());

        BattleStack otherClass = stack(4L, SideRole.ATTACKER, cruiser, 2, 5, StackStatus.IN_POSITION);
        assertEquals(OrderRejection.TARGET_INVALID, resolve(a, request(a, reinforce, 100, otherClass), ctx()).rejected());

        BattleStack busy = stack(5L, SideRole.ATTACKER, fighter, 2, 5, StackStatus.ON_MISSION);
        assertEquals(OrderRejection.TARGET_INVALID, resolve(a, request(a, reinforce, 100, busy), ctx()).rejected());

        OrderContext bReinforcing = ctx(Map.of(), Set.of(2L), 2, List.of(hold));
        assertEquals(OrderRejection.TARGET_INVALID, resolve(a, request(a, reinforce, 100, b), bReinforcing).rejected());
    }

    @Test
    void reinforceNeedsATargetWithoutOrdersOtherThanHold() {
        BattleStack a = stack(1L, SideRole.ATTACKER, fighter, 2, 5, StackStatus.IN_POSITION);
        BattleStack b = stack(2L, SideRole.ATTACKER, fighter, 2, 5, StackStatus.IN_POSITION);
        OrderContext bAdvancing = new OrderContext(5, Map.of(), Set.of(), 2, hold, List.of(hold), Map.of(),
                Set.of(2L), Set.of());
        assertEquals(OrderRejection.TARGET_INVALID, resolve(a, request(a, reinforce, 100, b), bAdvancing).rejected());
    }

    @Test
    void aGroupReceivingReinforcementsCanOnlyHold() {
        BattleStack b = stack(2L, SideRole.ATTACKER, fighter, 2, 5, StackStatus.IN_POSITION);
        OrderContext bReinforced = new OrderContext(5, Map.of(), Set.of(1L), 2, hold, List.of(hold), Map.of(),
                Set.of(1L), Set.of(2L));
        ResolvedOrder advance = resolve(b, request(b, assault, 100, null), bReinforced);
        assertEquals(OrderRejection.RECEIVING_REINFORCEMENT, advance.rejected());
        assertEquals("HOLD", advance.orderType().getCode());
        assertEquals("HOLD", resolve(b, request(b, hold, 100, null), bReinforced).orderType().getCode());

        // tampoco puede replegarse ni reforzar a otro grupo: queda ocupado hasta la fusión
        assertEquals(OrderRejection.RECEIVING_REINFORCEMENT,
                resolve(b, request(b, fallBack, 100, null), bReinforced).rejected());
        BattleStack c = stack(3L, SideRole.ATTACKER, fighter, 2, 5, StackStatus.IN_POSITION);
        assertEquals(OrderRejection.RECEIVING_REINFORCEMENT,
                resolve(b, request(b, reinforce, 100, c), bReinforced).rejected());
    }

    @Test
    void reinforceWithoutTargetDegradesToHold() {
        BattleStack a = stack(1L, SideRole.ATTACKER, fighter, 2, 3, StackStatus.IN_POSITION);
        ResolvedOrder r = resolve(a, request(a, reinforce, 100, null), ctx());
        assertEquals("HOLD", r.orderType().getCode());
        assertEquals(OrderSource.FALLBACK, r.source());
    }

    @Test
    void strikeNeedsALocatedLiveEnemyTarget() {
        OrderType strike = orderType(6L, "INCURSION", OrderBehavior.STRIKE, 100, 1);
        BattleStack a = stack(1L, SideRole.ATTACKER, fighter, 7, 4, StackStatus.IN_POSITION);   // 7 + 1 = 9: fuera del eje
        BattleStack prize = stack(9L, SideRole.DEFENDER, cruiser, 8, 1, StackStatus.IN_POSITION);
        OrderContext located = new OrderContext(5, Map.of(), Set.of(), 2, hold, List.of(hold), Map.of(9L, 1));

        // el destino es la zona del objetivo, no el desplazamiento de la orden
        ResolvedOrder ok = resolve(a, request(a, strike, 100, prize), located);
        assertEquals("INCURSION", ok.orderType().getCode());
        assertEquals(prize, ok.targetStack());

        // sin la posición fijada (nivel 0), sin objetivo, propio o destruido: no vale
        assertEquals(OrderRejection.STRIKE_TARGET_INVALID, resolve(a, request(a, strike, 100, prize), ctx()).rejected());
        assertEquals(OrderRejection.STRIKE_TARGET_INVALID, resolve(a, request(a, strike, 100, null), located).rejected());
        BattleStack own = stack(9L, SideRole.ATTACKER, cruiser, 6, 1, StackStatus.IN_POSITION);
        assertEquals(OrderRejection.STRIKE_TARGET_INVALID, resolve(a, request(a, strike, 100, own), located).rejected());
        prize.setShipCount(0);
        assertEquals(OrderRejection.STRIKE_TARGET_INVALID, resolve(a, request(a, strike, 100, prize), located).rejected());
    }

    // ---------- Ayudas ----------

    private ResolvedOrder resolve(BattleStack s, BattleOrder requested, OrderContext c) {
        return resolver.resolve(s, requested, c, new Random(7));
    }

    private OrderContext ctx() {
        return ctx(Map.of(), Set.of(), 2, List.of(hold));
    }

    private OrderContext ctx(Map<Long, Map<Long, Integer>> cooldowns, Set<Long> reinforcing, int groups,
                             List<OrderType> pool) {
        return new OrderContext(5, cooldowns, reinforcing, groups, hold, pool, Map.of());
    }

    private static BattleOrder request(BattleStack s, OrderType type, int percent, BattleStack target) {
        BattleOrder o = new BattleOrder();
        o.setStack(s);
        o.setOrderType(type);
        o.setCommitmentPercent(percent);
        o.setTargetStack(target);
        o.setOrderSource(OrderSource.PLAYER);
        return o;
    }

    private static BattleStack stack(long id, SideRole role, ShipClass cls, int zone, int ships, StackStatus status) {
        BattleSide side = new BattleSide();
        ReflectionTestUtils.setField(side, "id", role == SideRole.ATTACKER ? 100L : 200L);
        side.setSideRole(role);

        BattleStack s = new BattleStack();
        ReflectionTestUtils.setField(s, "id", id);
        s.setSide(side);
        s.setShipClass(cls);
        s.setZoneIndex(zone);
        s.setShipCount(ships);
        s.setStatus(status);
        return s;
    }

    private static ShipClass shipClass(long id, String code) {
        ShipClass c = new ShipClass();
        ReflectionTestUtils.setField(c, "id", id);
        c.setCode(code);
        return c;
    }

    private static OrderType orderType(long id, String code, OrderBehavior behavior, int maxPercent, int offset) {
        OrderType t = new OrderType();
        ReflectionTestUtils.setField(t, "id", id);
        t.setCode(code);
        t.setBehavior(behavior);
        t.setCommitmentPercent(maxPercent);
        t.setZoneOffset(offset);
        t.setInRandomPool(behavior == OrderBehavior.HOLD || "RECON".equals(code));
        return t;
    }
}