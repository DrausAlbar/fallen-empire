package com.microgames.fallenempire.battle.maneuvers;

import com.microgames.fallenempire.battle.entities.BattleStack;
import com.microgames.fallenempire.battle.entities.SensorMode;
import com.microgames.fallenempire.battle.entities.SensorPower;
import com.microgames.fallenempire.battle.entities.SensorSweep;

/**
 * Controles del grupo que fija su misión (marcha, sensores, postquemadores y maniobras de emergencia): junta las reglas
 * de cada misión (Reconnaissance, Bombing) y la misión cancelada, común a todas. El jugador no puede tocar un control
 * fijado; al terminar la misión (cumplida o no) quedan libres. Pura.
 */
public final class MissionControls {

    private MissionControls() {
    }

    /** Los controles los fija la misión: reconocimiento en misión, bombardeo en la ida o atacando, o misión cancelada. */
    public static boolean controlsLocked(BattleStack s) {
        return Reconnaissance.controlsLocked(s) || Bombing.controlsLocked(s);
    }

    /** El jugador no puede encender ni apagar postquemadores ni maniobras (el bombardeo detectado sí puede). */
    public static boolean afterburnersLocked(BattleStack s) {
        return controlsLocked(s) && !Bombing.afterburnersAllowed(s);
    }

    /** Modo de sensores que cuenta: el que fija la misión o, sin misión, el del jugador. */
    public static SensorMode sensorMode(BattleStack s) {
        return Bombing.controlsLocked(s) ? Bombing.SENSOR_MODE : Reconnaissance.sensorMode(s);
    }

    /** Potencia de los sensores que cuenta: la que fija la misión o, sin misión, la del jugador. */
    public static SensorPower sensorPower(BattleStack s) {
        return Bombing.controlsLocked(s) ? Bombing.SENSOR_POWER : Reconnaissance.sensorPower(s);
    }

    /** Barrido que cuenta: el que fija la misión o, sin misión, el del jugador. */
    public static SensorSweep sensorSweep(BattleStack s) {
        return Reconnaissance.sensorSweep(s);
    }
}
