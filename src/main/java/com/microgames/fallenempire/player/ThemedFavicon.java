package com.microgames.fallenempire.player;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

import org.springframework.stereotype.Component;

/**
 * Favicon (estrella imperial fracturada) con los colores del tema del perfil de la web.
 * Un favicon no recibe el CSS de la página: el SVG de {@code static/images/favicon.svg} está dibujado con los colores
 * del tema por defecto ("Cielo") y aquí se cambian por los del jugador y se sirve como {@code data:} URI en el
 * {@code <link rel="icon">} de las cabeceras ({@code fe_favicon} en fragments/fe_fr.html). Lo usan las plantillas
 * con {@code ${faviconHref}} (GlobalModelAdvice).
 */
@Component
public class ThemedFavicon {

    static final String RESOURCE = "static/images/favicon.svg";

    /** Color de acento con el que está dibujado el SVG (tema "Cielo"). */
    static final String ACCENT_IN_SVG = "#38BDF8";

    /** Color de base con el que está dibujado el SVG (tema "Cielo"). */
    static final String BASE_IN_SVG = "#0F172A";

    static final String DATA_URI_PREFIX = "data:image/svg+xml,";

    private final String svg;

    public ThemedFavicon() {
        this.svg = compact(readResource());
    }

    /** {@code data:} URI del favicon con el tema del perfil (el de por defecto si no hay perfil). */
    public String href(WebProfile profile) {
        WebProfile p = profile != null ? profile : WebProfile.DEFAULT;
        return dataUri(svg, p.themeAccent(), p.themeBase());
    }

    /** SVG con los colores del tema en lugar de los del tema por defecto. */
    static String paint(String svg, String accent, String base) {
        return svg.replace(ACCENT_IN_SVG, accent).replace(BASE_IN_SVG, base);
    }

    /** SVG pintado y codificado como {@code data:} URI (los espacios como %20, no '+'). */
    static String dataUri(String svg, String accent, String base) {
        return DATA_URI_PREFIX + URLEncoder.encode(paint(svg, accent, base), StandardCharsets.UTF_8).replace("+", "%20");
    }

    /** Quita comentarios y saltos de línea, para que la URI sea más corta. */
    static String compact(String svg) {
        return svg.replaceAll("(?s)<!--.*?-->", "").replaceAll("\\s*\\R\\s*", " ").trim();
    }

    private static String readResource() {
        try (InputStream in = ThemedFavicon.class.getClassLoader().getResourceAsStream(RESOURCE)) {
            if (in == null) {
                throw new IllegalStateException("Falta el favicon: " + RESOURCE);
            }
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
