package com.microgames.fallenempire.battle.rules;

import com.microgames.fallenempire.battle.entities.SideRole;

/** Reglas fijas de la batalla y funciones auxiliares puras (sin BD). */
public final class BattleRules {

    /**
     * Parte del grupo que ejecuta una orden: siempre el grupo entero. Para mandar solo una parte, primero se divide
     * (BattleOrderService.splitGroup) y se da la orden al grupo nuevo.
     */
    public static final int WHOLE_GROUP_PERCENT = 100;

    /** Tope de grupos por bando: evita subdividir sin fin. */
    public static final int MAX_GROUPS_PER_SIDE = 30;

    // ---------- Tiempo de la batalla: tick < ronda < fase ----------
    // El tick es la unidad mínima (internamente, el antiguo "turno": Battle.turnNumber cuenta ticks). Es tiempo real:
    // TICK_SECONDS segundos, sea cual sea la velocidad de la partida. Una ronda son TICKS_PER_ROUND ticks y una fase,
    // ROUNDS_PER_PHASE rondas. Todos los tiempos de la batalla se guardan como números enteros de ticks.

    /**
     * Nombre del tick para el jugador: unidad de tiempo, abreviada UT (invariable: "1 UT", "3 UT"; femenino: "la UT
     * 12", "esta UT"). En el código y en la herramienta de administración se sigue llamando tick.
     */
    public static final String TIME_UNIT = "UT";
    public static final String TIME_UNIT_NAME = "unidad de tiempo";
    public static final String TIME_UNIT_NAME_PLURAL = "unidades de tiempo";

    /** Una duración en UT para el jugador: "3 UT". */
    public static String ut(long n) {
        return n + " " + TIME_UNIT;
    }

    /** Segundos reales que dura un tick. */
    public static final int TICK_SECONDS = 5;
    public static final int TICKS_PER_ROUND = 60;
    public static final int ROUNDS_PER_PHASE = 6;
    public static final int TICKS_PER_PHASE = TICKS_PER_ROUND * ROUNDS_PER_PHASE;

    /** Rondas que dura como mucho una batalla: al resolver su último tick se decide por el casco que queda. */
    public static final int MAX_ROUNDS = 200;
    public static final int MAX_TICKS = MAX_ROUNDS * TICKS_PER_ROUND;

    /** Ronda (desde 1) a la que pertenece un tick (desde 1). */
    public static int roundOfTick(int tick) {
        return tick <= 0 ? 1 : (tick - 1) / TICKS_PER_ROUND + 1;
    }

    /** Fase (desde 1) a la que pertenece un tick (desde 1). */
    public static int phaseOfTick(int tick) {
        return (roundOfTick(tick) - 1) / ROUNDS_PER_PHASE + 1;
    }

    /** Ronda en curso cuando ya se han resuelto ticksDone ticks (la del próximo tick), sin pasar de la última. */
    public static int currentRound(int ticksDone) {
        return Math.min(MAX_ROUNDS, roundOfTick(Math.max(0, ticksDone) + 1));
    }

    /** Ticks ya resueltos de la ronda en curso (0..TICKS_PER_ROUND-1). */
    public static int ticksIntoRound(int ticksDone) {
        return Math.max(0, ticksDone) % TICKS_PER_ROUND;
    }

    /** Duración de un tick en segundos de juego (el reloj de la partida va a speedFactor): TICK_SECONDS reales. */
    public static int tickGameSeconds(double speedFactor) {
        return Math.max(1, (int) Math.round(TICK_SECONDS * speedFactor));
    }

    // Órdenes y estrategias, en rediseño para el sistema de ticks: el código sigue ahí. De las órdenes solo se
    // ofrecen y se admiten las que tienen categoría (movimientos y misiones: OrderType.category); las antiguas, no.
    // De las estrategias solo hay una, sin efectos (BattleStrategyService), y se elige por fase.
    public static final boolean ORDERS_ENABLED = true;
    public static final boolean STRATEGIES_ENABLED = true;

    public static boolean orderEnabled(com.microgames.fallenempire.battle.entities.OrderType type) {
        return ORDERS_ENABLED && type != null && type.getCategory() != null;
    }

    /** Orden del menú: por categoría (movimientos y luego misiones), por su posición en ella y por id. */
    public static final java.util.Comparator<com.microgames.fallenempire.battle.entities.OrderType> MENU_ORDER =
            java.util.Comparator.comparingInt((com.microgames.fallenempire.battle.entities.OrderType t) ->
                            t.getCategory() == null ? Integer.MAX_VALUE : t.getCategory().ordinal())
                    .thenComparingInt(com.microgames.fallenempire.battle.entities.OrderType::getMenuOrder)
                    .thenComparing(com.microgames.fallenempire.battle.entities.OrderType::getId,
                            java.util.Comparator.nullsLast(java.util.Comparator.naturalOrder()));

    /**
     * Al llegar a MAX_TICKS gana quien conserve al menos 3 de casco por cada 2 del rival (TURN_LIMIT_HULL_RATIO);
     * si no, empate. Victoria provisional, hasta que haya objetivos.
     */
    public static final double TURN_LIMIT_HULL_RATIO = 1.5;

    public static final int FIRST_ZONE = 0;
    public static final int LAST_ZONE = 8;

    /**
     * El campo es un eje continuo de AXIS_LENGTH unidades partido en las 9 zonas, con estos anchos (de la reserva del
     * atacante a la del defensor; Tierra de nadie y las retaguardias, más anchas). Cada grupo tiene su posición entera
     * en el eje y los viajes van al centro de la zona de destino (maneuvers/ZoneGeometry).
     */
    public static final int AXIS_LENGTH = 3000;
    public static final int[] ZONE_WIDTHS = { 250, 400, 300, 300, 500, 300, 300, 400, 250 };
    /**
     * Unidades del eje que recorre por tick cada punto de velocidad: las velocidades de las clases (que siguen sirviendo
     * para la agilidad) se multiplican por esto al viajar.
     */
    public static final double TRAVEL_SPEED_FACTOR = 1.0;

    private BattleRules() {
    }

    /** Naves que ejecutan la orden: redondeo hacia arriba, mínimo 1, nunca más que el grupo. */
    public static int shipsSent(int shipCount, int percent) {
        int sent = (shipCount * percent + 99) / 100;
        return Math.max(1, Math.min(shipCount, sent));
    }

    /** Profundidad relativa al propio bando: 0 = tu reserva ... 8 = reserva enemiga. */
    public static int depth(SideRole role, int zoneIndex) {
        return role == SideRole.ATTACKER ? zoneIndex : LAST_ZONE - zoneIndex;
    }

    /** zoneOffset positivo = hacia el enemigo: sube el índice para el atacante y lo baja para el defensor. */
    public static int destinationZone(SideRole role, int originZone, int zoneOffset) {
        return role == SideRole.ATTACKER ? originZone + zoneOffset : originZone - zoneOffset;
    }

    public static boolean isValidZone(int zoneIndex) {
        return zoneIndex >= FIRST_ZONE && zoneIndex <= LAST_ZONE;
    }
}
