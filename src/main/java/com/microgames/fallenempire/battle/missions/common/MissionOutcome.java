package com.microgames.fallenempire.battle.missions.common;

import com.microgames.fallenempire.battle.entities.OrderType;

/**
 * Qué pasó con una misión al avanzar un turno.
 * finishedOrder: la orden que terminó con normalidad (para aplicar su cooldown); null si fue una misión cancelada.
 */
public record MissionOutcome(Kind kind, OrderType finishedOrder) {

    public enum Kind { NONE, ARRIVED, RETURN_STARTED, FINISHED }

    static MissionOutcome none() { return new MissionOutcome(Kind.NONE, null); }
    static MissionOutcome arrived() { return new MissionOutcome(Kind.ARRIVED, null); }
    static MissionOutcome returnStarted() { return new MissionOutcome(Kind.RETURN_STARTED, null); }
    static MissionOutcome finished(OrderType order) { return new MissionOutcome(Kind.FINISHED, order); }
}
