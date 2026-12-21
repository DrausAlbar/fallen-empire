package com.microgames.fallenempire.battle.missions;

import com.microgames.fallenempire.battle.entities.BattleStack;
import com.microgames.fallenempire.battle.entities.OrderBehavior;
import com.microgames.fallenempire.battle.entities.SensorMode;
import com.microgames.fallenempire.battle.entities.SensorPower;
import com.microgames.fallenempire.battle.entities.SensorSweep;
import com.microgames.fallenempire.battle.entities.Weapon;

/**
 * Una misión (OrderType con su OrderBehavior): lo que decide sobre el grupo que la lleva. Las mecánicas preguntan a la
 * misión del grupo (MissionRegistry.of) en vez de a cada misión por su nombre. Todos los ganchos tienen un valor por
 * defecto, el de un grupo sin misión: una misión nueva solo cambia los suyos.
 * <p>
 * Lo común a todas (misión cancelada) está en missions.common.MissionRules.
 */
public interface Mission {

    /** El comportamiento de las órdenes de esta misión (null: sin misión). */
    OrderBehavior behavior();

    /** Las armas del grupo no pueden disparar por la misión (salvo para devolver el fuego: returnsFire). */
    default boolean weaponsLocked(BattleStack s) {
        return false;
    }

    /** Esta arma no puede disparar aunque el grupo sí combata. */
    default boolean weaponLocked(BattleStack s, Weapon w) {
        return false;
    }

    /** Con las armas bloqueadas, devuelve el fuego en el mismo tick en que le disparan. */
    default boolean returnsFire(BattleStack s) {
        return false;
    }

    /** Su computadora de tiro sigue las pistas aunque no dispare. */
    default boolean keepsTracking(BattleStack s) {
        return returnsFire(s);
    }

    /** La misión fija los controles del grupo (marcha, sensores, postquemadores y maniobras). */
    default boolean controlsLocked(BattleStack s) {
        return false;
    }

    /** Con los controles fijados, el jugador puede encender o apagar postquemadores y maniobras. */
    default boolean afterburnersAllowed(BattleStack s) {
        return false;
    }

    /** Modo de sensores que fija la misión mientras controlsLocked. */
    default SensorMode sensorMode(BattleStack s) {
        return SensorMode.orDefault(s.getSensorMode());
    }

    /** Potencia de sensores que fija la misión mientras controlsLocked. */
    default SensorPower sensorPower(BattleStack s) {
        return SensorPower.orDefault(s.getSensorPower());
    }

    /** Barrido que cuenta (la misión puede fijarlo aunque no fije los demás controles). */
    default SensorSweep sensorSweep(BattleStack s) {
        return s.getSensorSweep();
    }

    /** Marcha que fija la misión ahora (0: ninguna; manda la del grupo o la de la orden: Throttle.throttle). */
    default int throttle(BattleStack s) {
        return 0;
    }

    /**
     * Sus armas disparan primero al objetivo de la misión (BattleStack.missionTargetId) si pueden alcanzarlo
     * (TargetSelection).
     */
    default boolean firesAtObjective(BattleStack s) {
        return false;
    }

    /** La fijación de sus misiles y torpedos va al objetivo de la misión, si está a tiro (TrackingPhase). */
    default boolean locksOnObjective(BattleStack s) {
        return false;
    }

    /** Cancelarla se castiga: controles y armas bloqueados en la vuelta (MissionRules.cancelledPenalized). */
    default boolean cancelPenalized() {
        return true;
    }
}
