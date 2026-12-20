package com.microgames.fallenempire.battle.objective;

import java.util.List;

import com.microgames.fallenempire.battle.entities.BattleSide;
import com.microgames.fallenempire.battle.entities.SideRole;

/**
 * Toma del objetivo. El bando que va por delante en la zona sin controlarla cuenta los ticks seguidos desde
 * BattleSide.objectiveLeadSince; al llegar a captureTicks (ObjectiveSettings) la toma y el rival la pierde. Si deja de
 * ir por delante (lo alcanzan, lo superan o se va), la cuenta vuelve a empezar. Quien ya la controla no cuenta nada.
 */
public final class Capture {

    private Capture() {
    }

    /** Actualiza la cuenta de los dos bandos en este tick; devuelve el bando que toma el control, o null. */
    public static SideRole update(List<BattleSide> sides, SideRole leader, int tick, int captureTicks) {
        BattleSide taker = null;
        for (BattleSide side : sides) {
            boolean counting = side.getSideRole() == leader && !side.isObjectiveHeld();
            if (!counting) {
                side.setObjectiveLeadSince(null);
                continue;
            }
            if (side.getObjectiveLeadSince() == null) {
                side.setObjectiveLeadSince(tick);
            }
            if (ticksLeading(side, tick) >= captureTicks) {
                taker = side;
            }
        }
        if (taker == null) {
            return null;
        }
        for (BattleSide side : sides) {
            side.setObjectiveHeld(side == taker);
            side.setObjectiveLeadSince(null);
        }
        return taker.getSideRole();
    }

    /** Ticks seguidos que lleva por delante, contando el dado (0 si no cuenta). */
    public static int ticksLeading(BattleSide side, int tick) {
        Integer since = side.getObjectiveLeadSince();
        return since == null ? 0 : Math.max(0, tick - since + 1);
    }

    /** Ticks que le faltan para tomarla tras el último tick resuelto (null si no la está tomando). */
    public static Integer ticksToCapture(BattleSide side, int lastTick, int captureTicks) {
        if (side.getObjectiveLeadSince() == null || side.isObjectiveHeld()) {
            return null;
        }
        return Math.max(1, captureTicks - ticksLeading(side, lastTick));
    }
}
