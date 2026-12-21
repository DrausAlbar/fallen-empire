package com.microgames.fallenempire.battle.missions;

import java.util.List;

import com.microgames.fallenempire.battle.entities.BattleStack;
import com.microgames.fallenempire.battle.entities.OrderBehavior;
import com.microgames.fallenempire.battle.entities.OrderType;
import com.microgames.fallenempire.battle.missions.bombing.BombingMission;
import com.microgames.fallenempire.battle.missions.reconnaissance.ReconnaissanceMission;

/**
 * Las misiones del juego, en una lista fija (sin Spring: el combate sigue siendo puro). Una misión nueva se añade a
 * ALL. La de un grupo sale del comportamiento de su orden de misión (BattleStack.missionOrder).
 */
public final class MissionRegistry {

    /** Sin misión (o una orden sin reglas de misión): todos los ganchos por defecto. */
    public static final Mission NONE = () -> null;

    public static final List<Mission> ALL = List.of(new ReconnaissanceMission(), new BombingMission());

    private MissionRegistry() {
    }

    /** La misión del grupo, o NONE. */
    public static Mission of(BattleStack s) {
        return of(s.getMissionOrder());
    }

    /** La misión de una orden, o NONE. */
    public static Mission of(OrderType type) {
        OrderBehavior behavior = type == null ? null : type.getBehavior();
        if (behavior == null) {
            return NONE;
        }
        for (Mission m : ALL) {
            if (m.behavior() == behavior) {
                return m;
            }
        }
        return NONE;
    }
}
