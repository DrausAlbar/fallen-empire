package com.microgames.fallenempire.battle.dto;

import java.util.List;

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
        long orderWindowSeconds,     // segundos REALES que dura una UT completa (barra de progreso)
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
        boolean enemyReady,          // el rival ya ha pulsado "Empezar" (el bot siempre)
        ObjectiveView objectiveState) {   // zona del objetivo y moral; null si la batalla no tiene objetivo

    /** Nombre y avatar de un jugador (o del bot) y su papel en la batalla. */
    public record PlayerTag(String name, String icon, String role, String record) {   // record: "12 V · 5 D", null para el bot
    }
}
