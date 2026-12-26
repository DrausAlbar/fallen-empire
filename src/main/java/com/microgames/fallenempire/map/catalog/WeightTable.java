package com.microgames.fallenempire.map.catalog;

/**
 * Tablas de porcentajes del catálogo de lugares: cada nivel de la cascada decide los del siguiente (galaxia → sector →
 * estrella → órbita → planeta → climas → terrenos → características, yacimientos y rasgos). Filas y columnas van por código. El nombre de la
 * tabla se guarda en {@code fe_place_weight.weight_table} (VARCHAR(20)): no más de 20 letras.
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
    ORBIT_PLANETS(PlaceKind.ORBIT, PlaceKind.PLANET, Mode.FACTOR, "Planetas según la órbita",
            "Multiplica el peso de cada tipo de planeta según su zona orbital (100 = igual; sin dato = 100)."),
    PLANET_SIZES(PlaceKind.PLANET, PlaceKind.SIZE, Mode.WEIGHT, "Tamaños de cada planeta",
            "Peso de cada tamaño; el tamaño fija la base de distritos."),
    PLANET_DISTRICTS(PlaceKind.PLANET, PlaceKind.DISTRICT, Mode.WEIGHT, "Terrenos propios",
            "Solo los planetas sin superficie (gaseoso, cinturón): peso de cada terreno, sea cual sea el clima. Vacío: "
                    + "los terrenos salen del clima de cada distrito."),
    PLANET_TERRAINS(PlaceKind.PLANET, PlaceKind.DISTRICT, Mode.FACTOR, "Terreno típico del planeta",
            "Multiplica el peso que cada clima da a un terreno (100 = igual; sin dato = 100)."),
    PLANET_CLIMATES(PlaceKind.PLANET, PlaceKind.ZONE, Mode.WEIGHT, "Clima de los distritos",
            "Peso de cada clima entre los distritos del planeta (uno por distrito; un planeta puede tener varios). Si es "
                    + "habitable solo compiten los climas habitables; si no, los demás."),
    CLIMATE_TERRAINS(PlaceKind.ZONE, PlaceKind.DISTRICT, Mode.WEIGHT, "Terrenos de cada clima",
            "Peso de cada terreno en los distritos con ese clima."),
    PLANET_ZONES(PlaceKind.PLANET, PlaceKind.ZONE, Mode.PERCENT, "Características de los distritos",
            "Probabilidad de que cada distrito tenga cada característica (como mucho dos por distrito)."),
    ORBIT_ZONES(PlaceKind.ORBIT, PlaceKind.ZONE, Mode.FACTOR, "Climas y características según la órbita",
            "Multiplica el peso o la probabilidad de cada clima o característica según la zona orbital (100 = igual; sin dato = 100)."),
    STAR_ZONES(PlaceKind.STAR, PlaceKind.ZONE, Mode.FACTOR, "Climas y características según la estrella",
            "Multiplica el peso o la probabilidad de cada clima o característica según la estrella (100 = igual; sin dato = 100)."),
    TERRAIN_FAMILIES(PlaceKind.DISTRICT, PlaceKind.FAMILY, Mode.WEIGHT, "Yacimientos de cada terreno",
            "Peso de cada familia de recursos en sus yacimientos (cuántos trae, en su ficha)."),
    PLANET_RESOURCES(PlaceKind.PLANET, PlaceKind.RESOURCE, Mode.WEIGHT, "Recursos de cada planeta",
            "Peso de cada recurso en los yacimientos de sus distritos (compite con los de su misma familia: la familia la "
                    + "decide el terreno)."),
    PLANET_TRAITS(PlaceKind.PLANET, PlaceKind.TRAIT, Mode.PERCENT, "Rasgos de cada planeta",
            "Probabilidad de que el planeta tenga cada rasgo.");

    /** Cómo se lee el valor de una celda. */
    public enum Mode {
        /** Peso relativo: cuenta su parte del total de la fila. */
        WEIGHT,
        /** Probabilidad independiente, de 0 a 100. */
        PERCENT,
        /** Riqueza en %, 100 = normal; nunca 0. */
        RICHNESS,
        /** Multiplicador en %, 100 = no cambia; una celda sin dato vale 100. */
        FACTOR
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
