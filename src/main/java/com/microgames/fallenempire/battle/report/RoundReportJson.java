package com.microgames.fallenempire.battle.report;

import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.json.JsonMapper;

/**
 * Guarda y lee el informe de una ronda de un bando (BattleTurnLog.summaryAttacker / summaryDefender) como JSON.
 * Los informes de formatos anteriores no se leen: read devuelve null y la vista avisa de que no está disponible.
 */
public final class RoundReportJson {

    private static final JsonMapper MAPPER = JsonMapper.builder()
            .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
            .build();

    private RoundReportJson() {
    }

    public static String write(RoundReport report) {
        return MAPPER.writeValueAsString(report);
    }

    /** El informe guardado, o null si es de un formato anterior (sin ronda) o no se puede leer. */
    public static RoundReport read(String text) {
        if (text == null || !text.startsWith("{")) {
            return null;
        }
        try {
            RoundReport r = MAPPER.readValue(text, RoundReport.class);
            return r.round() > 0 ? r : null;
        } catch (RuntimeException e) {
            return null;
        }
    }
}
