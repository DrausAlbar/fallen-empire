package com.microgames.fallenempire.battle.combat;

import java.util.ArrayList;
import java.util.List;
import java.util.random.RandomGenerator;

import org.springframework.test.util.ReflectionTestUtils;

import com.microgames.fallenempire.battle.entities.BattleSide;
import com.microgames.fallenempire.battle.entities.BattleStack;
import com.microgames.fallenempire.battle.entities.BattleZone;
import com.microgames.fallenempire.battle.entities.ShipClass;
import com.microgames.fallenempire.battle.entities.ShipClassWeapon;
import com.microgames.fallenempire.battle.entities.SideRole;
import com.microgames.fallenempire.battle.entities.Weapon;

/** Constructores de entidades para los tests del motor (sin BD: los ids se fijan por reflexión). */
final class CombatFixtures {

    private CombatFixtures() {
    }

    /** Sin evasión ni regeneración de escudo; esas se cambian con los setters cuando un test las necesita. */
    static ShipClass shipClass(long id, String code, int hull, int shield, int armor, int signature, int sensors,
                               double acquisition) {
        ShipClass c = new ShipClass();
        ReflectionTestUtils.setField(c, "id", id);
        c.setCode(code);
        c.setName(code);
        c.setHull(hull);
        c.setShield(shield);
        c.setArmor(armor);
        c.setEvasion(0);
        c.setSignature(signature);
        c.setSensors(sensors);
        c.setAcquisition(acquisition);
        return c;
    }

    /** Seguimiento 1,0 y precisión 1,0 (la probabilidad de impacto queda en el tope de 0,95), cada turno, visibilidad 2. */
    static Weapon weapon(long id, String code, double damage, double penetration, int range) {
        Weapon w = new Weapon();
        ReflectionTestUtils.setField(w, "id", id);
        w.setCode(code);
        w.setName(code);
        w.setDamage(damage);
        w.setPenetration(penetration);
        w.setTracking(1.0);
        w.setAccuracy(1.0);
        w.setRangeZones(range);
        w.setCooldownTurns(0);
        w.setInterceptable(false);
        w.setMinVisibility(2);
        w.setInterceptCapacity(0);
        return w;
    }

    static ShipClassWeapon slot(ShipClass shipClass, int slot, Weapon weapon, int mounts) {
        ShipClassWeapon s = new ShipClassWeapon();
        s.setShipClass(shipClass);
        s.setSlot(slot);
        s.setWeapon(weapon);
        s.setMounts(mounts);
        return s;
    }

    static BattleSide side(long id, SideRole role) {
        BattleSide s = new BattleSide();
        ReflectionTestUtils.setField(s, "id", id);
        s.setSideRole(role);
        return s;
    }

    /** Grupo a plena salud: casco y escudo = naves x valor de la clase. */
    static BattleStack stack(long id, BattleSide side, ShipClass shipClass, int zone, int ships) {
        BattleStack s = new BattleStack();
        ReflectionTestUtils.setField(s, "id", id);
        s.setSide(side);
        s.setShipClass(shipClass);
        s.setZoneIndex(zone);
        s.setShipCount(ships);
        s.setHullPool((double) ships * shipClass.getHull());
        s.setShieldPool((double) ships * shipClass.getShield());
        return s;
    }

    /** Las 9 zonas; las Reservas (0 y 8) suman 1 de penalización de alcance, como en el seeder. */
    static CombatCatalog catalog(List<ShipClassWeapon> loadouts) {
        List<BattleZone> zones = new ArrayList<>();
        for (int i = 0; i <= 8; i++) {
            BattleZone z = new BattleZone();
            z.setAxisIndex(i);
            z.setCode("Z" + i);
            z.setName("Z" + i);
            z.setReachPenalty(i == 0 || i == 8 ? 1 : 0);
            zones.add(z);
        }
        return new CombatCatalog(loadouts, List.of(), zones);
    }

    /** nextDouble() siempre 0,5: la variación del daño vale exactamente 1,0. */
    static final class FixedRandom implements RandomGenerator {
        @Override
        public long nextLong() {
            return 0L;
        }

        @Override
        public double nextDouble() {
            return 0.5;
        }
    }
}
