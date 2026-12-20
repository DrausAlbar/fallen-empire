package com.microgames.fallenempire.battle.combat;

/**
 * Niveles de inteligencia sobre un grupo enemigo (0-100), de menos a más. Cada nivel tiene su umbral, lo que deja ver
 * (además de lo de los anteriores), cómo se pinta (kind e icono) y lo que apuntan las armas con él (puntería).
 * Todo lo que dependa de los niveles debe leerlo de aquí: para cambiar un umbral o lo que muestra basta con tocar
 * esta tabla. Valores PROVISIONALES.
 */
public enum IntelLevel {

    STEALTH(0, "Furtivo", "No sale en el mapa.", "stealth", "fa-user-secret"),
    CONTACT(20, "Contacto", "Aviso de contacto y firma total del grupo, aproximada.", "contact", "fa-eye-slash"),
    POSITIONING(40, "Posicionando", "Tamaño de las naves y firma total del grupo.", "analyzing", "fa-wave-square"),
    ANALYZING(60, "Analizando", "Número de naves (aproximado hasta Evaluando) y velocidad.", "position",
            "fa-location-crosshairs"),
    SCANNING(80, "Escaneando", "Tipo de nave.", "identified", "fa-eye"),
    EVALUATING(90, "Evaluando", "Número exacto de naves, casco y escudo.", "status", "fa-magnifying-glass"),
    COMPLETE(95, "Completado", "Enfriamiento de sus armas.", "full", "fa-bullseye");

    private final double threshold;
    private final String label;
    private final String reveals;
    private final String kind;
    private final String icon;

    IntelLevel(double threshold, String label, String reveals, String kind, String icon) {
        this.threshold = threshold;
        this.label = label;
        this.reveals = reveals;
        this.kind = kind;
        this.icon = icon;
    }

    /** Inteligencia a partir de la cual se alcanza el nivel. */
    public double threshold() { return threshold; }
    public String label() { return label; }
    /** Nombre con su umbral, para identificarlo: "Analizando (60)". */
    public String display() { return label + " (" + Math.round(threshold) + ")"; }
    /** Lo que deja ver este nivel (además de lo de los anteriores). */
    public String reveals() { return reveals; }
    /** Clase de estilo (exp-<kind>) de la ficha y de la exposición. */
    public String kind() { return kind; }
    public String icon() { return icon; }
    /** Posición del nivel: 0 furtivo … 6 completo (las marcas de la exposición). */
    public int rank() { return ordinal(); }

    public boolean atLeast(IntelLevel other) {
        return ordinal() >= other.ordinal();
    }

    /** Nivel que corresponde a esa inteligencia. */
    public static IntelLevel of(double intel) {
        IntelLevel result = STEALTH;
        for (IntelLevel l : values()) {
            if (intel >= l.threshold - 1e-9) {
                result = l;
            }
        }
        return result;
    }

    /** Si con esa inteligencia se alcanza el nivel. */
    public static boolean reached(double intel, IntelLevel level) {
        return intel >= level.threshold - 1e-9;
    }

    /** Nivel más alto (el número de marcas de la exposición). */
    public static int maxRank() {
        return values().length - 1;
    }
}
