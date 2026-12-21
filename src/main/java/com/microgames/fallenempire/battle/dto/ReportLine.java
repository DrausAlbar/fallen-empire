package com.microgames.fallenempire.battle.dto;

import com.microgames.fallenempire.battle.report.RoundReport;

/**
 * Informe de una ronda (las más recientes primero): report = null si es de un formato anterior; live = la ronda en
 * curso, que se va llenando con cada UT.
 */
public record ReportLine(int round, RoundReport report, boolean live) {
}
