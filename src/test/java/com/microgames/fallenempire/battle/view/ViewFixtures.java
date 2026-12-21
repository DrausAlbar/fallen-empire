package com.microgames.fallenempire.battle.view;

import org.springframework.test.util.ReflectionTestUtils;

import com.microgames.fallenempire.battle.entities.BattleSide;
import com.microgames.fallenempire.battle.entities.BattleStack;
import com.microgames.fallenempire.battle.entities.OrderType;
import com.microgames.fallenempire.battle.entities.ShipClass;
import com.microgames.fallenempire.battle.entities.ShipSize;
import com.microgames.fallenempire.battle.entities.SideRole;

/** Entidades mínimas para los tests de las piezas de la vista (ids por reflexión, sin BD). */
final class ViewFixtures {

    private ViewFixtures() {
    }

    static ShipClass shipClass(long id, String name, ShipSize size, int signature, int hull, int shield) {
        ShipClass c = new ShipClass();
        ReflectionTestUtils.setField(c, "id", id);
        c.setName(name);
        c.setSize(size);
        c.setSignature(signature);
        c.setHull(hull);
        c.setShield(shield);
        return c;
    }

    static BattleSide side(long id, SideRole role) {
        BattleSide s = new BattleSide();
        ReflectionTestUtils.setField(s, "id", id);
        s.setSideRole(role);
        return s;
    }

    static BattleStack stack(long id, String name, BattleSide side, ShipClass c, int ships) {
        BattleStack s = new BattleStack();
        ReflectionTestUtils.setField(s, "id", id);
        s.setName(name);
        s.setSide(side);
        s.setShipClass(c);
        s.setShipCount(ships);
        s.setHullPool((double) ships * c.getHull());
        s.setShieldPool((double) ships * c.getShield());
        return s;
    }

    static OrderType order(long id, String name) {
        OrderType t = new OrderType();
        ReflectionTestUtils.setField(t, "id", id);
        t.setName(name);
        return t;
    }
}
