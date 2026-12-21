package com.microgames.fallenempire.battle.view;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

import com.microgames.fallenempire.battle.combat.IntelLevel;
import com.microgames.fallenempire.battle.entities.BattleStack;
import com.microgames.fallenempire.battle.entities.ShipClass;
import com.microgames.fallenempire.battle.entities.ShipSize;
import com.microgames.fallenempire.battle.entities.SideRole;

class GaugesTest {

    private static final ShipClass CRUISER = ViewFixtures.shipClass(1, "Crucero", ShipSize.MEDIUM, 4800, 100, 50);

    @Test
    void hullAndShieldArePercentagesOfTheGroupMaximum() {
        BattleStack s = ViewFixtures.stack(10, "CR-1", ViewFixtures.side(1, SideRole.ATTACKER), CRUISER, 4);
        s.setHullPool(200);   // de 400
        s.setShieldPool(0);
        assertEquals(50, Gauges.hullPercent(s));
        assertEquals(0, Gauges.shieldPercent(s));
    }

    @Test
    void percentagesStayBetweenZeroAndHundred() {
        BattleStack s = ViewFixtures.stack(10, "CR-1", ViewFixtures.side(1, SideRole.ATTACKER), CRUISER, 2);
        s.setHullPool(999);
        s.setShieldPool(-5);
        assertEquals(100, Gauges.hullPercent(s));
        assertEquals(0, Gauges.shieldPercent(s));
        ShipClass noShield = ViewFixtures.shipClass(2, "Caza", ShipSize.SMALL, 120, 10, 0);
        assertEquals(100, Gauges.shieldPercent(ViewFixtures.stack(11, "CZ-1", s.getSide(), noShield, 3)));
    }

    @Test
    void knowledgeFollowsTheIntelLevelAndUnseenGroupsAreStealthy() {
        assertEquals(IntelLevel.of(55).label(), Gauges.knowledgeLabel(55));
        assertEquals(IntelLevel.of(55).kind(), Gauges.knowledge(55).kind());
        assertEquals(IntelLevel.of(0).label(), Gauges.exposure(null).label());
    }
}
