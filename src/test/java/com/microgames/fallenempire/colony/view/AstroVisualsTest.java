package com.microgames.fallenempire.colony.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;

/**
 * Claves visuales: cada código del catálogo da una clave que existe de verdad en los dibujos del navegador
 * (planeta-3d.js, sector-imagen.js) y en los colores de data-brillo (colonias-web.css); lo desconocido, la reserva.
 */
class AstroVisualsTest {

    private static final Path STATIC = Path.of("src/main/resources/static");

    @Test
    void knownCodesGiveTheirKeyAndUnknownOnesTheFallback() {
        assertEquals("continental", AstroVisuals.planet("PLA01"));
        assertEquals("gigante-azul", AstroVisuals.star("EST05"));
        assertEquals("inicial", AstroVisuals.sector("SEC06"));
        assertEquals(AstroVisuals.FALLBACK_PLANET, AstroVisuals.planet("PLA99"));
        assertEquals(AstroVisuals.FALLBACK_STAR, AstroVisuals.star(null));
        assertEquals(AstroVisuals.FALLBACK_SECTOR, AstroVisuals.sector("SEC99"));
    }

    @Test
    void beltsKeepTheirGlowButAreDrawnAsRockyPlanets() {
        assertEquals("cinturon", AstroVisuals.planet("PLA08"));
        assertEquals("rocoso", AstroVisuals.planetModel("PLA08"));
        assertEquals("helado", AstroVisuals.planetModel("PLA04"));
    }

    @Test
    void everyKeyExistsInTheBrowserDrawingsAndGlowColors() throws IOException {
        String planets = Files.readString(STATIC.resolve("js/planeta-3d.js"));
        String sectors = Files.readString(STATIC.resolve("js/sector-imagen.js"));
        String css = Files.readString(STATIC.resolve("css/colonias-web.css"));
        List<String> missing = new ArrayList<>();
        for (String code : AstroVisuals.PLANETS.keySet()) {
            check(missing, planets, AstroVisuals.planetModel(code), "planeta-3d.js (TIPOS)");
            if (!css.contains("[data-brillo=\"" + AstroVisuals.planet(code) + "\"]")) {
                missing.add(AstroVisuals.planet(code) + " en data-brillo");
            }
        }
        for (String key : AstroVisuals.STARS.values()) {
            check(missing, planets, key, "planeta-3d.js (ESTRELLAS)");
            if (!css.contains("[data-brillo=\"" + key + "\"]")) {
                missing.add(key + " en data-brillo");
            }
        }
        for (String key : AstroVisuals.SECTORS.values()) {
            check(missing, sectors, key, "sector-imagen.js (TIPOS)");
        }
        assertTrue(missing.isEmpty(), "Claves sin dibujo: " + missing);
    }

    /** La clave aparece como propiedad de un objeto JS: {@code clave: {} o {@code 'clave': {}. */
    private static void check(List<String> missing, String js, String key, String where) {
        Pattern p = Pattern.compile("(^|[\\s{,])'?" + Pattern.quote(key) + "'?\\s*:\\s*\\{", Pattern.MULTILINE);
        if (!p.matcher(js).find()) {
            missing.add(key + " en " + where);
        }
    }
}
