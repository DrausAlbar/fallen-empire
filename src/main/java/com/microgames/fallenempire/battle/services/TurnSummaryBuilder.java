package com.microgames.fallenempire.battle.services;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

import com.microgames.fallenempire.battle.combat.InfoFormulas;
import com.microgames.fallenempire.battle.combat.TurnReport;
import com.microgames.fallenempire.battle.entities.BattleEndReason;
import com.microgames.fallenempire.battle.entities.SideRole;
import com.microgames.fallenempire.battle.maneuvers.ManeuverEvent;
import com.microgames.fallenempire.battle.orders.OrderRejection;

/**
 * Convierte el informe de un turno en el resumen de UN bando (SideTurnReport): sus grupos y los grupos enemigos
 * implicados, cada uno con las mismas columnas (grupo, acción, armas, resultado y otros) para mostrarlos en espejo.
 * Pura (sin BD).
 * De lo propio se cuenta todo. Del enemigo, solo lo que se ve: su indicativo, su clase si se le tiene fijada la
 * posición, sus naves si se conoce su estado, las armas que dispararon y lo que hicieron; nunca sus órdenes.
 */
public final class TurnSummaryBuilder {

    /** Ranura de arma de un grupo al terminar el turno (para la columna Armas de los propios). */
    public record SlotInfo(int slot, String weaponCode, int mounts, int readyAtTurn, Integer firedTurn,
                           Long targetStackId) {
    }

    /**
     * Lo mínimo de un grupo para redactar (se toma antes de borrar los destruidos): bando, clase, su nombre para el
     * propio bando ("CL-3"), su indicativo para el enemigo ("K07"), sus naves antes del combate, la información que
     * tiene de él el enemigo al terminar el turno, la misión que lleva (null si ninguna) y sus ranuras de armas.
     */
    public record StackInfo(SideRole role, String className, String name, String callsign, int ships,
                            double enemyInfo, String mission, List<SlotInfo> slots) {
    }

    private TurnSummaryBuilder() {
    }

    public static SideTurnReport build(SideRole viewer, Map<Long, StackInfo> stacks, Map<String, String> orderNames,
                                       Map<String, String> weaponNames, Set<String> missileCodes,
                                       BattleTurnLogData data) {
        return build(viewer, stacks, orderNames, weaponNames, missileCodes, Set.of(), data);
    }

    /**
     * @param weaponNames  código de arma -> nombre
     * @param missileCodes armas interceptables (misiles y torpedos): su defensa va a la columna Otros
     * @param serviceCodes armas de servicio (reparan): no salen en Armas; sus reparaciones van a la columna Otros
     */
    public static SideTurnReport build(SideRole viewer, Map<Long, StackInfo> stacks, Map<String, String> orderNames,
                                       Map<String, String> weaponNames, Set<String> missileCodes,
                                       Set<String> serviceCodes, BattleTurnLogData data) {
        TurnReport combat = data.combat();
        int turn = data.turn();
        Set<Long> destroyed = new HashSet<>(combat.destroyedStackIds());
        Map<Long, Integer> shipsLost = new LinkedHashMap<>();
        for (TurnReport.StackLoss loss : combat.losses()) {
            shipsLost.put(loss.stackId(), loss.shipsLost());
        }

        // Todos los grupos propios, en el orden de sus ids; los enemigos, solo los implicados en el combate.
        Map<Long, Builder> own = new TreeMap<>();
        Map<Long, Builder> enemies = new TreeMap<>();
        stacks.forEach((id, s) -> {
            if (s.role() == viewer) {
                own.put(id, new Builder(id, s, false));
            }
        });

        // ---------- Acción de los propios: orden del turno y maniobras ----------
        for (BattleTurnLogData.OrderLine o : data.orders()) {
            Builder g = own.get(o.stackId());
            if (g == null) {
                continue;
            }
            switch (o.order()) {
                case "CONTINUE" -> g.actions.add(g.info.mission() != null ? "Continúa: " + g.info.mission() : "En misión");
                default -> g.actions.add(orderNames.getOrDefault(o.order(), o.order())
                        + (o.percent() < 100 ? " (" + o.percent() + " %)" : ""));
            }
            if (o.rejected() != null) {
                g.actions.add("orden rechazada: " + rejectionText(o.rejected()));
            }
        }
        for (ManeuverEvent m : data.maneuvers()) {
            if (m.type() == ManeuverEvent.Type.REINFORCED) {
                Builder receptor = own.get(m.otherStackId());
                if (receptor != null) {
                    receptor.actions.add("recibe refuerzos");
                }
                continue;
            }
            Builder g = own.get(m.stackId());
            if (g == null) {
                continue;
            }
            switch (m.type()) {
                case SPLIT -> g.actions.add("se divide");
                case ARRIVED -> g.actions.add("llega a su destino");
                case RETURN_STARTED -> g.actions.add("emprende el regreso");
                case MISSION_ENDED -> g.actions.add("completa su misión");
                case MISSION_CANCELLED -> g.actions.add("cancela la misión y se retira");
                case RETREAT_STARTED -> g.actions.add("se repliega");
                case MISSION_FAILED -> g.actions.add("detectado: la misión fracasa y se retira");
                default -> { }
            }
        }

        // ---------- Disparos: cada andanada va al grupo que dispara (resultado) y a la defensa del blanco ----------
        for (TurnReport.VolleyReport v : combat.volleys()) {
            StackInfo shooterInfo = stacks.get(v.shooterStackId());
            StackInfo targetInfo = stacks.get(v.targetStackId());
            if (shooterInfo == null || targetInfo == null) {
                continue;
            }
            boolean ownShot = shooterInfo.role() == viewer;
            Builder shooter = ownShot ? own.get(v.shooterStackId())
                    : enemies.computeIfAbsent(v.shooterStackId(), k -> new Builder(k, shooterInfo, true));
            Builder target = ownShot
                    ? enemies.computeIfAbsent(v.targetStackId(), k -> new Builder(k, targetInfo, true))
                    : own.get(v.targetStackId());
            String weapon = weaponNames.getOrDefault(v.weaponCode(), v.weaponCode());
            // El blanco, como lo ve quien mira: propio por su nombre; enemigo por su indicativo (y su clase si se sabe).
            String targetName = ownShot ? targetInfo.callsign() : targetInfo.name();
            String targetClass = ownShot ? knownClass(targetInfo) : targetInfo.className();

            if (!ownShot) {
                // Las armas enemigas solo se conocen al disparar: se cuenta cuántos disparos hicieron.
                shooter.weapons.add(new WeaponLine(weapon, v.shots(), "FIRED", targetName, targetClass, 0,
                        Math.round(v.hits())));
            } else {
                shooter.firedHits.merge(weapon + "\u0000" + v.targetStackId(), Math.round(v.hits()), Long::sum);
            }
            Result r = shooter.results.computeIfAbsent(v.targetStackId(),
                    k -> new Result(targetName, targetClass));
            r.hits += Math.round(v.hits());
            r.shots += v.shots();
            r.shield += v.shieldDamage();
            r.hull += v.hullDamage();
            r.penetrated += v.penetrated();
            r.destroyed = destroyed.contains(v.targetStackId());

            if (missileCodes.contains(v.weaponCode())) {
                // Defensa antimisil: lo que detuvo el blanco y lo que le detuvieron al que lanzó.
                if (target != null) {
                    target.missilesIn += v.shots();
                    target.missilesStopped += v.intercepted();
                }
                shooter.missilesOut += v.shots();
                shooter.missilesLost += v.intercepted();
            }
        }

        // ---------- Reparaciones (solo las propias: el enemigo no las ve) ----------
        for (TurnReport.RepairReport rp : combat.repairs()) {
            Builder support = own.get(rp.supportStackId());
            Builder target = own.get(rp.targetStackId());
            if (support == null || target == null) {
                continue;
            }
            String amounts = repairText(rp);
            if (support == target) {
                support.repairs.add("Se reparó: " + amounts);
            } else {
                support.repairs.add("Reparó a " + target.info.name() + ": " + amounts);
                target.repairs.add("Reparado por " + support.info.name() + ": " + amounts);
            }
        }

        // ---------- Armas propias sin munición (aviso; el enemigo no lo ve) ----------
        for (TurnReport.AmmoWarning a : combat.outOfAmmo()) {
            Builder g = own.get(a.stackId());
            if (g != null) {
                g.repairs.add("Sin munición: " + weaponNames.getOrDefault(a.weaponCode(), a.weaponCode()));
            }
        }

        // ---------- Armas de los propios: cada ranura, a quién disparó, sin blanco o recargando ----------
        for (Builder g : own.values()) {
            int shipsNow = Math.max(0, g.info.ships() - shipsLost.getOrDefault(g.id, 0));
            for (SlotInfo slot : g.info.slots()) {
                if (serviceCodes.contains(slot.weaponCode())) {
                    continue;   // la bahía de servicio no dispara: lo que repara va a Otros
                }
                String weapon = weaponNames.getOrDefault(slot.weaponCode(), slot.weaponCode());
                int count = slot.mounts() * g.info.ships();
                // Turnos que faltan para poder disparar, contando el siguiente como 1 (0: podía disparar este turno).
                int toReady = Math.max(0, slot.readyAtTurn() - turn);
                boolean fired = slot.firedTurn() != null && slot.firedTurn() == turn && slot.targetStackId() != null;
                if (fired) {
                    StackInfo t = stacks.get(slot.targetStackId());
                    String name = t == null ? "destruido" : t.callsign();
                    String cls = t == null ? null : knownClass(t);
                    long hits = g.firedHits.getOrDefault(weapon + "\u0000" + slot.targetStackId(), 0L);
                    g.weapons.add(new WeaponLine(weapon, count, "FIRED", name, cls, Math.max(0, toReady - 1), hits));
                } else if (toReady > 0) {
                    g.weapons.add(new WeaponLine(weapon, count, "RELOADING", null, null, toReady, 0));
                } else {
                    g.weapons.add(new WeaponLine(weapon, count, "NO_TARGET", null, null, 0, 0));
                }
            }
            g.shipsNow = destroyed.contains(g.id) ? 0 : shipsNow;
        }
        for (Builder e : enemies.values()) {
            e.shipsNow = destroyed.contains(e.id) ? 0 : Math.max(0, e.info.ships() - shipsLost.getOrDefault(e.id, 0));
        }

        List<GroupRow> ownRows = own.values().stream().map(b -> b.build(destroyed, shipsLost)).toList();
        List<GroupRow> enemyRows = enemies.values().stream().map(b -> b.build(destroyed, shipsLost))
                .sorted(Comparator.comparing(GroupRow::name)).toList();

        // ---------- Flota y final ----------
        String fleet = null;
        for (TurnReport.SideStatus st : combat.sides()) {
            if (st.role() == viewer) {
                fleet = "Moral " + Math.round(st.morale()) + " · " + st.ships() + " naves";
            }
        }
        String result = null;
        if (combat.endReason() != null) {
            String outcome = combat.winner() == null ? "empate" : (combat.winner() == viewer ? "victoria" : "derrota");
            result = "La batalla ha terminado (" + endReasonText(combat.endReason()) + "): " + outcome + ".";
        }
        return new SideTurnReport(ownRows, enemyRows, fleet, result);
    }

    /** Un grupo enemigo por su indicativo o, si sigue furtivo (no se le ve), "Desconocido". */
    private static String enemyLabel(StackInfo s) {
        return s.enemyInfo() < InfoFormulas.STEALTH_INFO ? "Desconocido" : s.callsign();
    }

    /** La clase de un grupo si su bando contrario le ha fijado la posición; si no, null. */
    private static String knownClass(StackInfo s) {
        return s.enemyInfo() >= InfoFormulas.IDENTIFIED_INFO ? s.className() : null;
    }

    // ---------- Resultado ----------

    /** Resumen de un turno para un bando: sus grupos y los enemigos implicados (mismas columnas), flota y final. */
    public record SideTurnReport(List<GroupRow> groups, List<GroupRow> enemies, String fleet, String result) {
    }

    /**
     * Una fila del resumen. name = nombre propio o indicativo enemigo; className = null si no se conoce; ships =
     * texto de sus naves ("17 (−3)", null si no se conoce); action = null en los enemigos (no se ven sus órdenes).
     */
    public record GroupRow(String name, String className, String ships, boolean destroyed, String action,
                           List<WeaponLine> weapons, List<ResultLine> results, List<String> others) {
    }

    /**
     * Un arma: nombre, cantidad (armas del grupo; en los enemigos, disparos vistos), estado (FIRED, RELOADING o
     * NO_TARGET), el blanco y su clase si se conoce, turnos para volver a estar lista e impactos.
     */
    public record WeaponLine(String weapon, long count, String state, String target, String targetClass,
                             int turnsToReady, long hits) {
    }

    /** Lo causado a un grupo: impactos de disparos, escudo, penetración del escudo, casco y si cayó. */
    public record ResultLine(String target, String targetClass, long hits, long shots, long shield, long penetrated,
                             long hull, boolean destroyed) {
    }

    // ---------- Construcción ----------

    private static final class Result {
        private final String target;
        private final String targetClass;
        private long hits;
        private long shots;
        private double shield;
        private double hull;
        private double penetrated;
        private boolean destroyed;

        private Result(String target, String targetClass) {
            this.target = target;
            this.targetClass = targetClass;
        }
    }

    private static final class Builder {
        private final long id;
        private final StackInfo info;
        private final boolean enemy;
        private final List<String> actions = new ArrayList<>();
        private final List<WeaponLine> weapons = new ArrayList<>();
        private final Map<String, Long> firedHits = new LinkedHashMap<>();
        private final Map<Long, Result> results = new LinkedHashMap<>();
        private long missilesIn;
        private long missilesStopped;
        private long missilesOut;
        private long missilesLost;
        private final List<String> repairs = new ArrayList<>();
        private int shipsNow;

        private Builder(long id, StackInfo info, boolean enemy) {
            this.id = id;
            this.info = info;
            this.enemy = enemy;
        }

        private GroupRow build(Set<Long> destroyed, Map<Long, Integer> shipsLost) {
            boolean dead = destroyed.contains(id);
            String cls = enemy ? knownClass(info) : info.className();
            int lost = shipsLost.getOrDefault(id, 0);
            // Del enemigo, sus naves solo si se conoce su estado (75); de los propios, siempre.
            String ships = enemy && info.enemyInfo() < InfoFormulas.STATUS_INFO ? null
                    : shipsNow + (shipsNow == 1 ? " nave" : " naves") + (lost > 0 && !dead ? " (−" + lost + ")" : "");
            String action = enemy ? null
                    : actions.isEmpty() ? "Mantener posición"
                    : capitalize(String.join("; ", actions.stream().distinct().toList()));
            List<ResultLine> resultLines = new ArrayList<>();
            for (Result r : results.values()) {
                resultLines.add(new ResultLine(r.target, r.targetClass, r.hits, r.shots, Math.round(r.shield),
                        Math.round(r.penetrated), Math.round(r.hull), r.destroyed));
            }
            List<String> others = new ArrayList<>();
            if (missilesIn > 0) {
                others.add("Misiles recibidos: " + missilesStopped + " de " + missilesIn + " detenidos");
            }
            if (missilesOut > 0) {
                others.add("Misiles lanzados: " + missilesLost + " de " + missilesOut + " interceptados");
            }
            others.addAll(repairs);
            return new GroupRow(enemy ? enemyLabel(info) : info.name(), cls, ships, dead, action, List.copyOf(weapons),
                    resultLines, others);
        }
    }

    private static String repairText(TurnReport.RepairReport rp) {
        List<String> parts = new ArrayList<>();
        if (Math.round(rp.hull()) > 0) {
            parts.add("+" + Math.round(rp.hull()) + " casco");
        }
        if (Math.round(rp.shield()) > 0) {
            parts.add("+" + Math.round(rp.shield()) + " escudo");
        }
        return parts.isEmpty() ? "nada" : String.join(", ", parts);
    }

    private static String capitalize(String s) {
        return s.isEmpty() ? s : Character.toUpperCase(s.charAt(0)) + s.substring(1);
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
            case TURN_LIMIT -> "límite de turnos";
        };
    }
}
