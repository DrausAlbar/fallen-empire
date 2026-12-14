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
        double speedFactor,
        SideStats own,
        String enemyIndicator,
        int enemyContacts,           // grupos enemigos detectados (nivel 1 o 2)
        int undetectedEnemies,       // grupos enemigos sin detectar en absoluto
        List<ZoneView> zones,
        List<StackView> stacks,
        List<ReportLine> reports) {

    public record SideStats(int morale, int supplies, int intelligence, int commandPoints, int ships) {
    }

    /** Zonas ordenadas desde tu reserva hasta la reserva enemiga. */
    public record ZoneView(String name, List<UnitCard> own, List<UnitCard> enemy) {
    }

    /**
     * Rectángulo de un grupo en el gráfico.
     * Propio: stackId, naves, casco y escudo (%), estado y misión. Enemigo: solo título (clase o "Contacto sin
     * identificar"); naves = 0 y porcentajes = -1 porque no se conocen.
     */
    public record UnitCard(Long stackId, String title, int ships, int hullPercent, int shieldPercent,
                           String statusLabel, String detail, boolean enemy, boolean identified, boolean hasOrder) {
    }

    public record StackView(
            Long id,
            String className,
            String zoneName,
            int ships,
            int hullPercent,
            int shieldPercent,
            String statusLabel,
            String missionLabel,         // null si no tiene misión
            String givenOrder,           // orden ya dada para este turno (null si no hay)
            List<OrderOption> options,   // vacío si no se pueden dar órdenes
            List<TargetOption> targets) {
    }

    public record OrderOption(Long orderTypeId, String name, boolean available, String reason,
                              boolean needsTarget, List<Integer> percents) {
    }

    public record TargetOption(Long id, String label) {
    }

    /** Resumen de un turno ya resuelto (el más reciente primero). json solo para el personal; null para el resto. */
    public record ReportLine(int turn, List<String> lines, String json) {
    }
}
