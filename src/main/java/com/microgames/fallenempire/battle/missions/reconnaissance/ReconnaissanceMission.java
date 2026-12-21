package com.microgames.fallenempire.battle.missions.reconnaissance;

import com.microgames.fallenempire.battle.entities.BattleStack;
import com.microgames.fallenempire.battle.entities.OrderBehavior;
import com.microgames.fallenempire.battle.entities.SensorMode;
import com.microgames.fallenempire.battle.entities.SensorPower;
import com.microgames.fallenempire.battle.entities.SensorSweep;
import com.microgames.fallenempire.battle.missions.reconnaissance.Reconnaissance;
import com.microgames.fallenempire.battle.missions.Mission;

/** Misión de reconocimiento (caza ligero). Las reglas están en Reconnaissance. */
public final class ReconnaissanceMission implements Mission {

    @Override
    public OrderBehavior behavior() {
        return OrderBehavior.RECONNAISSANCE;
    }

    /** En misión y en la vuelta tras cumplir (sigiloso: controles libres, armas no). */
    @Override
    public boolean weaponsLocked(BattleStack s) {
        return Reconnaissance.inMission(s) || Reconnaissance.successReturn(s);
    }

    @Override
    public boolean returnsFire(BattleStack s) {
        return Reconnaissance.inMission(s);
    }

    @Override
    public boolean controlsLocked(BattleStack s) {
        return Reconnaissance.inMission(s);
    }

    /** Pasivo en la ida; en destino, el elegido en la orden. */
    @Override
    public SensorMode sensorMode(BattleStack s) {
        return Reconnaissance.onStation(s) ? s.getReconSensorMode() : Reconnaissance.TRAVEL_SENSOR_MODE;
    }

    @Override
    public SensorPower sensorPower(BattleStack s) {
        return Reconnaissance.SENSOR_POWER;
    }

    @Override
    public SensorSweep sensorSweep(BattleStack s) {
        return Reconnaissance.sensorSweep(s);
    }
}
