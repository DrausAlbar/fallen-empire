package com.microgames.fallenempire.battle.mechanics.movement;

import com.microgames.fallenempire.battle.mechanics.propulsion.Afterburners;
import com.microgames.fallenempire.battle.missions.MissionRegistry;
import java.util.List;
import com.microgames.fallenempire.battle.entities.BattleStack;
import com.microgames.fallenempire.battle.entities.MissionPhase;
import com.microgames.fallenempire.battle.entities.OrderType;
import com.microgames.fallenempire.battle.entities.ShipClass;
import com.microgames.fallenempire.battle.missions.common.MissionRules;
import com.microgames.fallenempire.battle.missions.common.MissionLifecycle;

/**
 * Marcha y velocidades de un grupo: la marcha que cuenta (la de su misión, la de la misión cancelada o la suya),\n * las que se pueden elegir y la velocidad que da (de viaje y actual, con los postquemadores).
 */
public final class Throttle {

    private Throttle() {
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
        if (Afterburners.afterburnersOn(s)) {
            return "Postquemadores";
        }
        int t = throttle(s);
        String name = throttleName(t);
        return name == null ? t + " %" : name + " · " + t + " %";
    }

    /**
     * Marcha efectiva: una misión con marcha propia (OrderType.throttle) la usa en la ida y en destino; si no, la que
     * tenga el grupo.
     */
    public static int throttle(BattleStack s) {
        if (MissionRules.cancelledPenalized(s)) {
            return MissionLifecycle.CANCELLED_THROTTLE;   // misión cancelada: vuelve a su origen a esta marcha
        }
        int fixed = MissionRegistry.of(s).throttle(s);
        if (fixed > 0) {
            return fixed;   // la que fija la misión (el bombardeo: la de la ida, sin detectar o detectado)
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
        return s.getThrottle();
    }
    /**
     * Velocidad de viaje con la marcha elegida al dar la orden (choice: 50, 75, 100 o -1, postquemadores); con los
     * postquemadores ya encendidos a mano, la de ellos.
     */
    public static int missionSpeed(BattleStack s, OrderType type, Integer choice) {
        if (choice != null && choice == AFTERBURNER_CHOICE || Afterburners.manualAfterburners(s) && !MissionLifecycle.locksControlsOnLaunch(type)) {
            return Afterburners.afterburnerSpeed(s);   // elegidos en la orden o ya encendidos a mano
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
        if (Afterburners.manualAfterburners(s) && !MissionLifecycle.locksControlsOnLaunch(type)) {   // el reconocimiento y el bombardeo los apagan
            return Afterburners.afterburnerSpeed(s);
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
        if (Afterburners.afterburnersOn(s)) {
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
        if (Afterburners.afterburnersOn(s)) {
            return Math.max(c.getSpeed(), c.getAfterburnerSpeed());
        }
        return c.getSpeed() * Math.max(1, throttle(s)) / 100.0;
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
        return Afterburners.afterburnersOn(s) ? Afterburners.afterburnerSpeed(s) : speed(s);
    }

}
