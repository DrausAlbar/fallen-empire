package com.microgames.fallenempire.battle.missions.common;

import com.microgames.fallenempire.battle.entities.BattleStack;
import com.microgames.fallenempire.battle.entities.SensorMode;
import com.microgames.fallenempire.battle.entities.SensorPower;
import com.microgames.fallenempire.battle.entities.SensorSweep;
import com.microgames.fallenempire.battle.missions.Mission;
import com.microgames.fallenempire.battle.missions.MissionRegistry;
import com.microgames.fallenempire.battle.missions.common.MissionRules;

/**
 * Controles del grupo que fija su misión (marcha, sensores, postquemadores y maniobras de emergencia): junta las reglas
 * de cada misión (Mission, por MissionRegistry) y la misión cancelada, común a todas (MissionRules). El jugador no puede tocar un control
 * fijado; al terminar la misión (cumplida o no) quedan libres. Pura.
 */
public final class MissionControls {

    private MissionControls() {
    }

    /** Los controles los fija la misión: reconocimiento en misión, bombardeo en la ida o atacando, o misión cancelada. */
    public static boolean controlsLocked(BattleStack s) {
        return MissionRegistry.of(s).controlsLocked(s) || MissionRules.cancelledPenalized(s);
    }

    /** El jugador no puede encender ni apagar postquemadores ni maniobras (el bombardeo detectado sí puede). */
    public static boolean afterburnersLocked(BattleStack s) {
        return controlsLocked(s) && !MissionRegistry.of(s).afterburnersAllowed(s);
    }

    /** Modo de sensores que cuenta: el que fija la misión o, sin misión, el del jugador. */
    public static SensorMode sensorMode(BattleStack s) {
        Mission m = MissionRegistry.of(s);
        if (m.controlsLocked(s)) {
            return m.sensorMode(s);
        }
        return MissionRules.cancelledPenalized(s) ? MissionRules.CANCELLED_SENSOR_MODE
                : SensorMode.orDefault(s.getSensorMode());
    }

    /** Potencia de los sensores que cuenta: la que fija la misión o, sin misión, la del jugador. */
    public static SensorPower sensorPower(BattleStack s) {
        Mission m = MissionRegistry.of(s);
        if (m.controlsLocked(s)) {
            return m.sensorPower(s);
        }
        return MissionRules.cancelledPenalized(s) ? MissionRules.CANCELLED_SENSOR_POWER
                : SensorPower.orDefault(s.getSensorPower());
    }

    /** Barrido que cuenta: el que fija la misión o, sin misión, el del jugador. */
    public static SensorSweep sensorSweep(BattleStack s) {
        return MissionRegistry.of(s).sensorSweep(s);
    }
}
