package com.microgames.fallenempire.battle.services;

import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.json.JsonMapper;

import com.microgames.fallenempire.battle.services.TurnSummaryBuilder.SideTurnReport;

/**
 * Guarda y lee el resumen de un turno de un bando (BattleTurnLog.summaryAttacker / summaryDefender) como JSON.
 * Los turnos anteriores a este formato tienen texto plano: read devuelve null y se muestran tal cual.
 */
public final class TurnReportJson {

    private static final JsonMapper MAPPER = JsonMapper.builder()
            .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
            .build();

    private TurnReportJson() {
    }

    public static String write(SideTurnReport report) {
        return MAPPER.writeValueAsString(report);
    }

    /** El resumen guardado, o null si es texto del formato antiguo (o no se puede leer). */
    public static SideTurnReport read(String text) {
        if (text == null || !text.startsWith("{")) {
            return null;
        }
        try {
            return MAPPER.readValue(text, SideTurnReport.class);
        } catch (RuntimeException e) {
            return null;
        }
    }
}
