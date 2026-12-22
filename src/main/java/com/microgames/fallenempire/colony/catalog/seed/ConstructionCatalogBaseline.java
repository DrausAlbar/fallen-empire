package com.microgames.fallenempire.colony.catalog.seed;

import com.microgames.fallenempire.colony.catalog.ConstructionKind;
import com.microgames.fallenempire.colony.catalog.ConstructionType;
import com.microgames.fallenempire.colony.catalog.ConstructionTypeRepository;

/**
 * Borrador del catálogo de construcciones (paso 4.3), que el personal ajusta en la herramienta. Distritos: DIS01
 * Habitable, DIS02 Fértil, DIS03 Yacimiento, DIS04 Yermo, ORB orbital. Los de extracción van donde está su fuente;
 * la industria, en Yermo o Habitable; viviendas, en Habitable y en el orbital; hábitats, en cualquiera. Solo carga si
 * la tabla está vacía.
 */
public final class ConstructionCatalogBaseline {

    /** Dos jornadas, el tiempo base de lo sencillo. */
    static final int SHORT = 7200;
    static final int MEDIUM = 10800;
    static final int LONG = 14400;
    static final int VERY_LONG = 21600;

    private static final String INDUSTRY = "DIS04,DIS01";

    private ConstructionCatalogBaseline() {
    }

    /** Borrador de puestos de trabajo por nivel (paso 4.4). */
    static final int EXTRACTION_JOBS = 20;
    static final int PRODUCTION_JOBS = 40;

    public static void seed(ConstructionTypeRepository repo) {
        if (repo.count() > 0) {
            ensureJobs(repo);
            ensureShipyard(repo);
            ensureDefenses(repo);
            ensureSettlement(repo);
            return;
        }
        other(repo, "CON01", "Viviendas", ConstructionKind.HOUSING, "DIS01,ORB", 5, SHORT, 150, -1, 0, 100);
        other(repo, "CON02", "Hábitat", ConstructionKind.HABITAT, "*,ORB", 3, MEDIUM, 200, -2, 0, 40);
        other(repo, "CON03", "Almacén", ConstructionKind.STORAGE, "DIS04,DIS01,ORB", 5, SHORT, 100, -1, 5000, 0);
        other(repo, "CON04", "Edificio diplomático", ConstructionKind.DIPLOMATIC, "DIS01,ORB", 1, VERY_LONG, 500, -2,
                0, 0);
        production(repo, "CON05", "Pozo / planta de tratamiento", "BLD001", true, "DIS03", SHORT, 120, -1);
        production(repo, "CON06", "Planta eléctrica", "BLD002", false, INDUSTRY, SHORT, 150, 12);
        production(repo, "CON07", "Mina", "BLD003", true, "DIS03", SHORT, 150, -2);
        production(repo, "CON08", "Cantera", "BLD004", true, "DIS03", SHORT, 120, -2);
        production(repo, "CON09", "Gasífera", "BLD005", true, "DIS03", SHORT, 150, -2);
        production(repo, "CON10", "Granja / biofábrica", "BLD006", true, "DIS02", SHORT, 100, -1);
        production(repo, "CON11", "Refinería metalúrgica", "BLD007", false, INDUSTRY, MEDIUM, 250, -4);
        production(repo, "CON12", "Planta química", "BLD008", false, INDUSTRY, MEDIUM, 250, -4);
        production(repo, "CON13", "Refinería tecnológica", "BLD009", false, INDUSTRY, LONG, 350, -5);
        production(repo, "CON14", "Planta de polímeros", "BLD010", false, INDUSTRY, MEDIUM, 250, -3);
        production(repo, "CON15", "Planta alimentaria", "BLD011", false, "DIS01,DIS04", SHORT, 200, -2);
        production(repo, "CON16", "Taller mecánico", "BLD012", false, INDUSTRY, MEDIUM, 300, -3);
        production(repo, "CON17", "Fábrica electrónica", "BLD013", false, INDUSTRY, LONG, 400, -5);
        production(repo, "CON18", "Astillero civil", "BLD014", false, INDUSTRY + ",ORB", VERY_LONG, 600, -6);
        production(repo, "CON19", "Fábrica militar", "BLD015", false, INDUSTRY + ",ORB", VERY_LONG, 600, -6);
        production(repo, "CON20", "Refinería espacial", "BLD016", false, "DIS04,ORB", LONG, 400, -5);
        production(repo, "CON21", "Fábrica civil", "BLD017", false, "DIS01,DIS04", MEDIUM, 300, -3);
        shipyard(repo, SHIPYARD_CODE);
        battery(repo, BATTERY_CODE);
        platform(repo, PLATFORM_CODE);
        moonColony(repo, MOON_COLONY_CODE);
        systemBase(repo, SYSTEM_BASE_CODE);
    }

    /** Códigos de la colonia lunar y la base estelar del borrador (paso 9.1). */
    public static final String MOON_COLONY_CODE = "CON25";
    public static final String SYSTEM_BASE_CODE = "CON26";

    private static void moonColony(ConstructionTypeRepository repo, String code) {
        other(repo, code, "Colonia lunar", ConstructionKind.MOON_COLONY, "ORB", 1, VERY_LONG, 800, -2, 0, 0);
    }

    private static void systemBase(ConstructionTypeRepository repo, String code) {
        other(repo, code, "Base estelar de sistema", ConstructionKind.SYSTEM_BASE, "ORB", 1, VERY_LONG, 1500, -5, 0, 0);
    }

    /** Añade la colonia lunar y la base estelar a un catálogo de antes de 9.1 que no las tiene. */
    static void ensureSettlement(ConstructionTypeRepository repo) {
        if (repo.findAll().stream().noneMatch(t -> t.getKind() == ConstructionKind.MOON_COLONY)) {
            moonColony(repo, free(repo, MOON_COLONY_CODE));
        }
        if (repo.findAll().stream().noneMatch(t -> t.getKind() == ConstructionKind.SYSTEM_BASE)) {
            systemBase(repo, free(repo, SYSTEM_BASE_CODE));
        }
    }

    /** Códigos de las defensas del borrador (paso 7.4) y las clases estáticas que ponen en combate. */
    static final String BATTERY_CODE = "CON23";
    static final String PLATFORM_CODE = "CON24";
    public static final String BATTERY_CLASS = "DEF_BATTERY";
    public static final String PLATFORM_CLASS = "DEF_PLATFORM";

    private static void battery(ConstructionTypeRepository repo, String code) {
        defense(repo, code, "Batería planetaria", INDUSTRY, LONG, 400, -3, BATTERY_CLASS, 2);
    }

    private static void platform(ConstructionTypeRepository repo, String code) {
        defense(repo, code, "Plataforma de defensa orbital", "ORB", LONG, 500, -4, PLATFORM_CLASS, 1);
    }

    /** Añade las defensas a un catálogo de antes de 7.4 que aún no tiene ninguna. */
    static void ensureDefenses(ConstructionTypeRepository repo) {
        if (repo.findAll().stream().anyMatch(t -> t.getKind() == ConstructionKind.DEFENSE)) {
            return;
        }
        battery(repo, free(repo, BATTERY_CODE));
        platform(repo, free(repo, PLATFORM_CODE));
    }

    /** El código pedido, o el siguiente libre. */
    private static String free(ConstructionTypeRepository repo, String wanted) {
        String code = wanted;
        for (int n = Integer.parseInt(wanted.substring(3)); repo.findByCode(code).isPresent(); n++) {
            code = String.format("CON%02d", n + 1);
        }
        return code;
    }

    private static void defense(ConstructionTypeRepository repo, String code, String name, String districts,
                                int seconds, int credits, int energy, String shipClass, int unitsPerLevel) {
        ConstructionType t = new ConstructionType(code, name, ConstructionKind.DEFENSE);
        fill(t, districts, 5, seconds, credits, energy, 0, 0);
        t.setDefenseClass(shipClass);
        t.setDefenseUnits(unitsPerLevel);
        repo.save(t);
    }

    /** Código del astillero orbital del borrador. */
    static final String SHIPYARD_CODE = "CON22";

    private static void shipyard(ConstructionTypeRepository repo, String code) {
        other(repo, code, "Astillero orbital", ConstructionKind.SHIPYARD, "ORB", 5, VERY_LONG, 800, -4, 0, 0);
    }

    /** Añade el astillero orbital a un catálogo de antes de 5.2 que aún no tiene ningún astillero. */
    static void ensureShipyard(ConstructionTypeRepository repo) {
        if (repo.findAll().stream().anyMatch(t -> t.getKind() == ConstructionKind.SHIPYARD)) {
            return;
        }
        String code = SHIPYARD_CODE;
        for (int n = 22; repo.findByCode(code).isPresent(); n++) {
            code = String.format("CON%02d", n + 1);
        }
        shipyard(repo, code);
    }

    static int draftJobs(ConstructionType t) {
        if (t.getKind() != ConstructionKind.PRODUCTION) {
            return 0;
        }
        return t.isExtraction() ? EXTRACTION_JOBS : PRODUCTION_JOBS;
    }

    /** Da su borrador de puestos a las construcciones de producción que aún tienen 0 (las anteriores a 4.4). */
    static void ensureJobs(ConstructionTypeRepository repo) {
        for (ConstructionType t : repo.findAll()) {
            if (t.getJobs() == 0 && draftJobs(t) > 0) {
                t.setJobs(draftJobs(t));
                repo.save(t);
            }
        }
    }

    private static void production(ConstructionTypeRepository repo, String code, String name, String building,
                                   boolean extraction, String districts, int seconds, int credits, int energy) {
        ConstructionType t = new ConstructionType(code, name, ConstructionKind.PRODUCTION);
        t.setProductionBuilding(building);
        t.setExtraction(extraction);
        fill(t, districts, 5, seconds, credits, energy, 0, 0);
        t.setJobs(draftJobs(t));
        repo.save(t);
    }

    private static void other(ConstructionTypeRepository repo, String code, String name, ConstructionKind kind,
                              String districts, int maxLevel, int seconds, int credits, int energy, int storage,
                              int housing) {
        ConstructionType t = new ConstructionType(code, name, kind);
        fill(t, districts, maxLevel, seconds, credits, energy, storage, housing);
        repo.save(t);
    }

    private static void fill(ConstructionType t, String districts, int maxLevel, int seconds, int credits, int energy,
                             int storage, int housing) {
        t.setDistricts(districts);
        t.setMaxLevel(maxLevel);
        t.setBuildSeconds(seconds);
        t.setCostCredits(credits);
        t.setEnergy(energy);
        t.setStorage(storage);
        t.setHousing(housing);
    }
}