package com.microgames.fallenempire.battle.services;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.microgames.fallenempire.battle.combat.TurnReport;
import com.microgames.fallenempire.battle.entities.BattleEndReason;
import com.microgames.fallenempire.battle.entities.SideRole;
import com.microgames.fallenempire.battle.maneuvers.ManeuverEvent;
import com.microgames.fallenempire.battle.orders.OrderRejection;

/**
 * Convierte el informe de un turno en líneas de texto para UN bando. Pura (sin BD).
 * De lo propio se cuenta el detalle; del enemigo solo lo que se nota (disparos recibidos, grupos alcanzados
 * o destruidos), sin cifras de sus naves.
 */
public final class TurnSummaryBuilder {

    /** Lo mínimo de un grupo que hace falta para redactar (se toma antes de borrar los grupos destruidos). */
    public record StackInfo(SideRole role, String className) {
    }

    private TurnSummaryBuilder() {
    }

    public static List<String> build(SideRole viewer, Map<Long, StackInfo> stacks,
                                     Map<String, String> orderNames, BattleTurnLogData data) {
        List<String> lines = new ArrayList<>();

        // ---------- Órdenes propias ----------
        for (BattleTurnLogData.OrderLine o : data.orders()) {
            StackInfo s = stacks.get(o.stackId());
            if (s == null || s.role() != viewer) {
                continue;
            }
            String who = label(o.stackId(), s);
            boolean idle = "CONTINUE".equals(o.order()) || "HOLD".equals(o.order());
            if (!idle) {
                lines.add(who + ": " + orderNames.getOrDefault(o.order(), o.order()) + " (" + o.percent() + " %).");
            }
            if (o.rejected() != null) {
                lines.add(who + ": no se pudo ejecutar la orden pedida. " + rejectionText(o.rejected()));
            }
        }

        // ---------- Maniobras propias ----------
        for (ManeuverEvent m : data.maneuvers()) {
            if (m.type() == ManeuverEvent.Type.REINFORCED) {
                StackInfo receptor = stacks.get(m.otherStackId());
                if (receptor != null && receptor.role() == viewer) {
                    lines.add("Un grupo se unió a " + label(m.otherStackId(), receptor) + ".");
                }
                continue;
            }
            StackInfo s = stacks.get(m.stackId());
            if (s == null || s.role() != viewer) {
                continue;
            }
            String who = label(m.stackId(), s);
            switch (m.type()) {
                case SPLIT -> lines.add(who + " se dividió; una parte sale a cumplir la orden.");
                case ARRIVED -> lines.add(who + " llegó a su destino.");
                case RETURN_STARTED -> lines.add(who + " emprende el regreso.");
                case MISSION_ENDED -> lines.add(who + " completó su misión.");
                case MISSION_CANCELLED -> lines.add(who + " cancela su misión y se repliega.");
                case RETREAT_STARTED -> lines.add(who + " se repliega hacia la retaguardia.");
                case MISSION_FAILED -> lines.add(who + " fue detectado: la misión fracasa y se repliega.");
                default -> { }
            }
        }

        // ---------- Disparos ----------
        long ownShots = 0, ownIntercepted = 0, enemyShots = 0, enemyIntercepted = 0;
        double ownHits = 0, enemyHits = 0;
        for (TurnReport.VolleyReport v : data.combat().volleys()) {
            StackInfo shooter = stacks.get(v.shooterStackId());
            if (shooter == null) {
                continue;
            }
            if (shooter.role() == viewer) {
                ownShots += v.shots();
                ownIntercepted += v.intercepted();
                ownHits += v.hits();
            } else {
                enemyShots += v.shots();
                enemyIntercepted += v.intercepted();
                enemyHits += v.hits();
            }
        }
        if (ownShots > 0) {
            lines.add("Tus grupos realizaron " + ownShots + " disparos"
                    + (ownIntercepted > 0 ? " (" + ownIntercepted + " interceptados)" : "")
                    + " con unos " + Math.round(ownHits) + " impactos.");
        }
        if (enemyShots > 0) {
            lines.add("El enemigo realizó " + enemyShots + " disparos contra ti"
                    + (enemyIntercepted > 0 ? " (" + enemyIntercepted + " interceptados)" : "")
                    + " con unos " + Math.round(enemyHits) + " impactos.");
        }

        // ---------- Bajas y daños ----------
        Set<Long> destroyed = new HashSet<>(data.combat().destroyedStackIds());
        int enemyHitGroups = 0;
        int enemyDestroyedGroups = 0;
        for (TurnReport.StackLoss loss : data.combat().losses()) {
            StackInfo s = stacks.get(loss.stackId());
            if (s == null) {
                continue;
            }
            if (s.role() == viewer) {
                String who = label(loss.stackId(), s);
                if (destroyed.contains(loss.stackId())) {
                    lines.add(who + ": grupo destruido.");
                } else if (loss.shipsLost() > 0) {
                    lines.add(who + ": pierde " + loss.shipsLost() + (loss.shipsLost() == 1 ? " nave." : " naves."));
                } else if (loss.hullLost() > 0.5) {
                    lines.add(who + ": sufre daños en el casco.");
                } else if (loss.shieldLost() > 0.5) {
                    lines.add(who + ": el escudo absorbe el ataque.");
                }
            } else {
                enemyHitGroups++;
                if (destroyed.contains(loss.stackId())) {
                    enemyDestroyedGroups++;
                }
            }
        }
        if (enemyHitGroups > 0) {
            lines.add("Has alcanzado a " + enemyHitGroups + (enemyHitGroups == 1 ? " grupo enemigo." : " grupos enemigos."));
        }
        if (enemyDestroyedGroups > 0) {
            lines.add("Grupos enemigos destruidos: " + enemyDestroyedGroups + ".");
        }

        // ---------- Estado de la flota ----------
        for (TurnReport.SideStatus st : data.combat().sides()) {
            if (st.role() == viewer) {
                lines.add("Moral de tu flota: " + Math.round(st.morale()) + " · naves: " + st.ships() + ".");
            }
        }

        // ---------- Fin ----------
        TurnReport report = data.combat();
        if (report.endReason() != null) {
            String result = report.winner() == null ? "empate" : (report.winner() == viewer ? "victoria" : "derrota");
            lines.add("La batalla ha terminado (" + endReasonText(report.endReason()) + "): " + result + ".");
        }
        return lines;
    }

    private static String label(Long stackId, StackInfo s) {
        return s.className() + " #" + stackId;
    }

    private static String rejectionText(String code) {
        try {
            return OrderRejection.valueOf(code).getMessage();
        } catch (IllegalArgumentException e) {
            return code;
        }
    }

    private static String endReasonText(BattleEndReason reason) {
        return switch (reason) {
            case GOAL_ACHIEVED -> "objetivo cumplido";
            case MORALE -> "moral agotada";
            case ANNIHILATION -> "aniquilación";
            case SUPPLIES -> "sin suministros";
        };
    }
}
