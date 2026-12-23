package com.microgames.fallenempire.colony.view;

import java.util.Map;

/**
 * Claves visuales de los lugares para la web de colonias: traducen el código del catálogo (PLA01, EST03, SEC06…) a la
 * clave que entienden los dibujos del navegador ({@code static/js/planeta-3d.js} para planetas y estrellas,
 * {@code static/js/sector-imagen.js} para sectores) y los colores de {@code data-brillo} de
 * {@code static/css/colonias-web.css}. Un código que no está aquí (un tipo nuevo creado en la herramienta) usa la clave
 * de reserva hasta que tenga dibujo propio. Puras.
 */
public final class AstroVisuals {

    /** Tipos de planeta del catálogo de lugares → clave de {@code TIPOS} de planeta-3d.js (y de data-brillo). */
    static final Map<String, String> PLANETS = Map.of(
            "PLA01", "continental",
            "PLA02", "oceanico",
            "PLA03", "desertico",
            "PLA04", "helado",
            "PLA05", "volcanico",
            "PLA06", "rocoso",
            "PLA07", "gaseoso",
            "PLA08", "cinturon",
            "PLA09", "luna");

    /** Tipos de estrella → clave de {@code ESTRELLAS} de planeta-3d.js (y de data-brillo). */
    static final Map<String, String> STARS = Map.of(
            "EST01", "enana-roja",
            "EST02", "naranja",
            "EST03", "amarilla",
            "EST04", "blanca",
            "EST05", "gigante-azul",
            "EST06", "gigante-roja",
            "EST07", "enana-blanca",
            "EST08", "pulsar");

    /** Tipos de sector → clave de {@code TIPOS} de sector-imagen.js. */
    static final Map<String, String> SECTORS = Map.of(
            "SEC01", "brazo-espiral",
            "SEC02", "nucleo-denso",
            "SEC03", "nebulosa",
            "SEC04", "marca-minera",
            "SEC05", "periferia",
            "SEC06", "inicial",
            "SEC07", "nucleo-imperial",
            "SEC08", "faccion");

    static final String FALLBACK_PLANET = "rocoso";
    static final String FALLBACK_STAR = "amarilla";
    static final String FALLBACK_SECTOR = "periferia";

    private AstroVisuals() {
    }

    /** Clave del tipo de planeta: color del brillo (data-brillo). */
    public static String planet(String typeCode) {
        return typeCode == null ? FALLBACK_PLANET : PLANETS.getOrDefault(typeCode, FALLBACK_PLANET);
    }

    /**
     * Clave del dibujo 3D del planeta (data-planeta-tipo). El motor aún no dibuja cinturones (no son una esfera): hasta
     * entonces, un cinturón se pinta como un planeta rocoso.
     */
    public static String planetModel(String typeCode) {
        String key = planet(typeCode);
        return BELT.equals(key) ? FALLBACK_PLANET : key;
    }

    static final String BELT = "cinturon";
    static final String GAS_GIANT = "gaseoso";

    /** Tamaño del dibujo del planeta más pequeño frente al mayor (--t de dominio-resumen.css y sector.css). */
    static final double MIN_SCALE = 0.55;
    static final double MAX_SCALE = 1;

    /**
     * Tamaño relativo del dibujo de un planeta: su puesto entre los tamaños del catálogo (0 = el menor) repartido
     * entre {@link #MIN_SCALE} y {@link #MAX_SCALE}. Los gigantes gaseosos y los cinturones van siempre al máximo.
     */
    public static double scale(String typeCode, int sizeIndex, int sizeCount) {
        String key = planet(typeCode);
        if (GAS_GIANT.equals(key) || BELT.equals(key) || sizeCount <= 1) {
            return MAX_SCALE;
        }
        int i = Math.max(0, Math.min(sizeCount - 1, sizeIndex));
        double t = MIN_SCALE + (MAX_SCALE - MIN_SCALE) * i / (sizeCount - 1);
        return Math.round(t * 100) / 100.0;
    }

    /** Si el tipo de planeta es un cinturón (se dibuja con CSS, no en 3D). */
    public static boolean isBelt(String typeCode) {
        return BELT.equals(planet(typeCode));
    }

    public static String star(String typeCode) {
        return typeCode == null ? FALLBACK_STAR : STARS.getOrDefault(typeCode, FALLBACK_STAR);
    }

    public static String sector(String typeCode) {
        return typeCode == null ? FALLBACK_SECTOR : SECTORS.getOrDefault(typeCode, FALLBACK_SECTOR);
    }
}
