package com.microgames.fallenempire.battle.missions.bombing;

import java.util.List;

import com.microgames.fallenempire.battle.mechanics.ammo.Ammo;
import com.microgames.fallenempire.battle.combat.IntelLevel;
import com.microgames.fallenempire.battle.entities.BattleStack;
import com.microgames.fallenempire.battle.entities.MissionPhase;
import com.microgames.fallenempire.battle.entities.OrderBehavior;
import com.microgames.fallenempire.battle.entities.OrderType;
import com.microgames.fallenempire.battle.entities.SensorMode;
import com.microgames.fallenempire.battle.entities.SensorPower;
import com.microgames.fallenempire.battle.entities.ShipClassWeapon;
import com.microgames.fallenempire.battle.entities.SideRole;
import com.microgames.fallenempire.battle.entities.Weapon;
import com.microgames.fallenempire.battle.rules.BattleRules;
import com.microgames.fallenempire.battle.missions.common.MissionLifecycle;
import com.microgames.fallenempire.battle.mechanics.propulsion.Afterburners;
import com.microgames.fallenempire.battle.entities.StackStatus;
import com.microgames.fallenempire.battle.rules.ZoneGeometry;

/**
 * Misión de Bombardeo (caza pesado, OrderBehavior.BOMBING). Cada regla es una función propia; las juntan
 * OrderValidator (requisitos y objetivo), OrderExecutionService (espera del torpedo, salida, vuelta y cancelación),
 * MissionLifecycle y MissionControls (marcha, postquemadores y sensores), combat.FireControl (armas bloqueadas) y
 * CombatEngine (detección, ataque y resultado). Pura. Valores PROVISIONALES.
 *
 * Requisitos: el enemigo no lo ve (exposición en Furtivo, por debajo de EXPOSED_LEVEL), en espera de órdenes, con al
 * menos MIN_FUEL de combustible y sin el enfriamiento. Objetivo: un grupo enemigo con al menos TARGET_MIN_LEVEL de
 * inteligencia.
 * Fases:
 *  1. Espera: la orden se queda dada (cada UT se vuelve a dar para la siguiente) hasta que el torpedo está listo
 *     (recargado y con munición: torpedoReady). Ese mismo UT sale. Sin munición de torpedo, la orden se anula.
 *  2. Ida (OUTBOUND) a la zona anterior a la del objetivo (destination, fijada al salir): marcha MISSION_THROTTLE,
 *     sensores en Pasivo, postquemadores y maniobras apagados y bloqueados, todas las armas bloqueadas salvo las
 *     bengalas. La computadora de tiro sigue rastreando (y el torpedo fijando) para atacar nada más llegar; la pista
 *     Objetivo sigue al objetivo (BattleStack.missionTargetId).
 *     Detectada (el enemigo llega a DETECTED_LEVEL sobre él o le disparan): marcha DETECTED_THROTTLE, puede encender
 *     postquemadores y maniobras, y solo el torpedo sigue bloqueado (combate mientras va). No fracasa.
 *  3. Ataque (ON_STATION, STRIKE_TICKS): se desbloquean todas las armas; las que tengan lista la pista del objetivo le
 *     disparan a él (preferencia sobre el daño esperado: TargetSelection.pickTarget) y las demás a otras pistas. Cumplida
 *     si el torpedo se lanza contra el objetivo (aunque lo intercepten); si no, no cumplida, pero vuelve igual.
 *  4. Vuelta (RETURNING) a su origen: empieza a marcha RETURN_THROTTLE con postquemadores y maniobras encendidos, con
 *     los controles libres (el jugador puede cambiarlos) y combatiendo.
 * Cancelar (orden Retirada en la ida o en destino): vuelve a su origen (MissionPhase.CANCELLED), sin el castigo de la
 * retirada y sin enfriamiento; no fracasa aunque le disparen. Enfriamiento COOLDOWN_TICKS desde que termina la vuelta.
 */
public final class Bombing {

    /** Código de la orden en el catálogo. No es "BOMBARD": esa es una orden antigua borrada. */
    public static final String ORDER_CODE = "BOMBING";
    /** Enfriamiento de la orden, desde que termina la misión (no si se cancela). */
    public static final int COOLDOWN_TICKS = 15;
    /** Ticks (UT) de ataque en destino. */
    public static final int STRIKE_TICKS = 1;
    /** Combustible mínimo para salir (%). */
    public static final double MIN_FUEL = 50;
    /** Nivel de inteligencia del enemigo a partir del cual el grupo ya no puede salir: Contacto (debe estar en Furtivo). */
    public static final IntelLevel EXPOSED_LEVEL = IntelLevel.CONTACT;
    /** Inteligencia mínima sobre el grupo enemigo para elegirlo como objetivo: Analizando. */
    public static final IntelLevel TARGET_MIN_LEVEL = IntelLevel.ANALYZING;
    /** Nivel de inteligencia del enemigo sobre el grupo que lo detecta en la ida. */
    public static final IntelLevel DETECTED_LEVEL = IntelLevel.CONTACT;
    /** Marcha de la ida sin detectar. */
    public static final int MISSION_THROTTLE = 50;
    /** Marcha de la ida tras ser detectada (y en el ataque). */
    public static final int DETECTED_THROTTLE = 100;
    /** Marcha con la que empieza la vuelta (con postquemadores y maniobras encendidos). */
    public static final int RETURN_THROTTLE = 100;
    /** Sensores durante la ida y el ataque: pasivos. */
    public static final SensorMode SENSOR_MODE = SensorMode.PASSIVE;
    /** Potencia de los sensores durante la ida y el ataque (en Pasivo no actúa). */
    public static final SensorPower SENSOR_POWER = SensorPower.LOW;
    /** Arma de la misión: el torpedo (la que hay que esperar, la que se bloquea al detectarla y la que cumple). */
    public static final String STRIKE_WEAPON_CODE = "TORPEDO";

    private Bombing() {
    }

    /** La orden es un bombardeo. */
    public static boolean is(OrderType type) {
        return type != null && type.getBehavior() == OrderBehavior.BOMBING;
    }

    // ---------- Estados ----------

    /** En la ida a la zona de ataque. */
    public static boolean outbound(BattleStack s) {
        return is(s.getMissionOrder()) && s.getMissionPhase() == MissionPhase.OUTBOUND;
    }

    /** En la zona de ataque: el tick en que ataca. */
    public static boolean striking(BattleStack s) {
        return is(s.getMissionOrder()) && s.getMissionPhase() == MissionPhase.ON_STATION;
    }

    /** En misión: en la ida o atacando (los controles los fija la misión). */
    public static boolean inMission(BattleStack s) {
        return outbound(s) || striking(s);
    }

    /** El enemigo lo ha detectado en la ida (BattleStack.missionDetectedAtTurn). */
    public static boolean detected(BattleStack s) {
        return s.getMissionDetectedAtTurn() != null;
    }

    /** Los controles del grupo los fija la misión (ida y ataque). */
    public static boolean controlsLocked(BattleStack s) {
        return inMission(s);
    }

    /** Con los controles fijados, el jugador puede encender o apagar postquemadores y maniobras: tras ser detectada. */
    public static boolean afterburnersAllowed(BattleStack s) {
        return outbound(s) && detected(s);
    }

    // ---------- Armas ----------

    /** Es el arma de la misión (el torpedo). */
    public static boolean isStrikeWeapon(Weapon w) {
        return w != null && STRIKE_WEAPON_CODE.equals(w.getCode());
    }

    /** Ranura del arma de la misión en el armamento de la clase, o null si no la lleva. */
    public static ShipClassWeapon strikeSlot(List<ShipClassWeapon> loadout) {
        return loadout.stream().filter(w -> isStrikeWeapon(w.getWeapon())).findFirst().orElse(null);
    }

    /** Todas las armas bloqueadas (salvo las bengalas): en la ida sin detectar. */
    public static boolean allWeaponsLocked(BattleStack s) {
        return outbound(s) && !detected(s);
    }

    /** Esta arma bloqueada aunque las demás disparen: el torpedo en la ida detectada. */
    public static boolean weaponLocked(BattleStack s, Weapon w) {
        return outbound(s) && detected(s) && isStrikeWeapon(w);
    }

    /** El torpedo puede disparar en este tick: recargado (sin esperar su cadencia) y con munición en el cargador. */
    public static boolean torpedoReady(BattleStack s, ShipClassWeapon slot, int turn) {
        return slot != null && s.readyAt(slot.getSlot()) <= turn && Ammo.loaded(s, slot.getSlot());
    }

    /** No queda munición de torpedo (ni cargador ni reserva): la misión no puede salir. */
    public static boolean torpedoDry(BattleStack s, ShipClassWeapon slot) {
        return slot == null || Ammo.dry(s, slot.getSlot());
    }

    // ---------- Requisitos ----------

    /** El enemigo no lo ve: su inteligencia sobre el grupo no llega a Contacto (exposición en Furtivo). */
    public static boolean hidden(double exposure) {
        return !IntelLevel.reached(exposure, EXPOSED_LEVEL);
    }

    /** Le queda el combustible mínimo para salir. */
    public static boolean enoughFuel(BattleStack s) {
        return s.getFuel() >= MIN_FUEL - 1e-9;
    }

    /** Se puede elegir como objetivo un grupo enemigo vivo con esta inteligencia sobre él. */
    public static boolean validTarget(BattleStack target, double intel) {
        return target != null && target.getShipCount() > 0 && IntelLevel.reached(intel, TARGET_MIN_LEVEL);
    }

    // ---------- Destino ----------

    /**
     * Zona de ataque: la anterior a la del objetivo (una hacia el propio lado). Si queda detrás de la del grupo (el
     * objetivo está en su zona o detrás), la del grupo: ataca sin viajar.
     */
    public static int destination(BattleStack s, int targetZone) {
        SideRole role = s.getSide().getSideRole();
        int zone = BattleRules.destinationZone(role, targetZone, -1);
        if (!BattleRules.isValidZone(zone)) {
            zone = targetZone;
        }
        return BattleRules.depth(role, zone) < BattleRules.depth(role, s.getZoneIndex()) ? s.getZoneIndex() : zone;
    }

    // ---------- Controles ----------

    /** Marcha que fija la misión: MISSION_THROTTLE en la ida; DETECTED_THROTTLE si la han detectado o ataca. 0 si no. */
    public static int throttle(BattleStack s) {
        if (striking(s) || (outbound(s) && detected(s))) {
            return DETECTED_THROTTLE;
        }
        return outbound(s) ? MISSION_THROTTLE : 0;
    }

    /** Cancelada por el jugador: vuelve a su origen sin castigo, con los controles y las armas libres y sin enfriamiento. */
    public static boolean cancelled(BattleStack s) {
        return is(s.getMissionOrder()) && MissionLifecycle.cancelled(s);
    }

    /** Detectada en la ida: lo guarda (la marcha pasa a DETECTED_THROTTLE: Afterburners.retime rehace el viaje). */
    public static void markDetected(BattleStack s, int turn) {
        if (outbound(s) && !detected(s)) {
            s.setMissionDetectedAtTurn(turn);
        }
    }

    /**
     * Detectada en la ida (markDetected): combate (solo el torpedo sigue bloqueado), sube a su marcha de detectado y
     * recorre lo que le queda a esa velocidad.
     */
    public static void onDetected(BattleStack s, int currentTurn, ZoneGeometry geometry) {
        if (!outbound(s) || detected(s)) {
            return;
        }
        markDetected(s, currentTurn);
        s.setStatus(StackStatus.ON_MISSION);
        Afterburners.retime(s, currentTurn, geometry);
    }

    /** Empieza la vuelta: marcha RETURN_THROTTLE con postquemadores y maniobras encendidos, ya en manos del jugador. */
    public static void startReturn(BattleStack s) {
        s.setThrottle(RETURN_THROTTLE);
        s.setAfterburners(true);
        s.setEmergencyManeuvers(true);
        s.setMissionTargetId(null);
        s.setMissionDetectedAtTurn(null);
    }

    // ---------- Tras el combate ----------

    /** Qué le pasa a un grupo tras el combate del tick. */
    public enum Outcome { NONE, DETECTED }

    /**
     * En la ida sin detectar: detectada si el enemigo llega a DETECTED_LEVEL sobre él o le disparan.
     *
     * @param enemyIntel inteligencia del enemigo sobre el grupo al terminar el tick
     * @param attacked   alguna arma enemiga le disparó este tick (también misiles, aunque los derriben)
     */
    public static Outcome outcome(BattleStack s, double enemyIntel, boolean attacked) {
        if (outbound(s) && !detected(s) && (attacked || IntelLevel.reached(enemyIntel, DETECTED_LEVEL))) {
            return Outcome.DETECTED;
        }
        return Outcome.NONE;
    }
}
