package com.microgames.fallenempire.admin;

import org.junit.jupiter.api.Test;

import com.microgames.fallenempire.testsupport.GoldenFiles;

/**
 * Huella de la pestaña Mecánicas de la herramienta (AdminCatalogService.mechanics): cada sección con su texto, reglas
 * y pasos, tal como se muestran. Protege la fase 10 (los textos pasan a cada mecánica): mover un texto no lo cambia.
 * mechanics() solo lee constantes, así que no necesita repositorios.
 */
class MechanicsGoldenTest {

    @Test
    void mechanicsTabIsUnchanged() {
        AdminCatalogService catalog = new AdminCatalogService(null, null, null, null, null);
        StringBuilder out = new StringBuilder();
        for (AdminView.Section s : catalog.mechanics()) {
            out.append("== ").append(s.id()).append(" | ").append(s.icon()).append(" | ").append(s.title()).append('\n');
            if (s.text() != null) {
                out.append(s.text()).append('\n');
            }
            for (AdminView.Rule r : s.rules()) {
                out.append("  - ").append(r.name()).append(" = ").append(r.value());
                if (r.note() != null) {
                    out.append(" :: ").append(r.note());
                }
                out.append('\n');
            }
            for (String step : s.steps()) {
                out.append("  * ").append(step).append('\n');
            }
            out.append('\n');
        }
        GoldenFiles.check("mechanics", out.toString());
    }
}
