package com.microgames.fallenempire.battle.missions.common;

import com.microgames.fallenempire.battle.entities.BattleStack;
import com.microgames.fallenempire.battle.entities.SensorMode;
import com.microgames.fallenempire.battle.entities.SensorPower;
import com.microgames.fallenempire.battle.missions.common.MissionLifecycle;
import com.microgames.fallenempire.battle.missions.MissionRegistry;

/**
 * Reglas comunes a todas las misiones. Misión cancelada (MissionLifecycle.cancelled): vuelve a su origen con los
 * controles fijados (sensores en Pasivo a potencia Baja) y las armas bloqueadas, salvo que su misión diga que
 * cancelarla no se castiga (Mission.cancelPenalized: el bombardeo vuelve libre).
 */
public final class MissionRules {

    /** Modo de sensores de la vuelta de una misión cancelada. */
    public static final SensorMode CANCELLED_SENSOR_MODE = SensorMode.PASSIVE;
    /** Potencia de sensores de la vuelta de una misión cancelada. */
    public static final SensorPower CANCELLED_SENSOR_POWER = SensorPower.LOW;

    private MissionRules() {
    }

    /** Misión cancelada con castigo: controles fijados y armas bloqueadas en la vuelta; si le disparan, fracasa. */
    public static boolean cancelledPenalized(BattleStack s) {
        return MissionLifecycle.cancelled(s) && MissionRegistry.of(s).cancelPenalized();
    }

    /** Misión cancelada sin castigo (el bombardeo): vuelve libre y sin enfriamiento. */
    public static boolean cancelledWithoutPenalty(BattleStack s) {
        return MissionLifecycle.cancelled(s) && !MissionRegistry.of(s).cancelPenalized();
    }
}
