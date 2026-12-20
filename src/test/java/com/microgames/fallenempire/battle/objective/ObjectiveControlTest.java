package com.microgames.fallenempire.battle.objective;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import com.microgames.fallenempire.battle.combat.CombatState;
import com.microgames.fallenempire.battle.entities.BattleSide;
import com.microgames.fallenempire.battle.entities.BattleStack;
import com.microgames.fallenempire.battle.entities.MissionPhase;
import com.microgames.fallenempire.battle.entities.OrderType;
import com.microgames.fallenempire.battle.entities.ShipClass;
import com.microgames.fallenempire.battle.entities.ShipSize;
import com.microgames.fallenempire.battle.entities.SideRole;
import com.microgames.fallenempire.battle.rules.BattleRules;

/** Control de Tierra de nadie y moral: entidades a mano, sin Spring ni BD. */
class ObjectiveControlTest {

    private static final int ZONE = ObjectiveRules.OBJECTIVE_ZONE;

    private final BattleSide attacker = side(1L, SideRole.ATTACKER);
    private final BattleSide defender = side(2L, SideRole.DEFENDER);
    // con 5 naves medianas (IntelFormulas.GROUP_REFERENCE_MEDIUM) la firma del grupo es la de la clase
    private final ShipClass small = shipClass(1L, 100);
    private final ShipClass big = shipClass(2L, 300);

    // ---------- Firma en la zona ----------

    @Test
    void onlyStationaryGroupsInTheZoneCount() {
        BattleStack still = stack(10L, attacker, small, ZONE, 5);
        BattleStack elsewhere = stack(11L, attacker, big, ZONE - 1, 10);
        BattleStack passing = stack(12L, attacker, big, ZONE - 1, 10);
        travel(passing, ZONE + 1, 1);   // a mitad de viaje, cruzando Tierra de nadie
        CombatState st = state(1, still, elsewhere, passing);

        assertEquals(ZONE, st.zoneOf(passing));
        assertEquals(100, ZoneControl.signature(st, attacker, ZONE), 1e-9);
    }

    @Test
    void covertGroupsDoNotHoldTheZone() {
        BattleStack recon = stack(10L, attacker, small, ZONE, 10);
        OrderType covert = new OrderType();
        covert.setCovert(true);
        recon.setMissionOrder(covert);
        recon.setMissionPhase(MissionPhase.ON_STATION);

        assertEquals(0, ZoneControl.signature(state(1, recon), attacker, ZONE), 1e-9);
    }

    @Test
    void moreShipsMeanMoreSignature() {
        BattleStack a = stack(10L, attacker, small, ZONE, 20);   // ×2 de firma (20 / 5)^0,5
        BattleStack d = stack(20L, defender, small, ZONE, 10);
        CombatState st = state(1, a, d);

        assertEquals(200, ZoneControl.signature(st, attacker, ZONE), 1e-9);
        assertEquals(SideRole.ATTACKER, ZoneControl.leader(200, 100));
        assertNull(ZoneControl.leader(100, 100));
        assertNull(ZoneControl.leader(0, 0));
    }

    // ---------- Toma del control ----------

    @Test
    void holdingTheZoneForARoundTakesIt() {
        BattleStack a = stack(10L, attacker, small, ZONE, 10);
        ObjectiveReport last = null;
        for (int tick = 1; tick < ObjectiveRules.CAPTURE_TICKS; tick++) {
            last = ObjectiveControl.resolve(state(tick, a));
            assertNull(last.capturedBy());
        }
        assertEquals(1, Capture.ticksToCapture(attacker, ObjectiveRules.CAPTURE_TICKS - 1, ObjectiveRules.CAPTURE_TICKS));

        last = ObjectiveControl.resolve(state(ObjectiveRules.CAPTURE_TICKS, a));

        assertEquals(SideRole.ATTACKER, last.capturedBy());
        assertTrue(attacker.isObjectiveHeld());
        assertNull(attacker.getObjectiveLeadSince());
    }

    @Test
    void theCountRestartsWhenTheLeadIsLost() {
        BattleStack a = stack(10L, attacker, small, ZONE, 10);
        BattleStack d = stack(20L, defender, big, ZONE - 1, 10);
        for (int tick = 1; tick <= 30; tick++) {
            ObjectiveControl.resolve(state(tick, a, d));
        }
        d.setZoneIndex(ZONE);   // llega uno con más firma
        ObjectiveControl.resolve(state(31, a, d));

        assertNull(attacker.getObjectiveLeadSince());
        assertEquals(31, defender.getObjectiveLeadSince());
    }

    @Test
    void controlStaysWhenTheZoneEmptiesAndIsLostWhenTheRivalTakesIt() {
        attacker.setObjectiveHeld(true);
        BattleStack d = stack(20L, defender, small, ZONE, 10);

        ObjectiveReport r = ObjectiveControl.resolve(state(5, stack(10L, attacker, small, 0, 10)));
        assertEquals(SideRole.ATTACKER, r.holder());

        for (int tick = 1; tick <= ObjectiveRules.CAPTURE_TICKS; tick++) {
            r = ObjectiveControl.resolve(state(100 + tick, d));
        }
        assertEquals(SideRole.DEFENDER, r.capturedBy());
        assertFalse(attacker.isObjectiveHeld());
        assertTrue(defender.isObjectiveHeld());
    }

    // ---------- Moral ----------

    @Test
    void theRivalLosesMoraleWhenARoundClosesAndNotBefore() {
        attacker.setObjectiveHeld(true);
        BattleStack a = stack(10L, attacker, small, 0, 10);

        ObjectiveControl.resolve(state(BattleRules.TICKS_PER_ROUND - 1, a));
        assertEquals(ObjectiveRules.START_MORALE, defender.getMorale(), 1e-9);

        ObjectiveReport r = ObjectiveControl.resolve(state(BattleRules.TICKS_PER_ROUND, a));

        assertEquals(SideRole.DEFENDER, r.moraleLoser());
        assertEquals(ObjectiveRules.START_MORALE - ObjectiveRules.MORALE_LOSS_PER_ROUND, defender.getMorale(), 1e-9);
        assertEquals(ObjectiveRules.START_MORALE, attacker.getMorale(), 1e-9);
    }

    @Test
    void moraleNeverGoesBelowZero() {
        defender.setMorale(4);

        assertEquals(4, Morale.lose(defender, ObjectiveRules.MORALE_LOSS_PER_ROUND), 1e-9);
        assertEquals(0, defender.getMorale(), 1e-9);
        assertTrue(Morale.broken(defender));
    }

    @Test
    void withoutAHolderNobodyLosesMorale() {
        assertNull(MoraleDrain.apply(List.of(attacker, defender), BattleRules.TICKS_PER_ROUND, 10));
    }

    // ---------- Reglas del tipo de partida ----------

    @Test
    void withoutObjectiveNothingIsCountedNorLost() {
        attacker.setObjectiveHeld(true);
        BattleStack d = stack(20L, defender, small, ZONE, 10);

        assertNull(ObjectiveControl.resolve(stateWith(BattleRules.TICKS_PER_ROUND, ObjectiveSettings.none(), d)));
        assertNull(defender.getObjectiveLeadSince());
        assertEquals(ObjectiveRules.START_MORALE, defender.getMorale(), 1e-9);
    }

    @Test
    void theRulesOfTheGameTypeAreUsed() {
        // otra zona, 5 ticks para tomarla y 25 de moral por ronda
        ObjectiveSettings custom = new ObjectiveSettings(true, 2, 5, 100, 25);
        BattleStack a = stack(10L, attacker, small, 2, 5);
        ObjectiveReport r = null;
        for (int tick = BattleRules.TICKS_PER_ROUND - 4; tick <= BattleRules.TICKS_PER_ROUND; tick++) {
            r = ObjectiveControl.resolve(stateWith(tick, custom, a));
        }

        assertEquals(SideRole.ATTACKER, r.capturedBy());
        assertEquals(2, r.zone());
        assertEquals(SideRole.DEFENDER, r.moraleLoser());
        assertEquals(75, defender.getMorale(), 1e-9);
    }

    // ---------- Ayudas ----------

    private CombatState state(int turn, BattleStack... stacks) {
        return stateWith(turn, ObjectiveSettings.standard(), stacks);
    }

    private CombatState stateWith(int turn, ObjectiveSettings rules, BattleStack... stacks) {
        return new CombatState(turn, 4, List.of(attacker, defender), List.of(stacks), List.of(), List.of(), List.of(),
                rules);
    }

    private static BattleSide side(long id, SideRole role) {
        BattleSide s = new BattleSide();
        ReflectionTestUtils.setField(s, "id", id);
        s.setSideRole(role);
        return s;
    }

    private static ShipClass shipClass(long id, int signature) {
        ShipClass c = new ShipClass();
        ReflectionTestUtils.setField(c, "id", id);
        c.setSignature(signature);
        c.setSize(ShipSize.MEDIUM);
        return c;
    }

    private static BattleStack stack(long id, BattleSide side, ShipClass shipClass, int zone, int ships) {
        BattleStack s = new BattleStack();
        ReflectionTestUtils.setField(s, "id", id);
        s.setSide(side);
        s.setShipClass(shipClass);
        s.setZoneIndex(zone);
        s.setShipCount(ships);
        return s;
    }

    /** Viaje de ida hacia 'destination', del que lleva recorrida la mitad en el tick 'turn'. */
    private static void travel(BattleStack s, int destination, int turn) {
        s.setMissionPhase(MissionPhase.OUTBOUND);
        s.setDestinationZone(destination);
        s.setMissionTravelTurns(20);
        s.setArrivesAtTurn(turn + 10);
    }
}
