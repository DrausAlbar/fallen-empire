package com.microgames.fallenempire.map.catalog;

/** Cada catálogo de lugares (y los recursos, que solo aparecen como columna de los pesos). */
public enum PlaceKind {

    GALAXY("galaxias", "Plantillas de galaxia", "Plantilla de galaxia", "GAL", 2),
    SECTOR("sectores", "Tipos de sector", "Tipo de sector", "SEC", 2),
    STAR("estrellas", "Tipos de estrella", "Tipo de estrella", "EST", 2),
    PLANET("planetas", "Tipos de planeta", "Tipo de planeta", "PLA", 2),
    SIZE("tamanos", "Tamaños de planeta", "Tamaño", "TAM", 1),
    ORBIT("orbitas", "Zonas orbitales", "Zona orbital", "ZOR", 1),
    DISTRICT("terrenos", "Terrenos", "Terreno", "TER", 2),
    ZONE("climas", "Climas y características", "Clima o característica", "ZON", 2),
    TRAIT("rasgos", "Rasgos de planeta", "Rasgo", "RAS", 2),
    RICHNESS("riqueza", "Niveles de riqueza", "Nivel de riqueza", "RIQ", 1),
    FAMILY("familias", "Familias de recursos", "Familia", "FAM", 2),
    RESOURCE("recursos", "Recursos extraíbles", "Recurso", "RES", 3);

    private final String slug;
    private final String label;
    private final String singular;
    private final String prefix;
    private final int digits;

    PlaceKind(String slug, String label, String singular, String prefix, int digits) {
        this.slug = slug;
        this.label = label;
        this.singular = singular;
        this.prefix = prefix;
        this.digits = digits;
    }

    /** Trozo de la URL de su página en la herramienta. */
    public String getSlug() { return slug; }
    public String getLabel() { return label; }
    public String getSingular() { return singular; }
    /** Prefijo de sus códigos (EST01…) y cifras del número. */
    public String getPrefix() { return prefix; }
    public int getDigits() { return digits; }

    public static PlaceKind fromSlug(String slug) {
        for (PlaceKind k : values()) {
            if (k.slug.equals(slug)) {
                return k;
            }
        }
        return null;
    }
}
