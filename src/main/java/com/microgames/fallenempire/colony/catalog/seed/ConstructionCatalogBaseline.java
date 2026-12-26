package com.microgames.fallenempire.colony.catalog.seed;

import com.microgames.fallenempire.colony.catalog.ConstructionKind;
import com.microgames.fallenempire.colony.catalog.ConstructionType;
import com.microgames.fallenempire.colony.catalog.ConstructionTypeRepository;

/**
 * Borrador del catálogo de construcciones (paso 4.3), que el personal ajusta en la herramienta. Dónde va cada una
 * (docs/diseno-distritos.md): los terrenos (TERnn, "*" cualquiera, ORB el orbital) y los climas y características que pide
 * o no admite. La extracción va donde está su yacimiento; la granja, al aire libre en llanuras, colinas, cuencas y bosques de
 * clima templado, tropical o árido; la industria pesada, en terreno firme y llano, asteroides o plataformas en las nubes; lo ligero, en
 * cualquiera. Viviendas, hábitats y edificios políticos los limita la urbanizabilidad, no el terreno. Solo carga si la
 * tabla está vacía; los pasos {@code ensure*} añaden lo nuevo a un catálogo ya cargado.
 */
public final class ConstructionCatalogBaseline {

    /** Dos jornadas, el tiempo base de lo sencillo. */
    static final int SHORT = 7200;
    static final int MEDIUM = 10800;
    static final int LONG = 14400;
    static final int VERY_LONG = 21600;

    /** Cualquier distrito natural; con el orbital; solo el orbital. */
    static final String ANY = ConstructionType.ANY_DISTRICT;
    static final String ANY_ORBITAL = ANY + "," + ConstructionType.ORBITAL;
    /** Terrenos de la industria pesada: llanura, cuenca, campo volcánico, asteroides, dunas y cráter (nunca en el orbital). */
    static final String HEAVY = "TER01,TER04,TER05,TER06,TER11,TER14";
    /** Terrenos y climas de la granja al aire libre. */
    static final String FARM_TERRAINS = "TER01,TER02,TER04,TER08,TER09,TER10";
    static final String FARM_CLIMATES = "ZON01,ZON02,ZON15";
    static final String FARM_NOTES = "Vegetal, ganado y productos agrícolas al aire libre: solo en clima templado, tropical "
            + "o árido.";
    static final String FARM_CODE = "CON10";
    static final String FARM_BUILDING = "BLD006";
    static final String FARM_NAME = "Granja";

    private ConstructionCatalogBaseline() {
    }

    /** Borrador de espacios de trabajo por nivel, cada uno para un grupo (colony.rules.Workforce). */
    static final int EXTRACTION_JOBS = 1;
    static final int PRODUCTION_JOBS = 2;

    static final String SOLAR_NAME = "Planta solar";

    public static void seed(ConstructionTypeRepository repo) {
        if (repo.count() > 0) {
            ensureJobs(repo);
            ensureShipyard(repo);
            ensurePermanentShipyard(repo);
            ensureDefenses(repo);
            ensureSettlement(repo);
            ensureGovernment(repo);
            ensureHydroponics(repo);
            ensureAtmospheric(repo);
            ensureProductionDesign(repo);
            ConstructionCreditScale.ensure(repo);
            PopulationGroupScale.ensure(repo);
            StorageBaseline.ensure(repo);
            ensureDistrictOffice(repo);
            return;
        }
        other(repo, "CON01", "Viviendas", ConstructionKind.HOUSING, ANY_ORBITAL, 5, SHORT, 1500, -1, 0, 500);
        other(repo, "CON02", "Hábitat", ConstructionKind.HABITAT, ANY_ORBITAL, 3, MEDIUM, 2000, -2, 0, 200);
        other(repo, "CON03", "Almacén", ConstructionKind.STORAGE, ANY_ORBITAL, 5, SHORT, 1000, -1, 5000, 0);
        other(repo, "CON04", "Edificio diplomático", ConstructionKind.DIPLOMATIC, ANY_ORBITAL, 1, VERY_LONG, 5000, -2,
                0, 0);
        production(repo, "CON05", "Pozo / planta de tratamiento", "BLD001", true, ANY, SHORT, 1200, -1);
        production(repo, "CON06", SOLAR_NAME, "BLD002", false, ANY_ORBITAL, SHORT, 1500, 12);
        production(repo, "CON07", "Mina", "BLD003", true, ANY, SHORT, 1500, -2);
        production(repo, "CON08", "Cantera", "BLD004", true, ANY, SHORT, 1200, -2);
        production(repo, "CON09", "Gasífera", "BLD005", true, ANY, SHORT, 1500, -2);
        production(repo, FARM_CODE, FARM_NAME, FARM_BUILDING, false, FARM_TERRAINS, SHORT, 1000, -1);
        repo.findByCode(FARM_CODE).ifPresent(t -> {
            farm(t);
            repo.save(t);
        });
        production(repo, "CON11", "Refinería metalúrgica", "BLD007", false, HEAVY, MEDIUM, 2500, -4);
        production(repo, "CON12", "Planta química", "BLD008", false, HEAVY, MEDIUM, 2500, -4);
        production(repo, "CON13", "Refinería tecnológica", "BLD009", false, HEAVY, LONG, 3500, -5);
        production(repo, "CON14", "Planta de polímeros", "BLD010", false, HEAVY, MEDIUM, 2500, -3);
        production(repo, "CON15", "Planta alimentaria", "BLD011", false, ANY_ORBITAL, SHORT, 2000, -2);
        production(repo, "CON16", "Taller mecánico", "BLD012", false, HEAVY, MEDIUM, 3000, -3);
        production(repo, "CON17", "Fábrica electrónica", "BLD013", false, ANY_ORBITAL, LONG, 4000, -5);
        production(repo, VEHICLES_CODE, VEHICLES_NAME, "BLD014", false, HEAVY, VERY_LONG, 6000, -6);
        production(repo, "CON19", "Fábrica militar", "BLD015", false, HEAVY, VERY_LONG, 6000, -6);
        production(repo, "CON20", "Refinería espacial", "BLD016", false, HEAVY, LONG, 4000, -5);
        production(repo, "CON21", "Fábrica civil", "BLD017", false, ANY_ORBITAL, MEDIUM, 3000, -3);
        shipyard(repo, SHIPYARD_CODE);
        battery(repo, BATTERY_CODE);
        platform(repo, PLATFORM_CODE);
        moonColony(repo, MOON_COLONY_CODE);
        systemBase(repo, SYSTEM_BASE_CODE);
        government(repo, GOVERNMENT_CODE);
        hydroponics(repo, HYDROPONICS_CODE);
        atmospheric(repo, ATMOSPHERIC_CODE);
        StorageBaseline.ensure(repo);
        ensureDistrictOffice(repo);
    }

    /** Lo que distingue a la granja: al aire libre, sin yacimiento, en climas templados, tropicales o áridos y con un espacio de trabajo. */
    static void farm(ConstructionType t) {
        t.setExtraction(false);
        t.setOpenAir(true);
        t.setRequiredZones(FARM_CLIMATES);
        t.setJobs(EXTRACTION_JOBS);
        t.setNotes(FARM_NOTES);
    }

    /** Gobierno de distrito: uno por distrito natural, sube la producción de su distrito y permite especializarlo. */
    public static final String DISTRICT_OFFICE_CODE = "CON47";
    static final int DISTRICT_OFFICE_COST = 3000;
    static final int DISTRICT_OFFICE_ENERGY = -2;
    static final int DISTRICT_OFFICE_BONUS = 20;

    /** Añade el gobierno de distrito a un catálogo que aún no tiene ninguno. */
    static void ensureDistrictOffice(ConstructionTypeRepository repo) {
        if (repo.findAll().stream().anyMatch(t -> t.getKind() == ConstructionKind.DISTRICT_OFFICE)) {
            return;
        }
        String code = free(repo, DISTRICT_OFFICE_CODE);
        other(repo, code, "Gobierno de distrito", ConstructionKind.DISTRICT_OFFICE, ANY,
                DistrictOfficeLevels.MAX_LEVEL, LONG, DISTRICT_OFFICE_COST, DISTRICT_OFFICE_ENERGY, 0, 0);
        repo.findByCode(code).ifPresent(t -> {
            t.setDistrictProductionPercent(DISTRICT_OFFICE_BONUS);
            OfficeBatteryPlacement.outOfClouds(t, DistrictOfficeLevels.NOTES);
            repo.save(t);
        });
    }

    /** Centro de gobierno local y granja hidropónica del borrador (docs/diseno-distritos.md). */
    public static final String GOVERNMENT_CODE = "CON27";
    static final String HYDROPONICS_CODE = "CON28";
    /** Edificio de producción de la granja hidropónica (catálogo de economía, con su receta agua → vegetal). */
    static final String HYDROPONIC_BUILDING = "BLD018";
    /**
     * Energía y créditos por nivel del centro de gobierno: la energía (antes, 6 gratis del orbital) cubre los
     * extractores con los que nace la natal (unos 11) con el sol de una estrella normal.
     */
    static final int GOVERNMENT_ENERGY = 12;
    static final int GOVERNMENT_CREDITS = 100;
    /** Limita el nivel de toda la colonia (BuildRules.governmentProblem): tantos niveles como los demás y más barato. */
    static final int GOVERNMENT_LEVELS = 5;
    static final int GOVERNMENT_COST = 4000;
    static final String GOVERNMENT_NOTES = "Uno por colonia: toda colonia nace con él a nivel 1. Da energía y créditos en "
            + "cada turno de trabajo.";
    private static final String OLD_GOVERNMENT_NOTES = "Uno por colonia: toda colonia nace con él a nivel 1. Da "
            + "energía y créditos en cada pulso.";
    private static final int OLD_GOVERNMENT_LEVELS = 3;
    private static final int OLD_GOVERNMENT_COST = 800;

    /** Fabrica la mercancía "Naves y vehículos civiles"; antes, "Astillero civil", que se confundía con el orbital. */
    static final String VEHICLES_CODE = "CON18";
    static final String VEHICLES_NAME = "Fábrica de vehículos civiles";
    static final String OLD_VEHICLES_NAME = "Astillero civil";

    /** Diseño de producción (docs/catalogo-edificios.md): solo cambia lo que sigue con los valores del borrador anterior. */
    static void ensureProductionDesign(ConstructionTypeRepository repo) {
        for (ConstructionType t : repo.findAll()) {
            if (OLD_GOVERNMENT_NOTES.equals(t.getNotes())) {
                t.setNotes(GOVERNMENT_NOTES);
                repo.save(t);
            }
            if (t.getKind() == ConstructionKind.LOCAL_GOVERNMENT && t.getMaxLevel() == OLD_GOVERNMENT_LEVELS
                    && t.getCostCredits() == OLD_GOVERNMENT_COST) {
                t.setMaxLevel(GOVERNMENT_LEVELS);
                t.setCostCredits(GOVERNMENT_COST);
                repo.save(t);
            } else if (t.getCode().equals(VEHICLES_CODE) && OLD_VEHICLES_NAME.equals(t.getName())) {
                t.setName(VEHICLES_NAME);
                repo.save(t);
            }
        }
    }

    private static void government(ConstructionTypeRepository repo, String code) {
        other(repo, code, "Centro de gobierno local", ConstructionKind.LOCAL_GOVERNMENT, "ORB", GOVERNMENT_LEVELS, VERY_LONG,
                GOVERNMENT_COST, GOVERNMENT_ENERGY, 0, 0);
        repo.findByCode(code).ifPresent(t -> {
            t.setCreditsPerLevel(GOVERNMENT_CREDITS);
            t.setNotes(GOVERNMENT_NOTES);
            repo.save(t);
        });
    }

    static final String HYDROPONICS_NOTES = "Vegetal con agua y energía: en el orbital y en los distritos donde no se puede "
            + "construir la granja, menos en las capas de nubes.";

    private static void hydroponics(ConstructionTypeRepository repo, String code) {
        production(repo, code, "Granja hidropónica", HYDROPONIC_BUILDING, false, ANY_ORBITAL, MEDIUM, 2000, -3);
        repo.findByCode(code).ifPresent(t -> {
            t.setNotes(HYDROPONICS_NOTES);
            CultivationPlacement.onlyWithoutFarm(t);
            repo.save(t);
        });
    }

    /** Planta atmosférica (D.6): separa el aire en nitrógeno y oxígeno; solo con una atmósfera respirable. */
    static final String ATMOSPHERIC_CODE = "CON29";
    static final String ATMOSPHERIC_BUILDING = "BLD019";
    static final String ATMOSPHERIC_ZONES = "ZON01,ZON15";
    static final String ATMOSPHERIC_NOTES = "Separa el aire en nitrógeno y oxígeno: solo en clima templado o tropical "
            + "(atmósfera respirable).";

    private static void atmospheric(ConstructionTypeRepository repo, String code) {
        production(repo, code, "Planta atmosférica", ATMOSPHERIC_BUILDING, false, ANY, MEDIUM, 2500, -3);
        repo.findByCode(code).ifPresent(t -> {
            t.setRequiredZones(ATMOSPHERIC_ZONES);
            t.setNotes(ATMOSPHERIC_NOTES);
            repo.save(t);
        });
    }

    /** Añade la planta atmosférica a un catálogo que aún no tiene ninguna construcción de ese edificio. */
    static void ensureAtmospheric(ConstructionTypeRepository repo) {
        if (repo.findAll().stream().noneMatch(t -> ATMOSPHERIC_BUILDING.equals(t.getProductionBuilding()))) {
            atmospheric(repo, free(repo, ATMOSPHERIC_CODE));
        }
    }

    /** Añade el centro de gobierno a un catálogo que aún no tiene ninguno. */
    static void ensureGovernment(ConstructionTypeRepository repo) {
        if (repo.findAll().stream().noneMatch(t -> t.getKind() == ConstructionKind.LOCAL_GOVERNMENT)) {
            government(repo, free(repo, GOVERNMENT_CODE));
        }
    }

    /** Añade la granja hidropónica a un catálogo que aún no tiene ninguna construcción de ese edificio. */
    static void ensureHydroponics(ConstructionTypeRepository repo) {
        if (repo.findAll().stream().noneMatch(t -> HYDROPONIC_BUILDING.equals(t.getProductionBuilding()))) {
            hydroponics(repo, free(repo, HYDROPONICS_CODE));
        }
    }

    /** Códigos de la colonia lunar y la base estelar del borrador (paso 9.1). */
    public static final String MOON_COLONY_CODE = "CON25";
    public static final String SYSTEM_BASE_CODE = "CON26";

    private static void moonColony(ConstructionTypeRepository repo, String code) {
        other(repo, code, "Colonia lunar", ConstructionKind.MOON_COLONY, "ORB", 1, VERY_LONG, 8000, -2, 0, 0);
    }

    private static void systemBase(ConstructionTypeRepository repo, String code) {
        other(repo, code, "Base estelar de sistema", ConstructionKind.SYSTEM_BASE, "ORB", 1, VERY_LONG, 15000, -5, 0, 0);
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
        defense(repo, code, "Batería planetaria", ANY, LONG, 4000, -3, BATTERY_CLASS, 2);
        repo.findByCode(code).ifPresent(t -> {
            OfficeBatteryPlacement.outOfClouds(t, OfficeBatteryPlacement.BATTERY_NOTES);
            repo.save(t);
        });
    }

    private static void platform(ConstructionTypeRepository repo, String code) {
        defense(repo, code, "Plataforma de defensa orbital", "ORB", LONG, 5000, -4, PLATFORM_CLASS, 1);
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
    static String free(ConstructionTypeRepository repo, String wanted) {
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
    /**
     * Energía por nivel del astillero: lo que le sobra a la natal al nacer (12 del gobierno menos 11 de extractores y
     * granjas), para que no empiece en déficit. Antes, cuando era opcional, 4.
     */
    static final int SHIPYARD_ENERGY = -1;
    static final int OLD_SHIPYARD_ENERGY = -4;
    static final String SHIPYARD_NOTES = "Uno por colonia: toda colonia nace con él a nivel 1 y no se demuele. Construye "
            + "naves; cada nivel acorta lo que tarda cada una.";

    private static void shipyard(ConstructionTypeRepository repo, String code) {
        other(repo, code, "Astillero orbital", ConstructionKind.SHIPYARD, "ORB", 5, VERY_LONG, 8000, SHIPYARD_ENERGY, 0,
                0);
        repo.findByCode(code).ifPresent(t -> {
            t.setNotes(SHIPYARD_NOTES);
            repo.save(t);
        });
    }

    /** Astillero permanente (26-12-2026): una sola vez, a los que aún no tienen sus notas; la energía, si no se cambió. */
    static void ensurePermanentShipyard(ConstructionTypeRepository repo) {
        repo.findAll().stream().filter(t -> t.getKind() == ConstructionKind.SHIPYARD && t.getNotes().isBlank())
                .forEach(t -> {
                    if (t.getEnergy() == OLD_SHIPYARD_ENERGY) {
                        t.setEnergy(SHIPYARD_ENERGY);
                    }
                    t.setNotes(SHIPYARD_NOTES);
                    repo.save(t);
                });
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

    /** Da su borrador de espacios de trabajo a las construcciones de producción que aún tienen 0 (las anteriores a 4.4). */
    static void ensureJobs(ConstructionTypeRepository repo) {
        for (ConstructionType t : repo.findAll()) {
            if (t.getJobs() == 0 && draftJobs(t) > 0) {
                t.setJobs(draftJobs(t));
                repo.save(t);
            }
        }
    }

    static void production(ConstructionTypeRepository repo, String code, String name, String building,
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