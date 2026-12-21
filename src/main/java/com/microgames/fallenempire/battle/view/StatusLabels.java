package com.microgames.fallenempire.battle.view;

import java.util.Map;

import com.microgames.fallenempire.battle.entities.BattleOrder;
import com.microgames.fallenempire.battle.entities.BattleStack;
import com.microgames.fallenempire.battle.entities.MissionPhase;
import com.microgames.fallenempire.battle.entities.OrderBehavior;
import com.microgames.fallenempire.battle.entities.StackStatus;
import com.microgames.fallenempire.battle.mechanics.movement.Throttle;
import com.microgames.fallenempire.battle.mechanics.propulsion.Afterburners;
import com.microgames.fallenempire.battle.rules.GroupNames;
import com.microgames.fallenempire.battle.rules.ZoneNames;

/**
 * Textos del estado de un grupo propio: estado y su color (en posición, en misión, volviendo...), fase de la misión,
 * orden dada para la próxima UT y el aviso de marcha cuando una orden o los postquemadores la fijan.
 */
public final class StatusLabels {

    private StatusLabels() {
    }

    /**
     * Estado del grupo para el color: en posición, en misión (ida en avance o en destino), en tránsito (ida),
     * volviendo (regreso normal de una misión), replegándose (repliegue controlado, combatiendo) o en retirada
     * (misión cancelada o fracasada, sin disparar).
     */
    private static String statusKind(BattleStack s) {
        if (s.getMissionPhase() == MissionPhase.CANCELLED) {
            return "cancelled";
        }
        if (s.getMissionPhase() == MissionPhase.RETURNING) {
            if (s.getMissionOrder() != null) {
                return "returning";
            }
            return s.getStatus() == StackStatus.ON_MISSION ? "fallback" : "retreat";
        }
        return switch (s.getStatus()) {
            case IN_POSITION -> "position";
            case ON_MISSION -> "mission";
            default -> "transit";
        };
    }

    /** Estado del grupo y, si tiene una misión en curso, su orden: "En misión: Avance", "Volviendo: Reconocimiento"... */
    private static String statusLabel(BattleStack s) {
        String base = switch (statusKind(s)) {
            case "position" -> "En posición";
            case "mission" -> "En misión";
            case "returning" -> "Volviendo";
            case "fallback" -> "Replegándose";
            case "retreat" -> "En retirada";
            case "cancelled" -> "Misión cancelada";
            default -> "En tránsito";
        };
        return s.getMissionOrder() != null ? base + ": " + s.getMissionOrder().getName() : base;
    }

    /**
     * Estado que se muestra: con una orden dada para el próximo turno (o si otro grupo va a reforzarlo) ya no está
     * esperando órdenes, así que sale "Orden: Avance" o "Recibe refuerzos de CL-4" en su propio color; si no, su estado.
     */
    public static String shownStatusKind(BattleStack s, BattleOrder given, String reinforcer) {
        return given != null || reinforcer != null ? "ordered" : statusKind(s);
    }

    /** Texto del estado que se muestra (ver shownStatusKind). */
    public static String shownStatusLabel(BattleStack s, BattleOrder given, String reinforcer) {
        if (reinforcer != null) {
            return reinforcer;   // "Recibe refuerzos de CL-4" o "Recibe energía de AP-1"
        }
        if (given != null) {
            return "Orden: " + given.getOrderType().getName();
        }
        return statusLabel(s);
    }

    /** Fase de la misión en curso: "en camino, llega en la UT 12"; null sin misión. */
    public static String missionLabel(BattleStack s) {
        return switch (s.getMissionPhase()) {
            case NONE -> null;
            // la orden ya sale en el estado (statusLabel): aquí solo la fase
            case OUTBOUND -> "en camino, llega en la UT " + s.getArrivesAtTurn();
            case ON_STATION -> "en destino hasta la UT " + (s.getReturnAtTurn() != null ? s.getReturnAtTurn() - 1 : s.getArrivesAtTurn());
            case RETURNING -> (s.getMissionOrder() == null ? "" : "de vuelta, ") + "llega en la UT " + s.getArrivesAtTurn();
            case CANCELLED -> "vuelve a su origen, llega en la UT " + s.getArrivesAtTurn();
        };
    }

    /**
     * Texto de la orden de este turno. Un refuerzo ocupa a los dos grupos: el que se une muestra a quién refuerza y el
     * que lo recibe, de quién (no admite otras órdenes).
     */
    public static String givenOrderLabel(BattleStack s, BattleOrder g, Map<Long, String> reinforcedBy,
                                          Map<Integer, String> zoneNames) {
        String receiving = reinforcedBy.get(s.getId());
        if (receiving != null) {
            return receiving;
        }
        if (g == null) {
            return null;
        }
        String label = g.getOrderType().getName();
        if (g.getOrderType().getBehavior() == OrderBehavior.REINFORCE && g.getTargetStack() != null) {
            return label + " a " + GroupNames.own(g.getTargetStack());
        }
        if (g.getTargetZone() != null) {
            return label + " hacia " + ZoneNames.shortName(zoneNames.getOrDefault(g.getTargetZone(), "Zona " + g.getTargetZone()));
        }
        return label;
    }

    /** Aviso si una orden fija la marcha: al terminar, el grupo vuelve a la elegida. */
    public static String throttleNote(BattleStack s) {
        if (Afterburners.manualAfterburners(s)) {
            return "Postquemadores encendidos: la marcha no cuenta hasta que los apagues o se acabe el combustible.";
        }
        if (Afterburners.afterburnersOn(s)) {
            return "Postquemadores encendidos por la orden en curso; al terminar vuelve a la marcha elegida.";
        }
        if (Afterburners.afterburnersWanted(s)) {
            return "Sin combustible: los postquemadores no se encienden y va a su velocidad normal.";
        }
        if (Throttle.throttle(s) != s.getThrottle()) {
            return "La orden en curso fija la marcha; al terminar vuelve a la elegida.";
        }
        return null;
    }
}
