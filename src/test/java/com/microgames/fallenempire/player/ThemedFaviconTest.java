package com.microgames.fallenempire.player;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;

class ThemedFaviconTest {

    private final ThemedFavicon favicon = new ThemedFavicon();

    private static String decode(String href) {
        assertTrue(href.startsWith(ThemedFavicon.DATA_URI_PREFIX));
        return URLDecoder.decode(href.substring(ThemedFavicon.DATA_URI_PREFIX.length()), StandardCharsets.UTF_8);
    }

    @Test
    void elSvgDelRecursoUsaLosColoresDelTemaPorDefecto() {
        String svg = decode(favicon.href(WebProfile.DEFAULT));
        assertTrue(svg.contains(ThemedFavicon.ACCENT_IN_SVG));
        assertTrue(svg.contains(ThemedFavicon.BASE_IN_SVG));
        assertTrue(svg.startsWith("<svg"));
        assertFalse(svg.contains("<!--"));
    }

    @Test
    void pintaElFaviconConLosColoresDelTemaDelJugador() {
        WebProfile ambar = WebProfile.of(1, 3);
        String svg = decode(favicon.href(ambar));
        assertTrue(svg.contains(ambar.themeAccent()));
        assertTrue(svg.contains(ambar.themeBase()));
        assertFalse(svg.contains(ThemedFavicon.ACCENT_IN_SVG));
        assertFalse(svg.contains(ThemedFavicon.BASE_IN_SVG));
    }

    @Test
    void sinPerfilUsaElTemaPorDefecto() {
        assertEquals(favicon.href(WebProfile.DEFAULT), favicon.href(null));
    }

    @Test
    void laUriNoLlevaCaracteresQueRompanElAtributo() {
        String href = favicon.href(WebProfile.DEFAULT).substring(ThemedFavicon.DATA_URI_PREFIX.length());
        for (String c : new String[] {"<", ">", "\"", "#", " ", "+"}) {
            assertFalse(href.contains(c), "la URI contiene " + c);
        }
    }

    @Test
    void compactQuitaComentariosYSaltosDeLinea() {
        assertEquals("<svg> <rect/> </svg>", ThemedFavicon.compact("<svg>\n  <!-- x -->\n  <rect/>\n</svg>\n"));
    }
}
