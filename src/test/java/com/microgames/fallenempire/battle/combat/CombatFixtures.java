package com.microgames.fallenempire.battle.combat;

import java.util.ArrayList;
import java.util.List;
import java.util.random.RandomGenerator;

import org.springframework.test.util.ReflectionTestUtils;

import com.microgames.fallenempire.battle.entities.BattleActiveModifier;
import com.microgames.fallenempire.battle.entities.BattleSide;
import com.microgames.fallenempire.battle.entities.BattleStack;
import com.microgames.fallenempire.battle.entities.BattleVisibility;
import com.microgames.fallenempire.battle.entities.BattleZone;
import com.microgames.fallenempire.battle.entities.ModifierOperation;
import com.microgames.fallenempire.battle.entities.ModifierSource;
import com.microgames.fallenempire.battle.entities.ModifierStat;
import com.microgames.fallenempire.battle.entities.SensorMode;
import com.microgames.fallenempire.battle.entities.ShipClass;
import com.microgames.fallenempire.battle.entities.ShipClassWeapon;
import com.microgames.fallenempire.battle.entities.SideRole;
import com.microgames.fallenempire.battle.entities.Weapon;

/** Constructores de entidades para los tests del motor (sin BD: los ids se fijan por reflexión). */
final class CombatFixtures {

    private CombatFixtures() {
    }

    /**
     * Filas de inteligencia ya acumulada: cada bando tiene 'info' sobre cada grupo enemigo. La inteligencia empieza en 0
     * y se acerca poco a poco a su objetivo; los escenarios que no prueban la inteligencia parten de aquí para que el
     * resultado no dependa de cuántos ticks lleva la batalla (baja como mucho un 5 % del exceso por tick).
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
                v.setIntel(info);
                rows.add(v);
            }
        }
        return rows;
    }

    /**
     * Modificadores de la prueba más uno por bando que congela la pérdida de inteligencia (INFO_LOSS ×0): para los
     * escenarios que no prueban la inteligencia, que así conserva lo que dan las filas de knownTo aunque sus sensores no
     * lleguen a ese objetivo (fuera del radar se pierde hasta un 35 % por tick).
     */
    static List<BattleActiveModifier> heldIntel(List<BattleSide> sides, List<BattleActiveModifier> modifiers) {
        List<BattleActiveModifier> result = new ArrayList<>(modifiers);
        for (BattleSide side : sides) {
            BattleActiveModifier m = new BattleActiveModifier();
            m.setSide(side);
            m.setModifierSource(ModifierSource.ORDER);
            m.setSourceCode("TEST_HELD_INTEL");
            m.setStat(ModifierStat.INFO_LOSS);
            m.setOperation(ModifierOperation.MULTIPLY);
            m.setAmount(0);
            m.setExpiresAtTurn(Integer.MAX_VALUE);
            result.add(m);
        }
        return result;
    }

    /** Inteligencia completa (100) de cada bando sobre todos los grupos enemigos. */
    static List<BattleVisibility> knownTo(List<BattleStack> stacks) {
        return knownTo(stacks, IntelFormulas.INTEL_MAX);
    }

    /** Las pruebas dan la firma en la escala antigua (caza 10, crucero 50): se multiplica por 120. */
    static final int SIGNATURE_SCALE = 120;
    /** Sensores de las clases de prueba: los de combate (foco a media distancia, amplitud de crucero). */
    /** Frecuencia del radar de las pruebas: techo 95 (Evaluando). */
    static final double TEST_SENSOR_FREQUENCY = 6;
    /** Cono del radar de las pruebas con sensors = 100; más sensores, cono más estrecho (ve mejor). */
    static final double TEST_SENSOR_CONE = 1000;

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
        c.setSignature(signature * SIGNATURE_SCALE);   // las pruebas dan la firma en la escala antigua
        // 'sensors': 0 = sin radar; más sensores, cono más estrecho (TEST_SENSOR_CONE × 100 / sensors)
        c.setSensorAmplitude(sensors > 0 ? TEST_SENSOR_CONE * 100.0 / sensors : 0);
        c.setSensorFrequency(sensors > 0 ? TEST_SENSOR_FREQUENCY : 0);
        // la computadora de tiro del grupo: 'acquisition' es la subida por tick (sin la escala de TrackingFormulas)
        c.setTrackChannels(3);
        c.setTrackAcquisition(acquisition / TrackingFormulas.TRACK_RATE_SCALE);
        return c;
    }

    /**
     * Arma "perfecta": sin límite de resolución (y las naves de las fixtures no esquivan: maniobrabilidad 0), así que
     * con inteligencia completa acierta el tope (0,95); alcance máximo range, fijación completa, cada turno, inteligencia
     * mínima Escaneando (80).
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
        w.setRangeUnits(com.microgames.fallenempire.battle.config.BattleSchemaCleanup.unitsForZones(range));
        w.setCooldownTurns(0);
        w.setInterceptable(false);
        w.setMinIntel(IntelLevel.SCANNING.threshold());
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
        // Los grupos empiezan en pasivo; las pruebas de combate parten de sensores activos (los que prueban el
        // modo pasivo lo ponen a mano).
        s.setSensorMode(SensorMode.ACTIVE);
        return s;
    }

    static CombatCatalog catalog(List<ShipClassWeapon> loadouts) {
        return new CombatCatalog(loadouts);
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
