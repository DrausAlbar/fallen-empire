package com.microgames.fallenempire.battle.maneuvers;

import java.util.ArrayList;
import java.util.List;

import com.microgames.fallenempire.battle.combat.EmergencyManeuvers;
import com.microgames.fallenempire.battle.combat.Fuel;
import com.microgames.fallenempire.battle.entities.BattleStack;
import com.microgames.fallenempire.battle.entities.MissionPhase;
import com.microgames.fallenempire.battle.entities.MovementMode;
import com.microgames.fallenempire.battle.entities.OrderType;
import com.microgames.fallenempire.battle.entities.ShipClass;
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
        child.setPosition(parent.getPosition());
        child.setActiveTactic(parent.getActiveTactic());          // la parte que se separa sigue con su táctica
        child.setPendingTactic(parent.getPendingTactic());
        child.setTacticReadyAtTurn(parent.getTacticReadyAtTurn());
        child.setStatus(StackStatus.IN_POSITION);
        child.setShipCount(sent);
        child.setHullPool(hull);
        child.setShieldPool(shield);
        child.setSpeedFactor(parent.getSpeedFactor());
        child.setThrottle(parent.getThrottle());   // la parte que se separa sigue a la marcha elegida
        child.setMorale(parent.getMorale());
        child.setFuel(parent.getFuel());   // el combustible es por nave: la parte que se separa lleva el mismo
        child.setEmergencyManeuvers(parent.isEmergencyManeuvers());
        child.setAfterburners(parent.isAfterburners());
        child.setSensorMode(parent.getSensorMode());   // y al modo de sus sensores
        child.setSensorPower(parent.getSensorPower());   // y a su potencia
        for (int n = 1; n <= BattleStack.SLOTS; n++) {
            child.setReadyAt(n, parent.readyAt(n));
            child.setTargetId(n, parent.targetId(n));
            child.setFiredTurn(n, parent.firedTurn(n));
            child.setMagazine(n, parent.magazine(n));
            child.setAmmo(n, parent.ammo(n));
        }
        // La munición es por nave: la parte que se separa lleva la misma.
        GroupNames.assign(child);   // la parte que se separa recibe un nombre nuevo
        child.setDefaultOrder(parent.getDefaultOrder());

        parent.setShipCount(total - sent);
        parent.setHullPool(parent.getHullPool() - hull);
        parent.setShieldPool(parent.getShieldPool() - shield);
        return child;
    }

    /** Suma el aportante al receptor (el borrado del aportante lo hace el servicio). */
    public static void merge(BattleStack receptor, BattleStack contributor) {
        // Munición por nave: la media ponderada por las naves de cada uno (antes de sumarlas).
        int a = receptor.getShipCount();
        int b = contributor.getShipCount();
        for (int n = 1; n <= BattleStack.SLOTS; n++) {
            receptor.setMagazine(n, mergedAmmo(receptor.magazine(n), a, contributor.magazine(n), b));
            receptor.setAmmo(n, mergedAmmo(receptor.ammo(n), a, contributor.ammo(n), b));
        }
        receptor.setFuel(Fuel.merged(receptor.getFuel(), a, contributor.getFuel(), b));
        receptor.setShipCount(receptor.getShipCount() + contributor.getShipCount());
        receptor.setHullPool(receptor.getHullPool() + contributor.getHullPool());
        receptor.setShieldPool(receptor.getShieldPool() + contributor.getShieldPool());
        for (int n = 1; n <= BattleStack.SLOTS; n++) {
            receptor.setReadyAt(n, Math.max(receptor.readyAt(n), contributor.readyAt(n)));
        }
    }

    /** Media de munición por nave; -1 (sin contar todavía) cuenta como lleno: se queda el valor del otro. */
    static double mergedAmmo(double x, int a, double y, int b) {
        if (x < 0 || y < 0) {
            return x < 0 ? y : x;
        }
        return a + b <= 0 ? x : (x * a + y * b) / (a + b);
    }

    // ---------- Misiones ----------

    public static void startMission(BattleStack s, OrderType type, int destinationZone, int travelTurns,
                                    int currentTurn) {
        s.setMissionOrder(type);
        s.setOriginZone(s.getZoneIndex());
        s.setAfterburnerFromTurn(null);
        s.setMissionThrottle(null);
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
        int pos = positionAt(s, currentTurn, geometry);
        int back = retreatTurns(s, destination, currentTurn, geometry);
        if (back <= 0) {
            clearMission(s);
            return;
        }
        s.setZoneIndex(geometry.zoneOf(pos));
        s.setPosition(pos);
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
        return geometry.travelTurnsFrom(position(s, geometry), destination, speed);
    }

    /**
     * Turnos que tarda el repliegue a la zona dada. En posición o en destino, el trayecto desde donde está; en la
     * ida de una misión, lo ya viajado más el tramo del origen a la zona.
     */
    public static int retreatTurns(BattleStack s, int destination, int currentTurn, ZoneGeometry geometry) {
        int speed = withdrawSpeed(s);
        // Desde el punto del eje donde está ahora (en viaje, el que lleva recorrido).
        return geometry.travelTurnsFrom(positionAt(s, currentTurn, geometry), destination, speed);
    }

    /** Velocidad de la retirada de emergencia: con los postquemadores encendidos (la de sus propulsores). */
    public static int withdrawSpeed(BattleStack s) {
        return afterburnerSpeed(s);
    }

    /**
     * Velocidad con los postquemadores (vuelta de una misión cumplida): la de la clase con ellos encendidos, por sus
     * modificadores de velocidad; nunca menos que la normal. Sin combustible, la normal (al 100 %).
     */
    public static int afterburnerSpeed(BattleStack s) {
        int normal = Math.max(1, (int) Math.floor(s.getShipClass().getSpeed() * s.getSpeedFactor()));
        if (!Fuel.hasFuel(s)) {
            return normal;
        }
        int boosted = (int) Math.floor(s.getShipClass().getAfterburnerSpeed() * s.getSpeedFactor());
        return Math.max(normal, boosted);
    }

    /**
     * Postquemadores encendidos: vuelve de una misión cumplida o escapa en una retirada de emergencia. El reconocimiento
     * vuelve sigiloso a su marcha y solo los enciende si lo detectan en la vuelta (afterburnerFromTurn). Sin combustible
     * (Fuel) no se encienden.
     */
    public static boolean afterburnersOn(BattleStack s) {
        return Fuel.hasFuel(s) && afterburnersWanted(s);
    }

    /**
     * La situación del grupo pide los postquemadores (los tenga o no encendidos por falta de combustible): el jugador los
     * encendió a mano (botón PQ) o los pide la orden en curso.
     */
    public static boolean afterburnersWanted(BattleStack s) {
        if (Reconnaissance.controlsLocked(s)) {
            // Controles de la misión: apagados, salvo la vuelta de un reconocimiento cumplido al que le disparan.
            return Reconnaissance.successReturn(s) && s.getAfterburnerFromTurn() != null;
        }
        if (s.isAfterburners()) {
            return true;   // encendidos a mano
        }
        if (inEmergencyWithdrawal(s)) {
            return true;   // la retirada de emergencia escapa con los postquemadores
        }
        if (s.getMissionPhase() == MissionPhase.OUTBOUND && s.getMissionOrder() != null
                && Integer.valueOf(AFTERBURNER_CHOICE).equals(s.getMissionThrottle())) {
            return true;   // avance con los postquemadores elegidos
        }
        return s.getMissionPhase() == MissionPhase.RETURNING && s.getMissionOrder() != null
                && (!stealthyReturn(s.getMissionOrder()) || s.getAfterburnerFromTurn() != null);
    }

    /**
     * Orden que vuelve sigilosa, a su marcha (el reconocimiento y la orden encubierta antigua; el bombardeo vuelve a la
     * vista, con postquemadores).
     */
    public static boolean stealthyReturn(OrderType order) {
        return Reconnaissance.is(order) || order != null && order.isCovert() && !order.isCovertStrike();
    }

    /**
     * La situación del grupo pide las maniobras de emergencia (las tenga o no por su propulsión y su combustible:
     * combat.EmergencyManeuvers.active): el jugador las encendió, va en retirada o es la vuelta de un reconocimiento
     * al que le dispararon. Con los controles fijados por una misión, lo que elija el jugador no cuenta.
     */
    public static boolean emergencyManeuversWanted(BattleStack s) {
        if (Reconnaissance.controlsLocked(s)) {
            return Reconnaissance.successReturn(s) && s.getAfterburnerFromTurn() != null;
        }
        return s.isEmergencyManeuvers() || inEmergencyWithdrawal(s);
    }

    /**
     * Reconocimiento detectado en la vuelta: enciende los postquemadores y recorre lo que le queda a su velocidad; no
     * fracasa. Solo la primera vez.
     */
    public static void igniteAfterburners(BattleStack s, int currentTurn, ZoneGeometry geometry) {
        if (s.getMissionPhase() != MissionPhase.RETURNING || s.getAfterburnerFromTurn() != null) {
            return;
        }
        s.setAfterburnerFromTurn(currentTurn);
        if (geometry != null && s.getOriginZone() != null && s.getArrivesAtTurn() != null) {
            int pos = positionAt(s, currentTurn, geometry);
            int left = geometry.travelTurnsFrom(pos, s.getOriginZone(), afterburnerSpeed(s));
            if (currentTurn + 1 + left < s.getArrivesAtTurn()) {
                // el resto del viaje sale de donde está ahora, a la velocidad nueva
                s.setZoneIndex(geometry.zoneOf(pos));
                s.setPosition(pos);
                s.setMissionTravelTurns(1 + left);
                s.setArrivesAtTurn(currentTurn + 1 + left);
            }
        }
    }

    /**
     * Gasta el combustible del tick: el de los postquemadores encendidos (Fuel.BURN_PER_TICK) más el de las maniobras
     * de emergencia (EmergencyManeuvers.FUEL_PER_TICK). Si se acaba, las maniobras se apagan y, a mitad de viaje con
     * postquemadores, recorre lo que le queda a su velocidad normal desde el tick siguiente.
     */
    public static void burnFuel(BattleStack s, int currentTurn, ZoneGeometry geometry) {
        boolean afterburners = afterburnersOn(s);
        double amount = (afterburners ? Fuel.BURN_PER_TICK : 0) + EmergencyManeuvers.fuelThisTick(s);
        if (!Fuel.burn(s, amount)) {
            return;
        }
        s.setEmergencyManeuvers(false);
        s.setAfterburners(false);
        if (afterburners) {
            afterburnersOut(s, currentTurn, geometry);
        }
    }

    /** Postquemadores apagados por falta de combustible: el resto del viaje sale de donde está, a la velocidad normal. */
    static void afterburnersOut(BattleStack s, int currentTurn, ZoneGeometry geometry) {
        Integer to = travelLeg(s);
        if (geometry == null || to == null) {
            return;
        }
        int pos = positionAt(s, currentTurn, geometry);
        int left = geometry.travelTurnsFrom(pos, to, speed(s));
        if (left <= 0) {
            return;
        }
        s.setZoneIndex(geometry.zoneOf(pos));
        s.setPosition(pos);
        s.setMissionTravelTurns(1 + left);
        s.setArrivesAtTurn(currentTurn + 1 + left);
    }

    /**
     * Enciende o apaga a mano los postquemadores (botón PQ) entre dos ticks; currentTurn es el último resuelto. A mitad
     * de viaje, si con eso cambia la velocidad, el resto del trayecto sale de donde está a la velocidad nueva: llega
     * antes al encenderlos y más tarde al apagarlos (nunca al revés por el redondeo).
     */
    public static void setAfterburners(BattleStack s, boolean on, int currentTurn, ZoneGeometry geometry) {
        boolean before = afterburnersOn(s);
        s.setAfterburners(on);
        boolean now = afterburnersOn(s);
        Integer to = travelLeg(s);
        if (before == now || geometry == null || to == null) {
            return;
        }
        int pos = positionAt(s, currentTurn, geometry);
        int left = geometry.travelTurnsFrom(pos, to, travelSpeed(s));
        int arrives = currentTurn + 1 + left;
        if (left <= 0 || (now ? arrives >= s.getArrivesAtTurn() : arrives <= s.getArrivesAtTurn())) {
            return;
        }
        s.setZoneIndex(geometry.zoneOf(pos));
        s.setPosition(pos);
        s.setMissionTravelTurns(1 + left);
        s.setArrivesAtTurn(arrives);
    }

    /** Marchas que se pueden elegir al dar una orden con speedChoice; -1 = postquemadores. */
    public static final int AFTERBURNER_CHOICE = -1;
    public static final java.util.List<Integer> SPEED_CHOICES = java.util.List.of(50, 75, 100, AFTERBURNER_CHOICE);
    /** Marchas que el jugador puede fijar para el grupo (los postquemadores van aparte: botón PQ, setAfterburners). */
    public static final java.util.List<Integer> THROTTLE_CHOICES = java.util.List.of(50, 75, 100);

    /** Marcha elegida válida para la orden: la pedida si la orden la admite y está en la lista; si no, null. */
    public static Integer chosenThrottle(OrderType type, Integer requested) {
        if (type == null || !type.isSpeedChoice() || requested == null || !SPEED_CHOICES.contains(requested)) {
            return null;
        }
        return requested;
    }

    /** Marcha de crucero: la de por defecto, sin cambiar la firma. La velocidad de la clase es el 100 %. */
    public static final int CRUISE_THROTTLE = 75;

    /** Nombre de cada marcha elegible (null si no tiene): 50 Silenciosa, 75 Crucero, 100 Máxima. */
    public static String throttleName(int throttle) {
        return switch (throttle) {
            case 50 -> "Silenciosa";
            case CRUISE_THROTTLE -> "Crucero";
            case 100 -> "Máxima";
            default -> null;
        };
    }

    /** Marcha actual del grupo para mostrarla: "Postquemadores", "Crucero · 75 %" o "60 %". */
    public static String throttleLabel(BattleStack s) {
        if (afterburnersOn(s)) {
            return "Postquemadores";
        }
        int t = throttle(s);
        String name = throttleName(t);
        return name == null ? t + " %" : name + " · " + t + " %";
    }
    /** Marcha de la artillería móvil mientras espera su andanada. */
    public static final int MOBILE_ARTILLERY_THROTTLE = 75;

    /**
     * Marcha efectiva: la artillería móvil pendiente va al 75 %; una misión con marcha propia (OrderType.throttle, el
     * fuego de apoyo al 100 %) la usa en la ida y en destino; si no, la que tenga el grupo.
     */
    public static int throttle(BattleStack s) {
        if (s.getBarrageTurn() != null) {
            return MOBILE_ARTILLERY_THROTTLE;
        }
        if (cancelled(s)) {
            return CANCELLED_THROTTLE;   // misión cancelada: vuelve a su origen a esta marcha
        }
        if (Reconnaissance.returnThrottle(s) > 0) {
            return Reconnaissance.returnThrottle(s);   // el reconocimiento vuelve a la marcha de la misión
        }
        boolean outboundOrStation = s.getMissionPhase() == MissionPhase.OUTBOUND
                || s.getMissionPhase() == MissionPhase.ON_STATION;
        if (s.getMissionThrottle() != null && outboundOrStation) {
            if (s.getMissionThrottle() == AFTERBURNER_CHOICE) {
                return 100;   // postquemadores elegidos pero sin combustible: a toda marcha
            }
            if (s.getMissionThrottle() > 0) {
                return s.getMissionThrottle();   // la marcha elegida al dar la orden
            }
        }
        OrderType order = s.getMissionOrder();
        if (order != null && order.getThrottle() > 0
                && (s.getMissionPhase() == MissionPhase.OUTBOUND || s.getMissionPhase() == MissionPhase.ON_STATION)) {
            return order.getThrottle();
        }
        // Orden con efecto en curso que fija la marcha (atraer el fuego).
        OrderType effect = s.getEffectOrder();
        if (effect != null && effect.getThrottle() > 0) {
            return effect.getThrottle();
        }
        return s.getThrottle();
    }

    /** Postquemadores encendidos a mano (botón PQ) y con combustible para ir con ellos. */
    public static boolean manualAfterburners(BattleStack s) {
        return s.isAfterburners() && Fuel.hasFuel(s);
    }

    /**
     * Velocidad de viaje con la marcha elegida al dar la orden (choice: 50, 75, 100 o -1, postquemadores); con los
     * postquemadores ya encendidos a mano, la de ellos.
     */
    public static int missionSpeed(BattleStack s, OrderType type, Integer choice) {
        if (choice != null && choice == AFTERBURNER_CHOICE || manualAfterburners(s) && !Reconnaissance.is(type)) {
            return afterburnerSpeed(s);   // elegidos en la orden o ya encendidos a mano
        }
        if (choice == null) {
            return missionSpeed(s, type);
        }
        return Math.max(1, (int) Math.floor(s.getShipClass().getSpeed() * s.getSpeedFactor()
                * choice / 100.0));
    }

    /**
     * Velocidad de viaje de una misión que aún no ha empezado: con la marcha de la orden, si la tiene; con los
     * postquemadores encendidos a mano, la de ellos.
     */
    public static int missionSpeed(BattleStack s, OrderType type) {
        if (manualAfterburners(s) && !Reconnaissance.is(type)) {   // el reconocimiento los apaga al salir
            return afterburnerSpeed(s);
        }
        if (type == null || type.getThrottle() <= 0) {
            return speed(s);
        }
        double factor = type.getThrottle() / 100.0;
        return Math.max(1, (int) Math.floor(s.getShipClass().getSpeed() * s.getSpeedFactor() * factor));
    }

    /**
     * Multiplicador de la marcha sobre la velocidad: la marcha es el % de lo que dan los propulsores (la velocidad
     * de la clase es el 100 %; crucero, ×0,75). Con los postquemadores encendidos la marcha no cuenta.
     */
    public static double throttleFactor(BattleStack s) {
        if (afterburnersOn(s)) {
            return 1.0;
        }
        return Math.max(1, throttle(s)) / 100.0;
    }

    /**
     * Velocidad a la que va ahora (sin los modificadores de velocidad, que aplica quien la use): la de los
     * postquemadores si están encendidos; si no, la de la clase por su marcha (la elegida o la que fije la orden).
     */
    public static double currentSpeed(BattleStack s) {
        ShipClass c = s.getShipClass();
        if (afterburnersOn(s)) {
            return Math.max(c.getSpeed(), c.getAfterburnerSpeed());
        }
        return c.getSpeed() * Math.max(1, throttle(s)) / 100.0;
    }

    /**
     * Multiplicador de la marcha sobre la firma (provisional, pendiente de recalcular): marcha / crucero, así que a
     * crucero no cambia (al 100 %, ×1,33; al 50 %, ×0,67). Con los postquemadores encendidos la marcha no cuenta.
     */
    public static double throttleSignatureFactor(BattleStack s) {
        if (afterburnersOn(s)) {
            return 1.0;
        }
        return throttleSignatureFactor(Math.max(1, throttle(s)));
    }

    public static double throttleSignatureFactor(int throttle) {
        return throttle / (double) CRUISE_THROTTLE;
    }

    /** Velocidad del grupo: la de su clase por sus modificadores de velocidad (BattleStack.speedFactor) y su marcha. */
    public static int speed(BattleStack s) {
        return Math.max(1, (int) Math.floor(s.getShipClass().getSpeed() * s.getSpeedFactor() * throttleFactor(s)));
    }

    /**
     * Velocidad a la que viaja ahora, la que ve el jugador: con los postquemadores encendidos, la suya (afterburnerSpeed);
     * si no, la de su marcha (speed).
     */
    public static int travelSpeed(BattleStack s) {
        return afterburnersOn(s) ? afterburnerSpeed(s) : speed(s);
    }

    /**
     * Retirada de un grupo en posición (la artillería que espera su andanada): cancela la orden y se retira en
     * tránsito, a la velocidad de la retirada, a la zona anterior a la suya. Ya en su reserva, solo cancela la orden.
     */
    public static void withdrawFromPosition(BattleStack s, int currentTurn, ZoneGeometry geometry) {
        s.setBarrageTurn(null);
        int destination = defaultRetreatZone(s);
        int back = geometry.travelTurnsFrom(position(s, geometry), destination, withdrawSpeed(s));
        if (back <= 0 || destination == s.getZoneIndex()) {
            return;
        }
        beginRetreat(s, destination, back, currentTurn, false);
    }

    /** Parte del escudo máximo del grupo que puede transferir de una vez. */
    public static final double ENERGY_TRANSFER_FRACTION = 0.25;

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

    /** Un grupo en la ida o en destino puede cancelar su misión replegándose; de vuelta o replegándose, no. */
    public static boolean canCancelMission(BattleStack s) {
        return s.getMissionPhase() == MissionPhase.OUTBOUND || s.getMissionPhase() == MissionPhase.ON_STATION;
    }

    // ---------- Misión cancelada (estado común a todas las misiones) ----------

    /** Marcha a la que vuelve a su origen un grupo con la misión cancelada. */
    public static final int CANCELLED_THROTTLE = 100;

    /** El grupo vuelve a su origen con la misión cancelada (MissionPhase.CANCELLED). */
    public static boolean cancelled(BattleStack s) {
        return s.getMissionPhase() == MissionPhase.CANCELLED;
    }

    /**
     * Cancela la misión de un grupo en la ida o en destino: vuelve a su zona de origen desde donde está, en tránsito,
     * a CANCELLED_THROTTLE. Conserva la orden: su enfriamiento empieza al llegar (advance). Si ya está en su origen,
     * termina en el tick siguiente.
     */
    public static void cancelToOrigin(BattleStack s, int currentTurn, ZoneGeometry geometry) {
        if (!canCancelMission(s) || s.getOriginZone() == null) {
            return;
        }
        int pos = positionAt(s, currentTurn, geometry);
        s.setZoneIndex(geometry.zoneOf(pos));
        s.setPosition(pos);
        s.setMissionPhase(MissionPhase.CANCELLED);
        s.setStatus(StackStatus.IN_TRANSIT);
        s.setDestinationZone(null);
        s.setReturnAtTurn(null);
        s.setAfterburnerFromTurn(null);
        int back = Math.max(0, geometry.travelTurnsFrom(pos, s.getOriginZone(), speed(s)));
        s.setMissionTravelTurns(back);
        s.setArrivesAtTurn(currentTurn + back);
    }

    /**
     * Zona de repliegue más adelantada que se puede elegir: en misión (también de vuelta), la anterior a su origen; en posición, la
     * anterior a la suya (si ya está en su reserva, la propia reserva, que no es un repliegue válido).
     */
    public static int defaultRetreatZone(BattleStack s) {
        boolean inMission = canCancelMission(s) || s.getMissionPhase() == MissionPhase.RETURNING || cancelled(s);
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
        if (travelLeg(s) != null) {
            return ZoneGeometry.STANDARD.zoneOf(positionAt(s, turn));
        }
        Integer to = switch (s.getMissionPhase()) {
            case OUTBOUND -> s.getDestinationZone();
            case RETURNING, CANCELLED -> s.getOriginZone();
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

    /** Posición del grupo en el eje cuando está quieto (o al empezar el tramo de viaje en curso). */
    public static int position(BattleStack s) {
        return position(s, ZoneGeometry.STANDARD);
    }

    public static int position(BattleStack s, ZoneGeometry g) {
        return s.getPosition() != null ? s.getPosition() : g.center(s.getZoneIndex());
    }

    /** Está viajando (ida o vuelta de una misión, o una retirada): no está parado en una zona. */
    public static boolean traveling(BattleStack s) {
        return travelLeg(s) != null;
    }

    /** Zona hacia la que viaja en el tramo en curso (ida o vuelta), o null si no viaja. */
    private static Integer travelLeg(BattleStack s) {
        if (s.getMissionPhase() == null || s.getMissionTravelTurns() <= 0 || s.getArrivesAtTurn() == null) {
            return null;
        }
        return switch (s.getMissionPhase()) {
            case OUTBOUND -> s.getDestinationZone();
            case RETURNING, CANCELLED -> s.getOriginZone();
            default -> null;
        };
    }

    /**
     * Posición en el eje en ese turno: en viaje, en línea recta de donde salió al centro de su destino, según lo
     * recorrido; quieto, la suya.
     */
    public static int positionAt(BattleStack s, int turn) {
        return positionAt(s, turn, ZoneGeometry.STANDARD);
    }

    public static int positionAt(BattleStack s, int turn, ZoneGeometry g) {
        Integer to = travelLeg(s);
        if (to == null) {
            return position(s, g);
        }
        int travel = s.getMissionTravelTurns();
        int elapsed = travel - (s.getArrivesAtTurn() - turn);
        return g.positionAt(position(s, g), to, elapsed, travel);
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
     * Avanza la misión. geometry: con ella, el bombardeo (covertStrike) vuelve con los postquemadores; sin
     * ella, al ritmo de la ida.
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
                        // Misión cumplida: vuelve con los postquemadores encendidos (más velocidad y más firma), salvo
                        // el reconocimiento, que vuelve sigiloso a su marcha.
                        int back = s.getMissionTravelTurns();
                        if (geometry != null) {
                            back = geometry.travelTurnsFrom(position(s, geometry), s.getOriginZone(),
                                    stealthyReturn(order) ? travelSpeed(s) : afterburnerSpeed(s));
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
            case CANCELLED:   // la misión cancelada termina al llegar a su origen (con el enfriamiento de su orden)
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
        s.setAfterburnerFromTurn(null);
        s.setMissionThrottle(null);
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
