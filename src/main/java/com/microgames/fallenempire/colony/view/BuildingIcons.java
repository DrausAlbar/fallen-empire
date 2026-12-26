package com.microgames.fallenempire.colony.view;

import java.util.List;
import java.util.Map;

import com.microgames.fallenempire.colony.catalog.ConstructionCategory;
import com.microgames.fallenempire.colony.catalog.ConstructionType;
import com.microgames.fallenempire.colony.catalog.StorageSpace;

/**
 * El icono de cada edificio: "archivo#símbolo" de images/icons (fragmento fe_edi). Los propios están en edificios.svg; los
 * que ya existían, en general.svg. Los de producción se eligen por su edificio de economía, salvo las variantes que tienen el
 * suyo; los almacenes, por lo que guardan, y los demás, por su clase. También el de cada categoría. Pura.
 */
final class BuildingIcons {

    /** El de un edificio de producción sin icono propio (uno nuevo de la herramienta). */
    static final String DEFAULT = general("industria");

    private static final Map<String, String> BY_PRODUCTION = Map.ofEntries(
            Map.entry("BLD001", own("pozo")), Map.entry("BLD002", own("solar")),
            Map.entry("BLD003", own("mina")), Map.entry("BLD004", own("cantera")),
            Map.entry("BLD005", own("gas")), Map.entry("BLD006", own("granja")),
            Map.entry("BLD007", own("metalurgia")), Map.entry("BLD008", own("quimica")),
            Map.entry("BLD009", own("chip")), Map.entry("BLD010", own("polimeros")),
            Map.entry("BLD011", own("alimentos")), Map.entry("BLD012", own("taller")),
            Map.entry("BLD013", own("electronica")), Map.entry("BLD014", own("vehiculos")),
            Map.entry("BLD015", own("militar")), Map.entry("BLD016", own("combustible")),
            Map.entry("BLD017", own("civil")), Map.entry("BLD018", own("hidroponica")),
            Map.entry("BLD019", own("atmosfera")));

    /** Las variantes por clima o característica, que comparten edificio de economía con el normal: por su construcción. */
    private static final Map<String, String> VARIANTS = Map.of("CON30", own("deshielo"), "CON31", own("desalinizadora"),
            "CON32", own("geotermica"), "CON33", own("cosechadora"), "CON48", own("satelites"));

    private BuildingIcons() {
    }

    static String of(ConstructionType t) {
        return switch (t.getKind()) {
            case PRODUCTION -> VARIANTS.getOrDefault(t.getCode(),
                    BY_PRODUCTION.getOrDefault(String.valueOf(t.getProductionBuilding()), DEFAULT));
            case HOUSING -> own("viviendas");
            case HABITAT -> own("habitat");
            case MOON_COLONY -> own("luna");
            case STORAGE -> storage(t.getStorageSpace());
            case DIPLOMATIC -> general("diplomacia");
            case SHIPYARD -> general("astillero");
            case DEFENSE -> own(onlyOrbital(t) ? "plataforma" : "torreta");
            case SYSTEM_BASE -> general("estacion");
            case LOCAL_GOVERNMENT -> own("gobierno");
            case DISTRICT_OFFICE -> own("distrito");
        };
    }

    /** El de un almacén, por lo que guarda. */
    private static String storage(StorageSpace space) {
        return own(switch (space) {
            case GENERAL, ALL_TYPES -> "almacen";
            case AGRICULTURAL -> "silo";
            case GAS -> "tanque-gas";
            case MATERIAL -> "tolva";
            case LIQUID -> "deposito";
            case INDUSTRIAL -> "lingotes";
            case COMPONENT -> "estanteria";
            case GOODS -> "mercancias";
            case MILITARY -> "polvorin";
            case WATER -> "aljibe";
            case ENERGY -> "bateria";
            case FOOD -> "despensa";
            case STRATEGIC -> "bidones";
        });
    }

    private static boolean onlyOrbital(ConstructionType t) {
        return t.districtCodes().equals(List.of(ConstructionType.ORBITAL));
    }

    /** El de una categoría, en el menú de construir. */
    static String of(ConstructionCategory c) {
        return switch (c) {
            case ADMINISTRATION -> own("gobierno");
            case POPULATION -> general("poblacion");
            case EXTRACTION -> own("mina");
            case LOGISTICS -> general("logistica");
            case REFINING -> own("quimica");
            case PRODUCTION -> general("industria");
            case MILITARY -> general("defensa");
        };
    }

    private static String own(String name) {
        return "edificios.svg#edi-" + name;
    }

    private static String general(String name) {
        return "general.svg#ico-" + name;
    }
}
