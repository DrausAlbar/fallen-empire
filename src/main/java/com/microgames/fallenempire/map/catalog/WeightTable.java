package com.microgames.fallenempire.map.catalog;

/**
 * Tablas de porcentajes del catálogo de lugares: cada nivel de la cascada decide los del siguiente (galaxia → sector →
 * estrella → planeta → distritos, fuentes y rasgos). Filas y columnas van por código.
 */
public enum WeightTable {

    GALAXY_SECTORS(PlaceKind.GALAXY, PlaceKind.SECTOR, Mode.WEIGHT, "Mezcla de sectores neutrales",
            "Peso de cada tipo de sector normal entre los sectores neutrales de la galaxia."),
    SECTOR_STARS(PlaceKind.SECTOR, PlaceKind.STAR, Mode.WEIGHT, "Estrellas de cada sector",
            "Peso de cada tipo de estrella en los sistemas del sector."),
    SECTOR_RICHNESS(PlaceKind.SECTOR, PlaceKind.FAMILY, Mode.RICHNESS, "Riqueza de cada sector",
            "Riqueza base de cada familia de recursos (100 = normal); cada sector concreto la varía al azar."),
    STAR_PLANETS(PlaceKind.STAR, PlaceKind.PLANET, Mode.WEIGHT, "Planetas de cada estrella",
            "Peso de cada tipo de planeta alrededor de la estrella (las lunas salen de sus planetas)."),
    PLANET_SIZES(PlaceKind.PLANET, PlaceKind.SIZE, Mode.WEIGHT, "Tamaños de cada planeta",
            "Peso de cada tamaño; el tamaño fija cuántos distritos genera."),
    PLANET_DISTRICTS(PlaceKind.PLANET, PlaceKind.DISTRICT, Mode.PERCENT, "Distritos de cada planeta",
            "Probabilidad de que cada distrito tenga ese tipo (independientes; las exclusiones las gana el tipo anterior)."),
    PLANET_RESOURCES(PlaceKind.PLANET, PlaceKind.RESOURCE, Mode.WEIGHT, "Recursos de cada planeta",
            "Peso de cada recurso en las fuentes de sus distritos (solo compiten los de las familias del distrito)."),
    PLANET_TRAITS(PlaceKind.PLANET, PlaceKind.TRAIT, Mode.PERCENT, "Rasgos de cada planeta",
            "Probabilidad de que el planeta tenga cada rasgo.");

    /** Cómo se lee el valor de una celda. */
    public enum Mode {
        /** Peso relativo: cuenta su parte del total de la fila. */
        WEIGHT,
        /** Probabilidad independiente, de 0 a 100. */
        PERCENT,
        /** Riqueza en %, 100 = normal; nunca 0. */
        RICHNESS
    }

    private final PlaceKind rows;
    private final PlaceKind columns;
    private final Mode mode;
    private final String label;
    private final String help;

    WeightTable(PlaceKind rows, PlaceKind columns, Mode mode, String label, String help) {
        this.rows = rows;
        this.columns = columns;
        this.mode = mode;
        this.label = label;
        this.help = help;
    }

    public PlaceKind getRows() { return rows; }
    public PlaceKind getColumns() { return columns; }
    public Mode getMode() { return mode; }
    public String getLabel() { return label; }
    public String getHelp() { return help; }
}
