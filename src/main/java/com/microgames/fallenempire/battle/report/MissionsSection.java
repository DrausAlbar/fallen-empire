package com.microgames.fallenempire.battle.report;

import java.util.ArrayList;
import java.util.List;

import com.microgames.fallenempire.battle.entities.OrderSource;
import com.microgames.fallenempire.battle.entities.SideRole;
import com.microgames.fallenempire.battle.maneuvers.ManeuverEvent;
import com.microgames.fallenempire.battle.report.RoundReport.MissionLine;
import com.microgames.fallenempire.battle.report.RoundReport.OrderEntry;
import com.microgames.fallenempire.battle.services.BattleTurnLogData;

/**
 * Misiones y órdenes de los grupos propios (las del enemigo no se ven): misiones cumplidas, fallidas, canceladas o
 * anuladas, con su motivo y su consecuencia; las órdenes que dio el jugador y las que no se pudieron cumplir.
 */
final class MissionsSection {

    static final String OK = "mission-ok";
    static final String FAIL = "mission-fail";
    static final String CANCEL = "mission-cancel";

    /** Nombre de la misión de bombardeo si el grupo ya no la lleva. */
    private static final String BOMBING = "Bombardeo";
    /** Nombre genérico de una misión si el grupo ya no la lleva. */
    private static final String MISSION = "Misión";
    /** Orden de quien sigue con su misión (no es una orden nueva). */
    private static final String CONTINUE = "CONTINUE";

    private MissionsSection() {
    }

    /** Resultado, motivo, consecuencia y tipo de cada maniobra que cierra una misión. */
    private record Outcome(String outcome, String reason, String consequence, String kind, boolean bombing) {
    }

    /** Cómo termina una misión según la maniobra; null si la maniobra no cierra ninguna. */
    static Outcome outcome(ManeuverEvent.Type type) {
        return switch (type) {
            case MISSION_ENDED -> new Outcome("Cumplida", "Ha completado su misión", "Queda libre para nuevas órdenes",
                    OK, false);
            case BOMBING_STRUCK -> new Outcome("Cumplida", "Ha lanzado el torpedo a su objetivo",
                    "Emprende el regreso", OK, true);
            case MISSION_FAILED -> new Outcome("Fallida", "Le han atacado durante la misión",
                    "Se retira con castigo", FAIL, false);
            case BOMBING_MISSED -> new Outcome("Fallida", "No ha logrado lanzar el torpedo a su objetivo",
                    "Vuelve a su origen", FAIL, true);
            case MISSION_ABORTED -> new Outcome("Cancelada", "El enemigo lo ha detectado", "Vuelve a su origen",
                    CANCEL, false);
            case MISSION_CANCELLED -> new Outcome("Cancelada", "La has cancelado", "Se repliega", CANCEL, false);
            case BOMBING_CANCELLED -> new Outcome("Cancelada", "La has cancelado", "Vuelve a su origen sin castigo",
                    CANCEL, true);
            case BOMBING_NO_TORPEDO -> new Outcome("Anulada", "Sin munición de torpedo", "No sale a bombardear",
                    FAIL, true);
            default -> null;
        };
    }

    /** Misiones propias que terminan (o se anulan) en el UT. */
    static List<MissionLine> missions(TickInput in, SideRole viewer) {
        List<MissionLine> lines = new ArrayList<>();
        for (ManeuverEvent m : in.maneuvers()) {
            Outcome o = outcome(m.type());
            ReportStack s = in.stacks().get(m.stackId());
            if (o == null || s == null || !ReportIntel.own(s, viewer)) {
                continue;
            }
            String mission = s.mission() != null ? s.mission() : (o.bombing() ? BOMBING : MISSION);
            lines.add(new MissionLine(in.turn(), s.name(), mission, o.outcome(), o.reason(), o.consequence(),
                    o.kind()));
        }
        return lines;
    }

    /** Órdenes propias del UT: las que dio el jugador y las rechazadas, con el motivo. */
    static List<OrderEntry> orders(TickInput in, SideRole viewer) {
        List<OrderEntry> lines = new ArrayList<>();
        for (BattleTurnLogData.OrderLine o : in.orders()) {
            ReportStack s = in.stacks().get(o.stackId());
            if (s == null || !ReportIntel.own(s, viewer)) {
                continue;
            }
            if (o.rejected() != null) {
                lines.add(new OrderEntry(in.turn(), s.name(), null, ReportTexts.rejection(o.rejected())));
            } else if (OrderSource.PLAYER.name().equals(o.source()) && !CONTINUE.equals(o.order())) {
                String name = in.orderName(o.order()) + (o.percent() < 100 ? " (" + o.percent() + " %)" : "");
                lines.add(new OrderEntry(in.turn(), s.name(), name, null));
            }
        }
        return lines;
    }
}
