package com.microgames.fallenempire.battle.combat;

import java.util.ArrayList;
import java.util.List;
import java.util.random.RandomGenerator;

import org.springframework.test.util.ReflectionTestUtils;

import com.microgames.fallenempire.battle.entities.BattleSide;
import com.microgames.fallenempire.battle.entities.BattleStack;
import com.microgames.fallenempire.battle.entities.BattleVisibility;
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
    /**
     * Filas de información ya acumulada: cada bando tiene 'info' sobre cada grupo enemigo, en su zona actual.
     * La información empieza en el suelo y sube poco a poco; los escenarios que no prueban la información parten de
     * aquí para que el resultado no dependa de cuántos turnos lleva la batalla.
     */
    static List<BattleVisibility> knownTo(List<BattleStack> stacks, double info) {
        List<BattleVisibility> rows = new ArrayList<>();
        for (BattleStack observer : stacks) {
            BattleSide side = observer.getSide();
            if (rows.stream().anyMatch(v -> v.getObserverSide() == side)) {
                continue;
            }
            for (BattleStack target : stacks) {
                if (target.getSide() == side) {
                    continue;
                }
                BattleVisibility v = new BattleVisibility();
                v.setObserverSide(side);
                v.setTargetStack(target);
                v.setInfo(info);
                v.setLastZone(target.getZoneIndex());
                v.setVisibilityLevel(com.microgames.fallenempire.battle.combat.InfoFormulas.level(info));
                rows.add(v);
            }
        }
        return rows;
    }

    /** Información completa (100) de cada bando sobre todos los grupos enemigos. */
    static List<BattleVisibility> knownTo(List<BattleStack> stacks) {
        return knownTo(stacks, InfoFormulas.INFO_MAX);
    }

    static ShipClass shipClass(long id, String code, int hull, int shield, int armor, int signature, int sensors,
                               double acquisition) {
        ShipClass c = new ShipClass();
        ReflectionTestUtils.setField(c, "id", id);
        c.setCode(code);
        c.setName(code);
        c.setHull(hull);
        c.setShield(shield);
        c.setShieldHardness(shield);   // dureza = escudo por nave: el escudo frena como el valor que tenía antes
        c.setArmor(armor);
        c.setSignature(signature);
        c.setSensors(sensors);
        ACQUISITION.put(c, acquisition);   // la adquisición es de la computadora de tiro de cada arma (slot)
        return c;
    }

    /**
     * Arma "perfecta": sin límite de resolución (y las naves de las fixtures no esquivan: maniobrabilidad 0), así que
     * con información completa acierta el tope (0,95); alcance máximo range, fijación completa, cada turno, visibilidad 2.
     */
    static Weapon weapon(long id, String code, double damage, double penetration, int range) {
        Weapon w = new Weapon();
        ReflectionTestUtils.setField(w, "id", id);
        w.setCode(code);
        w.setName(code);
        w.setDamage(damage);
        w.setPenetration(penetration);
        w.setResolution(0);
        w.setTrackingSpeed(10_000);
        w.setLockThreshold(1.0);
        w.setRangeZones(range);
        w.setCooldownTurns(0);
        w.setInterceptable(false);
        w.setMinVisibility(2);
        w.setInterceptCapacity(0);
        return w;
    }

    /** Adquisición de cada clase de prueba: la reciben las computadoras de tiro de sus armas. */
    private static final java.util.Map<ShipClass, Double> ACQUISITION = new java.util.IdentityHashMap<>();

    static ShipClassWeapon slot(ShipClass shipClass, int slot, Weapon weapon, int mounts) {
        ShipClassWeapon s = new ShipClassWeapon();
        s.setAcquisition(ACQUISITION.getOrDefault(shipClass, 0.0));
        s.setChannels(3);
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

    /**
     * nextDouble() siempre devuelve el mismo valor (0,5 por defecto): con 0,5 la variación del daño vale exactamente
     * 1,0, cada disparo impacta si su probabilidad es mayor que 0,5 y el disparo disperso cae siempre en la nave viva
     * del medio de la lista.
     */
    static final class FixedRandom implements RandomGenerator {
        private final double value;

        FixedRandom() {
            this(0.5);
        }

        FixedRandom(double value) {
            this.value = value;
        }

        @Override
        public long nextLong() {
            return 0L;
        }

        @Override
        public double nextDouble() {
            return value;
        }
    }
}
