package com.microgames.fallenempire.battle.maneuvers;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

import com.microgames.fallenempire.battle.combat.IntelLevel;
import com.microgames.fallenempire.battle.entities.BattleStack;
import com.microgames.fallenempire.battle.entities.MissionPhase;
import com.microgames.fallenempire.battle.entities.OrderBehavior;
import com.microgames.fallenempire.battle.entities.OrderType;
import com.microgames.fallenempire.battle.entities.SensorMode;
import com.microgames.fallenempire.battle.entities.SensorPower;
import com.microgames.fallenempire.battle.entities.SensorSweep;
import com.microgames.fallenempire.battle.entities.SideRole;
import com.microgames.fallenempire.battle.rules.BattleRules;

/**
 * Misión de Reconocimiento (caza ligero, OrderBehavior.RECONNAISSANCE). Cada regla es una función propia; las juntan
 * OrderValidator (requisitos y alcance), StackManeuvers (marcha y postquemadores), CombatEngine (sensores, armas y lo
 * que pasa tras el combate) y OrderExecutionService (estados). Pura. Valores PROVISIONALES.
 *
 * Requisitos: el enemigo no lo ve (exposición por debajo de Contacto), está en espera de órdenes (en posición, sin
 * misión y sin recibir refuerzos: OrderValidator), con al menos MIN_FUEL de
 * combustible (para poder escapar) y sin el enfriamiento.
 * Zona objetivo: la suya o cualquiera hacia delante hasta la del primer contacto enemigo conocido (también los
 * recordados y los fantasmas); sin contactos delante, hasta el final del campo.
 * Controles fijados por la misión (el jugador no los puede tocar): marcha MISSION_THROTTLE, sensores en Pasivo (en
 * destino, el modo que eligió al dar la orden: Pasivo, solo escucha; o Activo, radar a potencia Baja y Enfocado, que ve
 * más pero emite), postquemadores y maniobras de emergencia apagados y armas bloqueadas (combat.FireControl).
 * Estados:
 *  - En misión (ida y STATION_TICKS en destino): si le disparan (también misiles), devuelve el fuego ese tick y
 *    fracasa: retirada (zona anterior a su origen, con postquemadores y maniobras de emergencia, solo bengalas). Si el
 *    enemigo llega a CANCEL_LEVEL sobre él, la misión se cancela (MissionPhase.CANCELLED).
 *  - Misión cumplida: vuelve a su origen; empieza con los mismos controles, pero ya libres para el jugador
 *    (startReturn). Si le disparan, enciende los postquemadores y las maniobras de emergencia, sin retirarse.
 *  - Cancelada (estado común a todas las misiones): vuelve a su origen a StackManeuvers.CANCELLED_THROTTLE, todo
 *    bloqueado salvo las bengalas; si le disparan, fracasa y se retira.
 * El enfriamiento (COOLDOWN_TICKS) empieza al terminar la misión, acabe como acabe.
 */
public final class Reconnaissance {

    /** Código de la orden en el catálogo. */
    public static final String ORDER_CODE = "RECONNAISSANCE";
    /** Ticks (UT) en la zona objetivo. */
    public static final int STATION_TICKS = 30;
    /** Enfriamiento de la orden, desde que termina la misión. */
    public static final int COOLDOWN_TICKS = 10;
    /** Combustible mínimo para salir (%): el que hace falta para escapar con postquemadores y maniobras. */
    public static final double MIN_FUEL = 50;
    /** Marcha de la misión (ida, destino y vuelta). */
    public static final int MISSION_THROTTLE = 50;
    /** Nivel de inteligencia del enemigo a partir del cual el grupo ya no puede salir: Contacto (no debe verlo). */
    public static final IntelLevel EXPOSED_LEVEL = IntelLevel.CONTACT;
    /** Nivel de inteligencia del enemigo sobre el grupo que cancela la misión: el 3, Analizando. */
    public static final IntelLevel CANCEL_LEVEL = IntelLevel.ANALYZING;
    /** Nivel con el que un grupo enemigo cuenta como contacto para el alcance. */
    public static final IntelLevel CONTACT_LEVEL = IntelLevel.CONTACT;
    /** Sensores en el viaje (y cancelada): pasivos. */
    public static final SensorMode TRAVEL_SENSOR_MODE = SensorMode.PASSIVE;
    /** Modo en la zona objetivo si el jugador no elige otro: Pasivo (solo escucha). */
    public static final SensorMode DEFAULT_STATION_MODE = SensorMode.PASSIVE;
    /** Potencia de los sensores durante toda la misión (solo actúa en el reconocimiento activo). */
    public static final SensorPower SENSOR_POWER = SensorPower.LOW;
    /** Barrido del reconocimiento activo en destino: Enfocado (ve pequeño y lejos, arriesga poco). */
    public static final SensorSweep ACTIVE_STATION_SWEEP = SensorSweep.FOCUSED;

    private Reconnaissance() {
    }

    /** La orden es un reconocimiento. */
    public static boolean is(OrderType type) {
        return type != null && type.getBehavior() == OrderBehavior.RECONNAISSANCE;
    }

    // ---------- Estados ----------

    /** En misión: en la ida o en la zona objetivo. */
    public static boolean inMission(BattleStack s) {
        return is(s.getMissionOrder())
                && (s.getMissionPhase() == MissionPhase.OUTBOUND || s.getMissionPhase() == MissionPhase.ON_STATION);
    }

    /** En la zona objetivo (donde los sensores pasan al modo elegido en la orden). */
    public static boolean onStation(BattleStack s) {
        return is(s.getMissionOrder()) && s.getMissionPhase() == MissionPhase.ON_STATION;
    }

    /** Misión cumplida: vuelve a su origen. */
    public static boolean successReturn(BattleStack s) {
        return is(s.getMissionOrder()) && s.getMissionPhase() == MissionPhase.RETURNING;
    }

    /**
     * Los controles del grupo los fija una misión: el reconocimiento en misión (ida y destino) o una misión cancelada.
     * El jugador no puede cambiar la marcha, los sensores, los postquemadores ni las maniobras. Cumplida, la vuelta
     * empieza con los controles de la misión pero ya en manos del jugador (startReturn).
     */
    public static boolean controlsLocked(BattleStack s) {
        return inMission(s) || (StackManeuvers.cancelled(s) && !Bombing.cancelled(s));   // el bombardeo cancelado vuelve libre
    }

    /**
     * Empieza la vuelta tras cumplir: con los controles de la misión (marcha MISSION_THROTTLE, sensores en Pasivo a
     * potencia SENSOR_POWER, postquemadores y maniobras apagados), ya en manos del jugador.
     */
    public static void startReturn(BattleStack s) {
        s.setThrottle(MISSION_THROTTLE);
        s.setSensorMode(TRAVEL_SENSOR_MODE);
        s.setSensorPower(SENSOR_POWER);
        s.setAfterburners(false);
        s.setEmergencyManeuvers(false);
    }

    // ---------- Requisitos ----------

    /** El enemigo no lo ve: su inteligencia sobre el grupo no llega a Contacto. */
    public static boolean hidden(double exposure) {
        return !IntelLevel.reached(exposure, EXPOSED_LEVEL);
    }

    /** Le queda el combustible mínimo para salir. */
    public static boolean enoughFuel(BattleStack s) {
        return s.getFuel() >= MIN_FUEL - 1e-9;
    }

    // ---------- Alcance ----------

    /**
     * Zonas objetivo que puede elegir: la suya y las de delante hasta la del primer contacto enemigo conocido (incluida;
     * knownEnemyZones: zonas de los contactos, recordados y fantasmas). Sin contactos delante, hasta el final del campo.
     */
    public static List<Integer> destinations(BattleStack s, Collection<Integer> knownEnemyZones) {
        SideRole role = s.getSide().getSideRole();
        int from = BattleRules.depth(role, s.getZoneIndex());
        int limit = BattleRules.LAST_ZONE;
        for (Integer zone : knownEnemyZones) {
            if (zone == null || !BattleRules.isValidZone(zone)) {
                continue;
            }
            int depth = BattleRules.depth(role, zone);
            if (depth >= from) {
                limit = Math.min(limit, depth);
            }
        }
        List<Integer> zones = new ArrayList<>();
        for (int offset = 0; from + offset <= limit; offset++) {
            int zone = BattleRules.destinationZone(role, s.getZoneIndex(), offset);
            if (BattleRules.isValidZone(zone)) {
                zones.add(zone);
            }
        }
        return zones;
    }

    // ---------- Controles ----------

    /**
     * Modo de sensores que cuenta: el de la misión (Pasivo; en destino, el elegido en la orden) o, sin misión, el del
     * jugador.
     */
    public static SensorMode sensorMode(BattleStack s) {
        if (!controlsLocked(s)) {
            return SensorMode.orDefault(s.getSensorMode());
        }
        return onStation(s) ? s.getReconSensorMode() : TRAVEL_SENSOR_MODE;
    }

    /** Barrido que cuenta: Enfocado en el reconocimiento activo en destino; si no, el del jugador. */
    public static SensorSweep sensorSweep(BattleStack s) {
        if (onStation(s) && s.getReconSensorMode() == SensorMode.ACTIVE) {
            return ACTIVE_STATION_SWEEP;
        }
        return s.getSensorSweep();
    }

    /** Modos que se pueden elegir para el reconocimiento en destino (el primero, por defecto). */
    public static final List<SensorMode> STATION_MODES = List.of(SensorMode.PASSIVE, SensorMode.ACTIVE);

    /** Potencia de sensores que cuenta: la de la misión (Baja) o, sin misión, la del jugador. */
    public static SensorPower sensorPower(BattleStack s) {
        return controlsLocked(s) ? SENSOR_POWER : SensorPower.orDefault(s.getSensorPower());
    }

    // ---------- Tras el combate ----------

    /** Qué le pasa a un grupo tras el combate del tick. */
    public enum Outcome { NONE, CANCEL, FAIL, AFTERBURNERS }

    /**
     * Junta las reglas de los estados: en misión o cancelada, si le dispararon, fracasa (retirada); en misión, si el
     * enemigo llegó a CANCEL_LEVEL, se cancela; de vuelta tras cumplirla, si le dispararon, enciende los postquemadores
     * y las maniobras de emergencia (la primera vez).
     *
     * @param enemyIntel inteligencia del enemigo sobre el grupo al terminar el tick
     * @param attacked   alguna arma enemiga le disparó este tick (también misiles, aunque los derriben)
     */
    public static Outcome outcome(BattleStack s, double enemyIntel, boolean attacked) {
        // el bombardeo cancelado no fracasa: su cancelación no tiene castigo (Bombing)
        boolean cancelledFails = StackManeuvers.cancelled(s) && !Bombing.is(s.getMissionOrder());
        if (attacked && (inMission(s) || cancelledFails)) {
            return Outcome.FAIL;
        }
        if (attacked && successReturn(s) && s.getAfterburnerFromTurn() == null) {
            return Outcome.AFTERBURNERS;
        }
        if (inMission(s) && IntelLevel.reached(enemyIntel, CANCEL_LEVEL)) {
            return Outcome.CANCEL;
        }
        return Outcome.NONE;
    }
}
