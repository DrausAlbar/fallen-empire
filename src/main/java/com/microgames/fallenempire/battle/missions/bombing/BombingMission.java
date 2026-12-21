package com.microgames.fallenempire.battle.missions.bombing;

import com.microgames.fallenempire.battle.entities.BattleStack;
import com.microgames.fallenempire.battle.entities.OrderBehavior;
import com.microgames.fallenempire.battle.entities.SensorMode;
import com.microgames.fallenempire.battle.entities.SensorPower;
import com.microgames.fallenempire.battle.entities.Weapon;
import com.microgames.fallenempire.battle.missions.bombing.Bombing;
import com.microgames.fallenempire.battle.missions.Mission;

/** Misión de bombardeo (caza pesado). Las reglas están en Bombing. */
public final class BombingMission implements Mission {

    @Override
    public OrderBehavior behavior() {
        return OrderBehavior.BOMBING;
    }

    /** En la ida sin detectar, todas (salvo las bengalas). */
    @Override
    public boolean weaponsLocked(BattleStack s) {
        return Bombing.allWeaponsLocked(s);
    }

    /** El torpedo en la ida detectada. */
    @Override
    public boolean weaponLocked(BattleStack s, Weapon w) {
        return Bombing.weaponLocked(s, w);
    }

    /** En la ida sigue las pistas para atacar al llegar. */
    @Override
    public boolean keepsTracking(BattleStack s) {
        return Bombing.outbound(s);
    }

    @Override
    public boolean controlsLocked(BattleStack s) {
        return Bombing.controlsLocked(s);
    }

    @Override
    public boolean afterburnersAllowed(BattleStack s) {
        return Bombing.afterburnersAllowed(s);
    }

    @Override
    public SensorMode sensorMode(BattleStack s) {
        return Bombing.SENSOR_MODE;
    }

    @Override
    public SensorPower sensorPower(BattleStack s) {
        return Bombing.SENSOR_POWER;
    }

    /** Cancelado vuelve sin castigo, con los controles y las armas libres. */
    @Override
    public boolean cancelPenalized() {
        return false;
    }
}
