package com.microgames.fallenempire.battle.dto;

import java.util.List;

import com.microgames.fallenempire.battle.services.TurnSummaryBuilder;

/**
 * Datos de la pantalla de batalla, calculados en el servidor.
 * Solo contiene lo que el jugador puede saber: del enemigo no hay cifras de naves, solo contactos detectados,
 * un indicador general y el número de grupos aún sin detectar ("contacto incierto").
 */
public record BattleView(
        Long battleId,
        Long gameId,
        int turn,                    // turno que se está a punto de resolver (el de las órdenes que se dan ahora)
        boolean finished,
        String resultLabel,          // null mientras la batalla sigue
        String endReasonLabel,
        boolean ordersOpen,
        long secondsToOrders,        // segundos REALES hasta el cierre de órdenes (ya depende de la velocidad actual)
        long orderWindowSeconds,     // segundos REALES que dura el plazo completo de un turno (barra de progreso)
        double speedFactor,
        SideStats own,
        PlayerTag ownPlayer,         // jugador de cada bando (nombre y avatar), encima de su lado del campo
        PlayerTag enemyPlayer,
        int enemyContacts,           // grupos enemigos con la posición fijada (nivel 1 o 2)
        int undetectedEnemies,       // grupos enemigos sin información calculada todavía (antes del primer turno)
        List<ZoneView> zones,
        List<StackView> stacks,
        List<ReportLine> reports,
        boolean spectator,           // personal viendo una batalla en la que no juega: lo ve todo, sin órdenes
        String viewRole,             // bando desde el que se ve (ATTACKER / DEFENDER)
        StrategyView strategy,       // estrategia del bando propio (y el selector del próximo ciclo)
        StrategyView enemyStrategy,  // la del enemigo: solo para el espectador (null para el jugador)
        String battleType,           // tipo de batalla (BattleGoal), entre los dos jugadores
        String objective,            // objetivo de la batalla, debajo del tipo
        String place,                // lugar de la batalla ("Sector Ardent"), null en las antiguas
        boolean waitingStart,        // pantalla previa: algún bando aún no ha pulsado "Empezar"
        boolean ownReady,            // el bando propio ya ha pulsado "Empezar"
        boolean enemyReady) {        // el rival ya ha pulsado "Empezar" (el bot siempre)

    /**
     * Estrategia de un bando: la actual (null antes del primer turno) y hasta qué turno dura, la elegida para el
     * próximo ciclo (null = sigue la actual) y las que se pueden elegir.
     */
    public record StrategyView(String currentName, String currentDescription, int endsAtTurn, Long pendingId,
                               String pendingName, List<StrategyOption> options, boolean canChoose) {
    }

    public record StrategyOption(Long id, String name, String description, int cost, boolean selected) {
    }

    /** Nombre y avatar de un jugador (o del bot) y su papel en la batalla. */
    public record PlayerTag(String name, String icon, String role, String record) {   // record: "12 V · 5 D", null para el bot
    }

    public record SideStats(int morale, int supplies, int commandPoints, int ships) {
    }

    /** Zonas ordenadas desde tu reserva hasta la reserva enemiga. */
    /** ownGroups y enemyGroups: las mismas tarjetas, agrupadas por clase (o tamaño) y ordenadas para el mapa. */
    public record ZoneView(String name, List<UnitCard> own, List<UnitCard> enemy,
                           List<CardGroup> ownGroups, List<CardGroup> enemyGroups) {
    }

    /** Tarjetas de una zona del mismo tipo: label ("Crucero", "Grupo pequeño", "Últimos contactos") y cuántas naves suman (0 si no se sabe). */
    public record CardGroup(String label, int ships, List<UnitCard> cards) {
    }

    /**
     * Rectángulo de un grupo en el gráfico.
     * Propio: stackId, naves, casco y escudo (%), estado y misión; info = -1.
     * Enemigo: título (clase si está identificado, si no "Grupo pequeño/mediano/grande"), statusLabel = lo que se
     * sabe, detail = número de naves (aproximado o exacto; null si aún no se conoce), naves = 0, porcentajes = -1
     * salvo con información completa, e info = información acumulada (0-100).
     * name: nombre corto del grupo ("CL-3"; en enemigos, un indicativo que no revela nada, "K07").
     * weapons: estado de las dos armas (solo en los propios; vacío en enemigos).
     */
    public record UnitCard(Long stackId, String name, String title, int ships, int hullPercent, int shieldPercent,
                           String statusLabel, String detail, boolean enemy, boolean identified, boolean hasOrder,
                           int info, String statusKind,   // statusKind: color del estado (null en enemigos)
                           List<WeaponView> weapons,
                           Exposure exposure,     // propios: lo que el enemigo sabe de él; enemigos: lo que sabes tú
                           String icon) {         // insignia (/images/ships/<icon>.svg): la clase o, con solo contacto, el tamaño
    }

    /**
     * Lo que el enemigo sabe de un grupo propio, por niveles: label ("Solo contacto", "Posición fijada",
     * "Identificado", "Número exacto", "Información completa") y kind para el color (contact, position, identified,
     * exact o full).
     */
    /** Exposición de un grupo propio: lo que el enemigo sabe de él, por niveles (1 solo contacto … 5 información completa). */
    public record Exposure(String label, String kind, int level, String icon) {
        public static final int MAX_LEVEL = 5;
    }

    public record StackView(
            Long id,
            String name,                 // nombre corto del grupo ("CL-3")
            String className,
            String zoneName,
            int ships,
            int hullPercent,
            int shieldPercent,
            String statusLabel,
            String statusKind,           // position, mission, transit, returning o retreat (color del estado)
            String missionLabel,         // null si no tiene misión
            List<WeaponView> weapons,    // arma 1 (corta distancia) y arma 2 (distancia)
            Exposure exposure,           // lo que el enemigo sabe de este grupo
            String givenOrder,          // orden ya dada para este turno (null si no hay)
            List<OrderOption> options,   // vacío si no se pueden dar órdenes
            List<TargetOption> targets,
            Details details,
            String silhouette,
            String throttle,             // marcha actual: "Crucero · 75 %", "Postquemadores"...
            int selectedThrottle,        // marcha elegida por el jugador (50, 75 o 100)
            String throttleNote) {       // null, o por qué la marcha actual no es la elegida (una orden la fija)
    }

    /**
     * Datos ampliados de un grupo propio: casco y escudo en números (actual y máximo del grupo), regeneración del
     * escudo, blindaje, agilidad, firma, velocidad y sus sensores (tipo, descripción y potencia).
     */
    public record Details(long hull, long hullMax, long shield, long shieldMax, long shieldRegen,
                          int armor, String agility, int signature, int speed,
                          String sensorType, String sensorDescription, int sensors,
                          String size, String acquisition, int missileDefense, int shieldHardness,
                          int sensorFalloff,                 // % de la potencia que se conserva por zona de distancia
                          List<SensorRange> sensorRanges,    // equilibrio de información por distancia y tamaño del blanco
                          String wave, String waveDescription) {   // tipo de onda de los sensores
    }

    /** Tope de información que dan los sensores a una distancia (0 = misma zona), para blancos pequeño, mediano y grande. */
    public record SensorRange(int distance, List<SensorCap> caps) {
    }

    /** kind: nivel que alcanza ese tope (contact, position, identified, status o full), para colorearlo. */
    public record SensorCap(int value, String kind) {
    }

    /** Dato de la ficha de un componente o de una orden: nombre, valor y una explicación corta (puede ser null). */
    public record Fact(String label, String value, String hint) {
    }

    /** Eficacia de un arma a una distancia (0 = misma zona); percent -1 si no llega. */
    public record RangeCell(int distance, int percent) {
    }

    /**
     * Arma de una ranura del grupo propio: tipo, armas por nave, recarga y turnos que faltan para disparar.
     * state: Recargando, Disparando, Fijado, Apuntando o Sin blanco; stateKind: su color (reload, fire, locked, aim o
     * idle); target: nombre del blanco (null si no tiene); ammo: munición (marcador hasta que existan los suministros).
     */
    public record WeaponView(int slot, String name, int mounts, int cooldownTurns, int turnsToReady,
                             String state, String stateKind, String target, String ammo,
                             int damage, int penetration, boolean missile,
                             List<RangeCell> ranges,     // esquive por distancia (0..4) contra un blanco de agilidad 1; vacío si no se muestra
                             List<Fact> facts,           // ficha completa del arma; vacía en los enemigos
                             boolean service,            // bahía de servicio: repara, no dispara
                             int ammoPercent,            // munición que le queda (cargador y reserva) en %; -1 si no se muestra
                             int aimPercent,             // fijación sobre su mejor blanco respecto a su umbral, en %; -1 si no apunta
                             List<ChannelView> channels, // canales de su computadora de tiro (vacío en enemigos y bahías)
                             List<TargetChoice> choices) {   // blancos que puede seguir, para cambiar a uno (vacío si no se muestra)
    }

    /** Un canal de la computadora de tiro: a quién sigue, su barra (% del umbral) y los turnos que le faltan. */
    public record ChannelView(String channel, Long targetId, String target, String targetClass, int percent,
                              String eta) {
    }

    /**
     * Un blanco que el arma puede seguir: indicativo, clase o tamaño, distancia, el canal que ya lo sigue (null si
     * ninguno), su barra y los turnos que tardaría en fijarlo si pasa al canal Sostenido; requested: ya pedido.
     */
    public record TargetChoice(Long id, String name, String targetClass, String distance, String channel, int percent,
                               String eta, boolean requested) {
    }

    public record OrderOption(Long orderTypeId, String name, boolean available, String reason, String hint,
                              String targetKind, List<Integer> percents,
                              boolean selected,     // targetKind: null, "ALLY", "ENEMY" o "ZONE"; selected: marcada por defecto (Mantener posición)
                              List<String> missionScale,     // valor y riesgo por porcentaje (reconocimiento); vacío si no aplica
                              List<Fact> facts,              // datos de la orden: naves, destino, duración, enfriamiento...
                              String group,                  // tipo de orden en el menú: Ataque, Acciones, Reconocimiento, Movimiento u Otras
                              List<SpeedOption> speeds) {    // marchas que se pueden elegir (el avance); vacío si no aplica
    }

    /** Marcha que se puede elegir al dar la orden: value 50, 75, 100 o -1 (postquemadores). */
    public record SpeedOption(int value, String label, boolean preferred) {
    }

    /** preferred: opción marcada por defecto en su selector (el reconocimiento, a la zona más lejana). */
    public record TargetOption(Long id, String label, String kind, boolean preferred) {
        public TargetOption(Long id, String label, String kind) {
            this(id, label, kind, false);
        }
    }

    /** Resumen de un turno ya resuelto (el más reciente primero). json solo para el personal; null para el resto. */
    /**
     * Resumen de un turno: report (por grupos) en los turnos nuevos; lines (texto) en los anteriores a ese formato.
     */
    public record ReportLine(int turn, TurnSummaryBuilder.SideTurnReport report, List<String> lines) {
    }
}
