package com.microgames.fallenempire.battle.maneuvers;

import java.util.ArrayList;
import java.util.List;

import com.microgames.fallenempire.battle.entities.BattleStack;
import com.microgames.fallenempire.battle.entities.MissionPhase;
import com.microgames.fallenempire.battle.entities.MovementMode;
import com.microgames.fallenempire.battle.entities.OrderType;
import com.microgames.fallenempire.battle.entities.SideRole;
import com.microgames.fallenempire.battle.entities.StackStatus;
import com.microgames.fallenempire.battle.rules.BattleRules;
import com.microgames.fallenempire.battle.rules.GroupNames;

/**
 * Operaciones sobre grupos: dividir, unir, iniciar/cancelar/avanzar misiones.
 * Pura: solo modifica los objetos que recibe (no usa repositorios), así se prueba sin BD.
 *
 * Calendario de una misión lanzada en el turno T, con viaje de V turnos y estancia de D turnos:
 *   T .. T+V-1       OUTBOUND  (en tránsito: no dispara; o en misión y combatiendo si la orden es ADVANCE)
 *   T+V .. T+V+D-1   ON_STATION (en destino; el grupo actúa desde T+V)
 *   T+V+D .. +V-1    RETURNING (si autoReturn), vuelve a estar libre en T+V+D+V
 * Las llegadas y regresos se aplican al FINAL del turno, así el jugador ve el grupo ya libre al planificar.
 * Las órdenes sin movimiento (V = 0) pasan directamente a ON_STATION durante D turnos.
 * Una orden con movimiento, D = 0 y sin regreso automático (p. ej. Avance) deja el grupo libre en cuanto llega.
 * Mientras viaja, el grupo conserva su zona de ORIGEN guardada y el cambio se aplica al llegar; para el combate
 * cuenta la zona por la que pasa (zoneAt).
 */
public final class StackManeuvers {

    private StackManeuvers() {
    }

    // ---------- Dividir y unir ----------

    /** Separa 'sent' naves del padre. El hijo nace libre, en la misma zona, con la parte proporcional de casco y escudo. */
    public static BattleStack split(BattleStack parent, int sent) {
        int total = parent.getShipCount();
        if (sent <= 0 || sent >= total) {
            throw new IllegalArgumentException("No se puede dividir " + total + " naves enviando " + sent);
        }
        double ratio = (double) sent / total;
        double hull = parent.getHullPool() * ratio;
        double shield = parent.getShieldPool() * ratio;

        BattleStack child = new BattleStack();
        child.setSide(parent.getSide());
        child.setShipClass(parent.getShipClass());
        child.setZoneIndex(parent.getZoneIndex());
        child.setStatus(StackStatus.IN_POSITION);
        child.setShipCount(sent);
        child.setHullPool(hull);
        child.setShieldPool(shield);
        child.setSpeedFactor(parent.getSpeedFactor());
        child.setSlot1ReadyAtTurn(parent.getSlot1ReadyAtTurn());
        child.setSlot2ReadyAtTurn(parent.getSlot2ReadyAtTurn());
        child.setSlot1TargetId(parent.getSlot1TargetId());
        child.setSlot1FiredTurn(parent.getSlot1FiredTurn());
        child.setSlot2TargetId(parent.getSlot2TargetId());
        child.setSlot2FiredTurn(parent.getSlot2FiredTurn());
        GroupNames.assign(child);   // la parte que se separa recibe un nombre nuevo
        child.setDefaultOrder(parent.getDefaultOrder());

        parent.setShipCount(total - sent);
        parent.setHullPool(parent.getHullPool() - hull);
        parent.setShieldPool(parent.getShieldPool() - shield);
        return child;
    }

    /** Suma el aportante al receptor (el borrado del aportante lo hace el servicio). */
    public static void merge(BattleStack receptor, BattleStack contributor) {
        receptor.setShipCount(receptor.getShipCount() + contributor.getShipCount());
        receptor.setHullPool(receptor.getHullPool() + contributor.getHullPool());
        receptor.setShieldPool(receptor.getShieldPool() + contributor.getShieldPool());
        receptor.setSlot1ReadyAtTurn(Math.max(receptor.getSlot1ReadyAtTurn(), contributor.getSlot1ReadyAtTurn()));
        receptor.setSlot2ReadyAtTurn(Math.max(receptor.getSlot2ReadyAtTurn(), contributor.getSlot2ReadyAtTurn()));
    }

    // ---------- Misiones ----------

    public static void startMission(BattleStack s, OrderType type, int destinationZone, int travelTurns,
                                    int currentTurn) {
        s.setMissionOrder(type);
        s.setOriginZone(s.getZoneIndex());
        s.setDestinationZone(destinationZone);
        s.setMissionTravelTurns(travelTurns);
        if (travelTurns == 0) {
            s.setMissionPhase(MissionPhase.ON_STATION);
            s.setStatus(StackStatus.ON_MISSION);
            s.setArrivesAtTurn(currentTurn);
            s.setReturnAtTurn(currentTurn + type.getDurationTurns());
        } else {
            s.setMissionPhase(MissionPhase.OUTBOUND);
            // En avance el grupo sigue combatiendo (ON_MISSION); en modo viaje no dispara (IN_TRANSIT).
            s.setStatus(type.getMovementMode() == MovementMode.ADVANCE
                    ? StackStatus.ON_MISSION
                    : StackStatus.IN_TRANSIT);
            s.setArrivesAtTurn(currentTurn + travelTurns);
            s.setReturnAtTurn(null);
        }
    }

    /** Último turno en destino (ida incluida, sin la vuelta): hasta él valen las bonificaciones de fuego de apoyo. */
    public static int stationLastTurn(OrderType type, int travelTurns, int launchTurn) {
        return launchTurn + travelTurns + Math.max(1, type.getDurationTurns()) - 1;
    }

    /** Último turno en que la misión sigue activa: ida, estancia y, si vuelve sola, regreso. Sirve para caducar sus modificadores. */
    public static int missionLastTurn(OrderType type, int travelTurns, int launchTurn) {
        if (travelTurns == 0) {
            return launchTurn + type.getDurationTurns() - 1;
        }
        int back = type.isAutoReturn() ? travelTurns : 0;
        return launchTurn + travelTurns + type.getDurationTurns() + back - 1;
    }

    /** Velocidad del repliegue controlado (FALL_BACK) respecto a la de la clase: sin castigo. */
    public static final double CONTROLLED_RETREAT_SPEED = 1.0;

    /** Velocidad de la retirada (WITHDRAW o misión fracasada) respecto a la de la clase: huye más rápido. */
    public static final double WITHDRAW_SPEED = 1.5;

    /**
     * Retirada (orden WITHDRAW o misión fallida): cancela la misión y el grupo se retira a la zona ANTERIOR a su
     * origen (una hacia su propio lado; si el origen es su reserva, al propio origen), a toda velocidad, en tránsito
     * (no dispara; evasión alta, firma baja y defensas contra misiles). El tiempo cuenta la distancia: en la ida, lo ya
     * viajado más el tramo del origen a la zona de retirada; en destino, el trayecto completo desde allí. Si ya está en
     * esa zona, la misión termina en el sitio. El enfriamiento de la orden cancelada empieza al terminar de retirarse
     * (OrderExecutionService.cooldownWhenStopped).
     * Si ya volvía, no hace nada.
     */
    public static void cancelMission(BattleStack s, int currentTurn, ZoneGeometry geometry) {
        cancelMission(s, defaultRetreatZone(s), currentTurn, geometry);
    }

    /**
     * Repliegue de un grupo en misión hacia la zona elegida (la de repliegue por defecto o una más atrasada).
     * En la ida cuenta lo ya viajado más el tramo del origen al destino; en destino, el trayecto desde allí.
     * El viaje de vuelta parte de la zona por la que pasa ahora el grupo.
     */
    public static void cancelMission(BattleStack s, int destination, int currentTurn, ZoneGeometry geometry) {
        MissionPhase phase = s.getMissionPhase();
        if (phase == null || phase == MissionPhase.NONE) {
            return;
        }
        int here = zoneAt(s, currentTurn);
        int back = retreatTurns(s, destination, currentTurn, geometry);
        if (back <= 0) {
            clearMission(s);
            return;
        }
        s.setZoneIndex(here);
        beginRetreat(s, destination, back, currentTurn, false);
    }

    /**
     * Repliegue controlado de un grupo en posición hacia una zona de su retaguardia: se aleja zona a zona (zoneAt)
     * a su velocidad normal y sigue combatiendo con normalidad (sin las ventajas del viaje). No se puede cancelar.
     */
    public static void retreat(BattleStack s, int destination, int currentTurn, ZoneGeometry geometry) {
        int back = controlledRetreatTurns(s, destination, geometry);
        if (back <= 0) {
            return;
        }
        beginRetreat(s, destination, back, currentTurn, true);
    }

    /** Turnos del repliegue controlado desde la zona del grupo: a su velocidad normal (CONTROLLED_RETREAT_SPEED). */
    public static int controlledRetreatTurns(BattleStack s, int destination, ZoneGeometry geometry) {
        int speed = Math.max(1, (int) Math.floor(speed(s) * CONTROLLED_RETREAT_SPEED));
        return geometry.travelTurns(s.getZoneIndex(), destination, speed);
    }

    /**
     * Turnos que tarda el repliegue a la zona dada. En posición o en destino, el trayecto desde donde está; en la
     * ida de una misión, lo ya viajado más el tramo del origen a la zona.
     */
    public static int retreatTurns(BattleStack s, int destination, int currentTurn, ZoneGeometry geometry) {
        int speed = withdrawSpeed(s);
        if (s.getMissionPhase() == MissionPhase.OUTBOUND) {
            int origin = s.getOriginZone() != null ? s.getOriginZone() : s.getZoneIndex();
            int travelled = Math.max(0, s.getMissionTravelTurns() - (s.getArrivesAtTurn() - currentTurn));
            return travelled + geometry.travelTurns(origin, destination, speed);
        }
        // De vuelta (misión encubierta detectada al regresar): desde la zona por la que pasa.
        if (s.getMissionPhase() == MissionPhase.RETURNING) {
            return geometry.travelTurns(zoneAt(s, currentTurn), destination, speed);
        }
        return geometry.travelTurns(s.getZoneIndex(), destination, speed);
    }

    /** Velocidad de la retirada: la de la clase por WITHDRAW_SPEED. */
    public static int withdrawSpeed(BattleStack s) {
        return Math.max(1, (int) Math.floor(speed(s) * WITHDRAW_SPEED));
    }

    /** Velocidad del grupo: la de su clase por sus modificadores de velocidad (BattleStack.speedFactor). */
    public static int speed(BattleStack s) {
        return Math.max(1, (int) Math.floor(s.getShipClass().getSpeed() * s.getSpeedFactor()));
    }

    /**
     * Retirada de un grupo en posición (la artillería que espera su andanada): cancela la orden y se retira en
     * tránsito, a la velocidad de la retirada, a la zona anterior a la suya. Ya en su reserva, solo cancela la orden.
     */
    public static void withdrawFromPosition(BattleStack s, int currentTurn, ZoneGeometry geometry) {
        s.setBarrageTurn(null);
        int destination = defaultRetreatZone(s);
        int back = geometry.travelTurns(s.getZoneIndex(), destination, withdrawSpeed(s));
        if (back <= 0 || destination == s.getZoneIndex()) {
            return;
        }
        beginRetreat(s, destination, back, currentTurn, false);
    }

    /** Parte del escudo máximo del grupo que puede transferir de una vez. */
    public static final double ENERGY_TRANSFER_FRACTION = 0.10;

    /** Escudo que pasaría de giver a target: el 10 % de su escudo máximo, sin pasar del que le queda ni del que falta. */
    public static double energyTransferAmount(BattleStack giver, BattleStack target) {
        double offer = giver.getShipClass().getShield() * giver.getShipCount() * ENERGY_TRANSFER_FRACTION;
        double missing = target.getShipClass().getShield() * target.getShipCount() - target.getShieldPool();
        return Math.max(0, Math.min(offer, Math.min(giver.getShieldPool(), missing)));
    }

    /** La orden de artillería del grupo sigue pendiente en este turno (no ha disparado su andanada). */
    public static boolean barragePending(BattleStack s, int turn) {
        return s.getBarrageTurn() != null && s.getBarrageTurn() >= turn;
    }

    /** El grupo ejecuta una orden con efecto que aún no ha terminado (en ese turno). */
    public static boolean effectActive(BattleStack s, int turn) {
        return s.getEffectUntilTurn() != null && s.getEffectUntilTurn() >= turn;
    }

    /** fighting: repliegue controlado (sigue combatiendo, ON_MISSION); si no, retirada en tránsito (IN_TRANSIT). */
    private static void beginRetreat(BattleStack s, int destination, int travelTurns, int currentTurn,
                                     boolean fighting) {
        s.setOriginZone(destination);            // al llegar, el grupo queda en la zona de repliegue
        s.setDestinationZone(null);
        s.setMissionTravelTurns(travelTurns);    // duración de este viaje: sirve para saber por dónde va
        s.setMissionTargetId(null);
        s.setMissionOrder(null);                 // el enfriamiento de la orden cancelada lo lleva cooldownWhenStopped
        s.setMissionPhase(MissionPhase.RETURNING);
        s.setStatus(fighting ? StackStatus.ON_MISSION : StackStatus.IN_TRANSIT);
        s.setArrivesAtTurn(currentTurn + travelTurns);
        s.setReturnAtTurn(null);
    }

    /** Turnos de enfriamiento que suma la retirada de emergencia a todas las órdenes del grupo, salvo el repliegue. */
    public static final int WITHDRAW_ORDER_PENALTY_TURNS = 1;
    /** Enfriamiento pendiente: la orden se canceló y empieza a enfriarse cuando el grupo termina de retirarse. */
    public static final int COOLDOWN_AFTER_MISSION = Integer.MAX_VALUE;

    /**
     * Retirada de emergencia en curso: la orden Retirada, una misión fracasada o la artillería que se retira. Vuelve
     * en tránsito y sin orden (el repliegue controlado también va sin orden, pero combatiendo, ON_MISSION).
     */
    public static boolean inEmergencyWithdrawal(BattleStack s) {
        return s.getMissionPhase() == MissionPhase.RETURNING && s.getMissionOrder() == null
                && s.getStatus() == StackStatus.IN_TRANSIT;
    }

    /**
     * Durante el bombardeo (misión que ataca en destino) la recarga de las armas está en pausa: el enfriamiento
     * empieza cuando la misión termina. Se llama al final de cada turno en que la misión sigue; nextTurn es el turno
     * siguiente. Un arma que recarga (lista después de nextTurn) se retrasa un turno; las de recarga 0 no cambian.
     */
    public static void holdWeaponReloads(BattleStack s, int nextTurn) {
        OrderType order = s.getMissionOrder();
        if (order == null || !order.isAutoReturn() || !order.isCovertStrike()
                || s.getMissionPhase() == null || s.getMissionPhase() == MissionPhase.NONE) {
            return;
        }
        if (s.getSlot1ReadyAtTurn() > nextTurn) {
            s.setSlot1ReadyAtTurn(s.getSlot1ReadyAtTurn() + 1);
        }
        if (s.getSlot2ReadyAtTurn() > nextTurn) {
            s.setSlot2ReadyAtTurn(s.getSlot2ReadyAtTurn() + 1);
        }
    }

    /** Un grupo en la ida o en destino puede cancelar su misión replegándose; de vuelta o replegándose, no. */
    public static boolean canCancelMission(BattleStack s) {
        return s.getMissionPhase() == MissionPhase.OUTBOUND || s.getMissionPhase() == MissionPhase.ON_STATION;
    }

    /**
     * Zona de repliegue más adelantada que se puede elegir: en misión (también de vuelta), la anterior a su origen; en posición, la
     * anterior a la suya (si ya está en su reserva, la propia reserva, que no es un repliegue válido).
     */
    public static int defaultRetreatZone(BattleStack s) {
        boolean inMission = canCancelMission(s) || s.getMissionPhase() == MissionPhase.RETURNING;
        int reference = inMission && s.getOriginZone() != null ? s.getOriginZone() : s.getZoneIndex();
        return fallbackZone(s.getSide().getSideRole(), reference);
    }

    /** Zonas de repliegue que puede elegir el grupo, de la más adelantada a su reserva. Vacía si no puede. */
    public static List<Integer> retreatZones(BattleStack s) {
        SideRole role = s.getSide().getSideRole();
        int nearest = defaultRetreatZone(s);
        List<Integer> zones = new ArrayList<>();
        if (!canCancelMission(s) && nearest == s.getZoneIndex()) {
            return zones;   // en posición y ya en su reserva: no hay retaguardia
        }
        for (int depth = BattleRules.depth(role, nearest); depth >= 0; depth--) {
            zones.add(role == SideRole.ATTACKER ? depth : BattleRules.LAST_ZONE - depth);
        }
        return zones;
    }

    /**
     * Destinos que admite una orden desde la zona del grupo: de zoneOffset a maxZoneOffset zonas hacia el enemigo
     * (solo zoneOffset si la orden no deja elegir), sin salir del campo.
     */
    public static List<Integer> missionDestinations(BattleStack s, OrderType type) {
        SideRole role = s.getSide().getSideRole();
        List<Integer> zones = new ArrayList<>();
        for (int offset = type.getZoneOffset(); offset <= Math.max(type.getZoneOffset(), type.getMaxZoneOffset());
             offset++) {
            int zone = BattleRules.destinationZone(role, s.getZoneIndex(), offset);
            if (BattleRules.isValidZone(zone)) {
                zones.add(zone);
            }
        }
        return zones;
    }

    /** La orden deja elegir el destino entre varias zonas. */
    public static boolean hasDestinationChoice(OrderType type) {
        return type.getMaxZoneOffset() > type.getZoneOffset();
    }

    /** Destino de la misión: la zona elegida si la orden lo permite y es válida; si no, la de su desplazamiento. */
    public static int missionDestination(BattleStack s, OrderType type, Integer chosenZone) {
        if (hasDestinationChoice(type) && chosenZone != null && missionDestinations(s, type).contains(chosenZone)) {
            return chosenZone;
        }
        return BattleRules.destinationZone(s.getSide().getSideRole(), s.getZoneIndex(), type.getZoneOffset());
    }

    public static boolean isValidRetreatZone(BattleStack s, Integer zone) {
        return zone != null && retreatZones(s).contains(zone);
    }

    /**
     * Zona por la que pasa el grupo en el turno dado. Fuera de un viaje es su zoneIndex. En la ida y en la vuelta
     * avanza de forma proporcional al tiempo de viaje, redondeando: pasa a la zona siguiente al llevar recorrida la mitad
     * del tramo (un viaje de 3 turnos a la zona contigua cuenta en la nueva desde el tercero). Así se ve avanzar y un
     * grupo que cruza zonas con enemigos recibe fuego de paso. La zona guardada no cambia hasta la llegada.
     */
    public static int zoneAt(BattleStack s, int turn) {
        if (s.getMissionPhase() == null) {
            return s.getZoneIndex();
        }
        Integer to = switch (s.getMissionPhase()) {
            case OUTBOUND -> s.getDestinationZone();
            case RETURNING -> s.getOriginZone();
            default -> null;
        };
        int travel = s.getMissionTravelTurns();
        if (to == null || travel <= 0 || s.getArrivesAtTurn() == null) {
            return s.getZoneIndex();
        }
        int elapsed = Math.max(0, Math.min(travel, travel - (s.getArrivesAtTurn() - turn)));
        int from = s.getZoneIndex();
        int zones = Math.abs(to - from);
        int done = (2 * zones * elapsed + travel) / (2 * travel);   // zonas recorridas, redondeando a la mitad
        return from + Integer.signum(to - from) * done;
    }

    /** Zona de repliegue: una hacia el propio lado desde el origen, sin salir del campo. */
    public static int fallbackZone(SideRole role, int origin) {
        int zone = BattleRules.destinationZone(role, origin, -1);
        return BattleRules.isValidZone(zone) ? zone : origin;
    }

    /** Avanza la misión al terminar un turno. nextTurn = primer turno del siguiente ciclo. */
    public static MissionOutcome advance(BattleStack s, int nextTurn) {
        return advance(s, nextTurn, null);
    }

    /**
     * Avanza la misión. geometry: con ella, el bombardeo (covertStrike) vuelve a la velocidad de la retirada
     * (WITHDRAW_SPEED); sin ella, al ritmo de la ida.
     */
    public static MissionOutcome advance(BattleStack s, int nextTurn, ZoneGeometry geometry) {
        switch (s.getMissionPhase()) {
            case OUTBOUND:
                if (nextTurn >= s.getArrivesAtTurn()) {
                    s.setZoneIndex(s.getDestinationZone());
                    OrderType arrived = s.getMissionOrder();
                    // Sin estancia ni regreso (Avance): el grupo queda libre en el destino nada más llegar.
                    if (arrived != null && arrived.getDurationTurns() <= 0 && !arrived.isAutoReturn()) {
                        return finish(s);
                    }
                    s.setStatus(StackStatus.ON_MISSION);
                    s.setMissionPhase(MissionPhase.ON_STATION);
                    s.setReturnAtTurn(s.getArrivesAtTurn() + s.getMissionOrder().getDurationTurns());
                    return MissionOutcome.arrived();
                }
                return MissionOutcome.none();

            case ON_STATION:
                if (nextTurn >= s.getReturnAtTurn()) {
                    OrderType order = s.getMissionOrder();
                    boolean mustReturn = order != null && order.isAutoReturn()
                            && s.getMissionTravelTurns() > 0
                            && s.getOriginZone() != null
                            && s.getOriginZone() != s.getZoneIndex();
                    if (mustReturn) {
                        // El bombardeo vuelve deprisa (×1,5); las demás, al ritmo de la ida.
                        int back = s.getMissionTravelTurns();
                        if (order.isCovertStrike() && geometry != null) {
                            back = geometry.travelTurns(s.getZoneIndex(), s.getOriginZone(), withdrawSpeed(s));
                            s.setMissionTravelTurns(back);
                        }
                        s.setMissionPhase(MissionPhase.RETURNING);
                        // La orden de ataque con movimiento (fuego de apoyo) vuelve combatiendo; las demás, en tránsito.
                        s.setStatus(order.getMovementMode() == MovementMode.ADVANCE
                                ? StackStatus.ON_MISSION : StackStatus.IN_TRANSIT);
                        s.setArrivesAtTurn(nextTurn + back);
                        s.setReturnAtTurn(null);
                        return MissionOutcome.returnStarted();
                    }
                    return finish(s);
                }
                return MissionOutcome.none();

            case RETURNING:
                if (nextTurn >= s.getArrivesAtTurn()) {
                    s.setZoneIndex(s.getOriginZone());
                    return finish(s);
                }
                return MissionOutcome.none();

            default:
                return MissionOutcome.none();
        }
    }

    private static MissionOutcome finish(BattleStack s) {
        OrderType done = s.getMissionOrder();
        clearMission(s);
        return MissionOutcome.finished(done);
    }

    private static void clearMission(BattleStack s) {
        s.setMissionPhase(MissionPhase.NONE);
        s.setStatus(StackStatus.IN_POSITION);
        s.setMissionOrder(null);
        s.setMissionTravelTurns(0);
        s.setOriginZone(null);
        s.setDestinationZone(null);
        s.setArrivesAtTurn(null);
        s.setReturnAtTurn(null);
        s.setMissionTargetId(null);
    }
}
