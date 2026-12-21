package com.microgames.fallenempire.battle.mechanics.sensors;

import com.microgames.fallenempire.battle.combat.IntelFormulas;
import com.microgames.fallenempire.battle.entities.BattleStack;
import com.microgames.fallenempire.battle.entities.SensorMode;
import com.microgames.fallenempire.battle.entities.SensorPower;
import com.microgames.fallenempire.battle.entities.ShipClass;

/**
 * Potencia efectiva de los sensores de un grupo (IntelFormulas.powerFactor): la de su sensor × el ajuste elegido; solo
 * actúa en Activo (SensorMode.powered): en Pasivo, ×1.
 */
public final class SensorPowerFormula {

    private SensorPowerFormula() {
    }

    /** Potencia efectiva del grupo con ese modo y ajuste. */
    public static double effective(BattleStack s, SensorMode mode, SensorPower power) {
        return effective(s.getShipClass(), mode, power);
    }

    /** Lo mismo para una clase (tarjeta del grupo y muestras de la herramienta). */
    public static double effective(ShipClass c, SensorMode mode, SensorPower power) {
        if (!SensorMode.orDefault(mode).powered()) {
            return 1.0;   // en Pasivo la potencia no actúa: ni la del sensor ni el ajuste
        }
        return IntelFormulas.powerFactor(c.getSensorPower(), SensorPower.orDefault(power).factor());
    }
}
