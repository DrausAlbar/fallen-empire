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
import com.microgames.fallenempire.battle.maneuvers.Reconnaissance;
import com.microgames.fallenempire.battle.rules.BattleRules;

/** Requisitos y alcance de la misión de reconocimiento en OrderValidator. */
class ReconnaissanceOrderRulesTest {

    private final OrderValidator validator = new OrderValidator();

    private final OrderType hold = orderType(1L, "HOLD", OrderBehavior.HOLD);
    private final OrderType recon = orderType(30L, Reconnaissance.ORDER_CODE, OrderBehavior.RECONNAISSANCE);

    {
        recon.setZoneOffset(0);
        recon.setMaxZoneOffset(BattleRules.LAST_ZONE);
        recon.setAutoReturn(true);
        recon.setDurationTurns(Reconnaissance.STATION_TICKS);
    }

    @Test
    void itOnlyLeavesWhileTheEnemyDoesNotSeeIt() {
        BattleStack s = stack(3, 100);
        assertEquals(Optional.empty(), validator.validate(s, recon, 100, null, 4, ctx(Map.of(1L, 19.0), Set.of())));
        assertEquals(Optional.of(OrderRejection.EXPOSED),
                validator.validate(s, recon, 100, null, 4, ctx(Map.of(1L, 20.0), Set.of())));
    }

    @Test
    void itNeedsHalfItsFuel() {
        assertEquals(Optional.of(OrderRejection.LOW_FUEL),
                validator.validate(stack(3, 49), recon, 100, null, 4, ctx(Map.of(), Set.of())));
        assertEquals(Optional.empty(), validator.validate(stack(3, 50), recon, 100, null, 4, ctx(Map.of(), Set.of())));
    }

    @Test
    void itGoesNoFurtherThanTheFirstContact() {
        BattleStack s = stack(3, 100);
        OrderContext ctx = ctx(Map.of(), Set.of(5, 7));
        assertEquals(Optional.empty(), validator.validate(s, recon, 100, null, 3, ctx), "su propia zona");
        assertEquals(Optional.empty(), validator.validate(s, recon, 100, null, 5, ctx), "la del contacto");
        assertEquals(Optional.of(OrderRejection.BEYOND_CONTACT), validator.validate(s, recon, 100, null, 6, ctx));
        assertEquals(List.of(3, 4, 5), OrderValidator.destinations(s, recon, ctx));
    }

    @Test
    void onlyAGroupWaitingForOrdersCanTakeIt() {
        BattleStack s = stack(3, 100);
        s.setStatus(StackStatus.ON_MISSION);
        assertEquals(Optional.of(OrderRejection.STACK_BUSY),
                validator.validate(s, recon, 100, null, 4, ctx(Map.of(), Set.of())));
        s.setStatus(StackStatus.IN_POSITION);
        s.setEffectUntilTurn(9);   // orden con efecto en curso (turno actual 5)
        assertEquals(Optional.of(OrderRejection.EFFECT_ACTIVE),
                validator.validate(s, recon, 100, null, 4, ctx(Map.of(), Set.of())));
    }

    // ---------- Ayudas ----------

    private OrderContext ctx(Map<Long, Double> exposure, Set<Integer> knownZones) {
        return new OrderContext(5, Map.of(), Set.of(), 2, hold, List.of(hold), Map.of(), Set.of(), Set.of(),
                exposure, knownZones);
    }

    private static BattleStack stack(int zone, double fuel) {
        BattleSide side = new BattleSide();
        ReflectionTestUtils.setField(side, "id", 100L);
        side.setSideRole(SideRole.ATTACKER);
        ShipClass c = new ShipClass();
        ReflectionTestUtils.setField(c, "id", 2L);
        c.setCode("LIGHT_FIGHTER");
        BattleStack s = new BattleStack();
        ReflectionTestUtils.setField(s, "id", 1L);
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
