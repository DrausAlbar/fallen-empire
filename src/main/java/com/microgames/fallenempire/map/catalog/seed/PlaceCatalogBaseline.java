package com.microgames.fallenempire.map.catalog.seed;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.microgames.fallenempire.map.catalog.DistrictKind;
import com.microgames.fallenempire.map.catalog.DistrictRules;
import com.microgames.fallenempire.map.catalog.DistrictZone;
import com.microgames.fallenempire.map.catalog.GalaxyShape;
import com.microgames.fallenempire.map.catalog.GalaxyTemplate;
import com.microgames.fallenempire.map.catalog.OrbitBand;
import com.microgames.fallenempire.map.catalog.PlaceCatalogLoader;
import com.microgames.fallenempire.map.catalog.PlaceWeight;
import com.microgames.fallenempire.map.catalog.PlanetSize;
import com.microgames.fallenempire.map.catalog.PlanetType;
import com.microgames.fallenempire.map.catalog.RichnessLevel;
import com.microgames.fallenempire.map.catalog.SectorRole;
import com.microgames.fallenempire.map.catalog.SectorType;
import com.microgames.fallenempire.map.catalog.StarType;
import com.microgames.fallenempire.map.catalog.TraitTarget;
import com.microgames.fallenempire.map.catalog.TraitType;
import com.microgames.fallenempire.map.catalog.Urbanizability;
import com.microgames.fallenempire.map.catalog.WeightTable;

/**
 * Borrador inicial del catálogo de lugares (docs/plan-colonias.md 2.3 y 6.1; distritos en docs/diseno-distritos.md
 * secciones 4, 6 y 7): tamaños, niveles de riqueza, zonas orbitales, terrenos, climas y características, tipos de planeta,
 * estrella y sector, rasgos, la plantilla de galaxia pequeña y sus porcentajes. Son números de partida para
 * editar en la herramienta (pestaña Lugares): cada catálogo se carga solo si su tabla está vacía, y cada tabla de
 * porcentajes solo si no tiene ninguno. {@link #ensureDistrictRedesign} pasa una sola vez un catálogo del primer modelo de
 * distritos (con el tipo Fértil), y {@link PlaceTerrainRedesign}, uno del segundo (Habitable, Minero y Yermo) al de
 * climas y terrenos; {@link PlaceClimateRedesign} le da los planetas habitables sí o no, los terrenos según el clima y
 * los yacimientos por cupo.
 */
final class PlaceCatalogBaseline {

    private PlaceCatalogBaseline() {
    }

    // Columnas de las tablas de porcentajes, en el orden de las filas de abajo.
    static final String[] SIZES = {"TAM1", "TAM2", "TAM3", "TAM4", "TAM5"};
    /** Los de los planetas sin superficie: Asteroides y Capas de nubes. */
    static final String[] OWN_TERRAINS = {"TER06", "TER07"};
    /** Los que salen del clima: Llanura, Colinas, Montaña, Cuenca, Volcánico, Bosque, Archipiélago, Pantano, Dunas, Casquete, Géiseres, Cráter. */
    static final String[] CLIMATE_TERRAINS = {"TER01", "TER02", "TER03", "TER04", "TER05", "TER08", "TER09", "TER10",
            "TER11", "TER12", "TER13", "TER14"};
    static final String TROPICAL = "ZON15";
    static final String GLACIAL = "ZON16";
    static final String TOXIC = "ZON17";
    /** Habitables: Templado, Tropical, Árido, Helado. Los demás: Abrasador, Glacial, Tóxico, Sin atmósfera, Atmósfera densa. */
    static final String[] CLIMATES = {"ZON01", TROPICAL, "ZON02", "ZON03", "ZON13", GLACIAL, TOXIC, "ZON14", "ZON09"};
    /** Costa, Actividad geotérmica, Alta insolación, Irradiado, Inestable, Suelo fértil. */
    static final String[] FEATURES = {"ZON04", "ZON05", "ZON06", "ZON07", "ZON08", "ZON12"};
    static final String[] FAMILIES = {"FAM01", "FAM02", "FAM03", "FAM04"};
    static final String[] STARS = {"EST01", "EST02", "EST03", "EST04", "EST05", "EST06", "EST07", "EST08"};
    static final String[] ORBITS = {"ZOR1", "ZOR2", "ZOR3", "ZOR4", "ZOR5"};
    static final String[] SURFACE_PLANETS = {"PLA01", "PLA02", "PLA03", "PLA04", "PLA05", "PLA06", "PLA07", "PLA08"};
    static final String[] NEUTRAL_SECTORS = {"SEC01", "SEC02", "SEC03", "SEC04", "SEC05"};
    /** Agua, hematita, bauxita, calcopirita, cuarzo, azufre, grafito, H, N, He, O. */
    static final String[] EXTRACTABLE = {"RES000", "RES002", "RES003", "RES004", "RES005", "RES006", "RES007",
            "RES008", "RES009", "RES010", "RES011"};

    static final String OLD_FERTILE = "DIS02";
    static final String WATER = "RES000";
    static final String FERTILE_SOIL = "ZON12";

    /**
     * Distritos del planeta natal (docs/diseno-distritos.md 6): bueno pero no perfecto. Dos llanuras y un bosque sin
     * yacimientos (viviendas, granjas e industria), agua en la costa y en el polo, hematita, calcopirita, cuarzo y
     * grafito pobre. Le faltan bauxita, helio, azufre y los demás gases.
     */
    static final String HOME_DISTRICTS = String.join(";",
            "TER01/ZON01,ZON12/",
            "TER08/ZON01/",
            "TER04/ZON01,ZON04/RES000,RES000",
            "TER02/ZON01/RES002,RES002",
            "TER03/ZON02/RES004,RES004",
            "TER03/ZON02/RES005,RES005",
            "TER03/ZON01/RES007:RIQ2,RES002",
            "TER01/ZON02/",
            "TER03/ZON03/RES000");

    static void seed(PlaceCatalogLoader.Repos r) {
        if (r.sizes().count() == 0) {
            seedSizes(r);
        }
        if (r.richness().count() == 0) {
            seedRichness(r);
        }
        if (r.orbits().count() == 0) {
            seedOrbits(r);
        }
        if (r.districts().count() == 0) {
            seedDistricts(r);
        }
        if (r.zones().count() == 0) {
            seedZones(r);
        }
        if (r.planets().count() == 0) {
            seedPlanets(r);
        }
        if (r.stars().count() == 0) {
            seedStars(r);
        }
        if (r.sectors().count() == 0) {
            seedSectors(r);
        }
        if (r.traits().count() == 0) {
            seedTraits(r);
        }
        ensureMoonChance(r);
        if (r.galaxies().count() == 0) {
            seedGalaxies(r);
        }
        ensureDistrictRedesign(r);
        PlaceTerrainRedesign.ensure(r);
        PlaceClimateRedesign.ensure(r);
        PlaceNotes.ensure(r);
        ScorchingWithoutWater.ensure(r);
        BeltsAndGiants.ensure(r);
        RuinsRemoval.ensure(r);
        seedMissingWeights(r);
    }

    // ---------- Pasos ensure ----------

    /** % de que un planeta tenga luna (una, por ahora). */
    static final int MOON_CHANCE = 10;

    /** Lunas mín. y máx. del primer borrador (0.0.5b), que daba casi una luna por planeta. */
    static final Map<String, int[]> FIRST_DRAFT_MOONS = Map.of("PLA01", new int[] {0, 2}, "PLA02", new int[] {0, 2},
            "PLA03", new int[] {0, 2}, "PLA04", new int[] {0, 2}, "PLA05", new int[] {0, 1}, "PLA06", new int[] {0, 2},
            "PLA07", new int[] {1, 4});

    /**
     * Pasa los tipos de planeta del primer borrador a "{@value #MOON_CHANCE} % de tener una luna", solo si siguen sin
     * probabilidad y con las lunas de entonces (no pisa lo editado en la herramienta).
     */
    static void ensureMoonChance(PlaceCatalogLoader.Repos r) {
        for (PlanetType p : r.planets().findAll()) {
            int[] old = FIRST_DRAFT_MOONS.get(p.getCode());
            if (old != null && p.getMoonChancePercent() == 0 && p.getMinMoons() == old[0] && p.getMaxMoons() == old[1]) {
                p.setMoonChancePercent(MOON_CHANCE);
                p.setMinMoons(1);
                p.setMaxMoons(1);
                r.planets().save(p);
            }
        }
    }

    /** Distritos por tamaño del borrador anterior (3, 5, 8, 11 y 14). */
    static final Map<String, Integer> OLD_SIZE_DISTRICTS = Map.of("TAM1", 3, "TAM2", 5, "TAM3", 8, "TAM4", 11,
            "TAM5", 14);

    /**
     * Segundo modelo de distritos (decidido el 23-12-2026) sobre un catálogo del primero: solo si aún existe el tipo
     * Fértil del borrador (DIS02), así se aplica una sola vez. Borra Fértil; tamaños con la base
     * nueva de distritos; tipos de planeta con su factor de distritos; estrellas con su franja habitable; el natal de
     * la plantilla pequeña con sus distritos. Lo demás lo cambia después {@link PlaceTerrainRedesign}.
     */
    static void ensureDistrictRedesign(PlaceCatalogLoader.Repos r) {
        DistrictKind fertile = r.districts().findAll().stream()
                .filter(d -> d.getCode().equals(OLD_FERTILE)).findFirst()
                .orElse(null);
        if (fertile == null) {
            return;
        }
        r.districts().delete(fertile);
        for (PlanetSize s : r.sizes().findAll()) {
            Integer old = OLD_SIZE_DISTRICTS.get(s.getCode());
            if (old != null && s.getDistricts() == old) {
                s.setDistricts(SIZE_DISTRICTS.get(s.getCode()));
                r.sizes().save(s);
            }
        }
        for (PlanetType p : r.planets().findAll()) {
            Integer factor = PLANET_DISTRICT_FACTORS.get(p.getCode());
            if (factor != null) {
                p.setDistrictFactorPercent(factor);
                String note = PLANET_NOTES.get(p.getCode());
                if (note != null) {
                    p.setNotes(note);
                }
                r.planets().save(p);
            }
        }
        for (StarType s : r.stars().findAll()) {
            int[] band = STAR_BANDS.get(s.getCode());
            if (band != null && !s.hasHabitableZone()) {
                s.setHabitableFrom(band[0]);
                s.setHabitableTo(band[1]);
                r.stars().save(s);
            }
        }
        for (GalaxyTemplate g : r.galaxies().findAll()) {
            if (g.getCode().equals("GAL01") && g.getHomeDistricts().isEmpty()) {
                g.setHomeDistricts(HOME_DISTRICTS);
                r.galaxies().save(g);
            }
        }
    }

    /** Cada tabla de porcentajes del borrador que aún no tiene ninguna celda. */
    static void seedMissingWeights(PlaceCatalogLoader.Repos r) {
        Set<WeightTable> present = EnumSet.noneOf(WeightTable.class);
        r.weights().findAll().forEach(w -> present.add(w.getTable()));
        List<PlaceWeight> add = weights().stream().filter(w -> !present.contains(w.getTable())).toList();
        if (!add.isEmpty()) {
            r.weights().saveAll(add);
        }
    }

    // ---------- Fichas ----------

    /** Base de distritos por tamaño de planeta (docs/diseno-distritos.md 7.1). */
    static final Map<String, Integer> SIZE_DISTRICTS = Map.of("TAM1", 2, "TAM2", 3, "TAM3", 5, "TAM4", 7, "TAM5", 9);

    static void seedSizes(PlaceCatalogLoader.Repos r) {
        size(r, "TAM1", "Diminuto");
        size(r, "TAM2", "Pequeño");
        size(r, "TAM3", "Mediano");
        size(r, "TAM4", "Grande");
        size(r, "TAM5", "Enorme");
    }

    static void seedRichness(PlaceCatalogLoader.Repos r) {
        richness(r, "RIQ1", "Escaso", 1, 25);
        richness(r, "RIQ2", "Pobre", 2, 60);
        richness(r, "RIQ3", "Normal", 3, 100);
        richness(r, "RIQ4", "Rico", 4, 150);
        richness(r, "RIQ5", "Muy rico", 5, 220);
    }

    /** Por cuánto se multiplica (%) la probabilidad de ser habitable en cada zona orbital. */
    static final Map<String, Integer> ORBIT_HABITABLE = Map.of("ZOR1", 10, "ZOR2", 60, "ZOR3", 100, "ZOR4", 60, "ZOR5",
            10);

    /** Zonas orbitales (docs/diseno-distritos.md 7.2): distancia a la franja habitable. */
    static void seedOrbits(PlaceCatalogLoader.Repos r) {
        orbit(r, "ZOR1", "Abrasadora", -2, "Dos órbitas o más hacia la estrella desde la franja habitable.");
        orbit(r, "ZOR2", "Cálida", -1, "La órbita de justo antes de la franja habitable.");
        orbit(r, "ZOR3", "Templada", 0, "Dentro de la franja habitable de la estrella.");
        orbit(r, "ZOR4", "Fresca", 1, "La órbita de justo después de la franja habitable.");
        orbit(r, "ZOR5", "Helada", 2, "Dos órbitas o más hacia fuera desde la franja habitable.");
    }

    static final String COAST = "ZON04";
    /** Sin costa ni suelo fértil. */
    private static final String DRY = COAST + "," + FERTILE_SOIL;

    /**
     * Terrenos (docs/diseno-distritos.md 4.2), con sus cupos, los niveles de urbanizabilidad que cambian y sus
     * yacimientos (mín.–máx.; de qué familias, en {@link WeightTable#TERRAIN_FAMILIES}). TER06 y TER07 solo salen en
     * cinturones y gaseosos.
     */
    static List<DistrictKind> terrains() {
        return List.of(
                terrain("TER01", "Llanura", 7, 0, 0, 2, "", "", "",
                        "Mucho sitio: viviendas, granjas e industria pesada. Pocos yacimientos."),
                terrain("TER02", "Colinas", 5, 0, 1, 2, "", "", "",
                        "Viviendas, granjas, minas e industria ligera; sin industria pesada."),
                terrain("TER03", "Montaña", 3, -1, 2, 3, "", "", DRY,
                        "Casi todos sus cupos tienen mena o mineral. Cuesta urbanizarla."),
                terrain("TER04", "Cuenca", 5, 0, 1, 3, "", "", "",
                        "Gases y agua; admite viviendas, granjas e industria pesada."),
                terrain("TER05", "Campo volcánico", 3, -1, 2, 3, "", "", DRY,
                        "Menas, minerales y plantas geotérmicas. Cuesta urbanizarlo."),
                terrain("TER06", "Asteroides", 3, -3, 2, 3, "ZON14", "", "ZON05," + DRY,
                        PlaceNotes.ASTEROIDS),
                terrain("TER07", "Capas de nubes", 5, -3, 3, 5, "ZON09", "", "ZON05,ZON08," + DRY,
                        "Sin superficie: plataformas flotantes en la atmósfera de un gigante gaseoso."),
                terrain("TER08", "Bosque", 5, 0, 0, 1, "", "", "",
                        "Viviendas y granjas; si tiene yacimiento, suele ser agua."),
                terrain("TER09", "Archipiélago", 4, 0, 1, 2, "", COAST, "",
                        "Islas: siempre tiene costa, y agua. Típico de los planetas oceánicos."),
                terrain("TER10", "Pantano", 4, 0, 1, 3, "", "", FERTILE_SOIL,
                        "Sobre todo gases, y algo de agua."),
                terrain("TER11", "Dunas", 6, -1, 1, 2, "", "", DRY,
                        "Mucho sitio para industria; sobre todo minerales. Cuesta urbanizarlas."),
                terrain("TER12", "Casquete de hielo", 4, -1, 2, 3, "", "", DRY,
                        "La mayor reserva de agua, y algún gas atrapado."),
                terrain("TER13", "Géiseres", 4, 0, 2, 3, "", "", DRY,
                        PlaceNotes.GEYSERS),
                terrain("TER14", "Cráter", 4, 0, 2, 3, "", "", DRY,
                        "Menas y minerales de un impacto. Típico de las lunas."));
    }

    static void seedDistricts(PlaceCatalogLoader.Repos r) {
        r.districts().saveAll(terrains());
    }

    /** Con qué no va la Costa: los climas secos, congelados o sin mar. */
    static final String COAST_EXCLUDES = "ZON02,ZON09,ZON13,ZON14," + GLACIAL;
    /** Con qué no va el Suelo fértil. */
    static final String FERTILE_EXCLUDES = "ZON03,ZON07,ZON09,ZON13,ZON14," + GLACIAL + "," + TOXIC;

    /**
     * Climas (docs/diseno-distritos.md 4.1), habitables o no, con su urbanizabilidad, y características (4.3). Los códigos
     * son los de las zonas del primer modelo; ya no existen ZON10 (Microgravedad: es el terreno Asteroides) ni ZON11 (Ruinas).
     */
    static List<DistrictZone> zones() {
        return List.of(
                habitable("ZON01", "Templado", Urbanizability.HIGH, false, "Aire respirable: viviendas, política y "
                        + "granjas."),
                habitable("ZON02", "Árido", Urbanizability.MEDIUM, false, PlaceNotes.ARID),
                habitable("ZON03", "Helado", Urbanizability.MEDIUM, true, "Viviendas pero no granjas; el agua sale como "
                        + "hielo. Es el clima de los polos de un planeta habitable."),
                climate("ZON09", "Atmósfera densa", Urbanizability.NONE, false, "Gigantes gaseosos: sin superficie."),
                scorching(),
                climate("ZON14", "Sin atmósfera", Urbanizability.LOW, false, "Vacío: solo hábitats; el agua sale como "
                        + "hielo."),
                habitable(TROPICAL, "Tropical", Urbanizability.MEDIUM, false, "Cálido y húmedo: viviendas y granjas."),
                climate(GLACIAL, "Glacial", Urbanizability.LOW, true, "Demasiado frío para vivir fuera: solo hábitats; "
                        + "el agua sale como hielo. Es el clima de los polos de un planeta no habitable."),
                climate(TOXIC, "Tóxico", Urbanizability.LOW, false, "Aire irrespirable: solo hábitats."),
                coast(),
                feature("ZON05", "Actividad geotérmica", "ZON09", 0, 0, "Permite la planta geotérmica."),
                feature("ZON06", "Alta insolación", "ZON09", 0, 0, PlaceNotes.EXPOSED),
                feature("ZON07", "Irradiado", FERTILE_SOIL, -1, 0, "Un nivel menos de urbanizabilidad; sin granjas."),
                feature("ZON08", "Inestable", "ZON09", 0, -2, "Dos cupos menos; sin industria pesada."),
                feature(FERTILE_SOIL, "Suelo fértil", FERTILE_EXCLUDES, 0, 0, PlaceNotes.FERTILE));
    }

    static void seedZones(PlaceCatalogLoader.Repos r) {
        r.zones().saveAll(zones());
    }

    /** Demasiado calor para el agua: ningún yacimiento es de ella. */
    private static DistrictZone scorching() {
        DistrictZone z = climate(ScorchingWithoutWater.CLIMATE, "Abrasador", Urbanizability.LOW, false,
                ScorchingWithoutWater.NOTES);
        z.setBlockedFamily(ScorchingWithoutWater.WATER_FAMILY);
        return z;
    }

    private static DistrictZone coast() {
        DistrictZone z = feature(COAST, "Costa", COAST_EXCLUDES, 0, 0,
                "Al menos uno de sus yacimientos es de agua; permite la desalinizadora.");
        z.setDepositResource(WATER);
        return z;
    }

    /** Factor de distritos (%) por tipo de planeta (7.1). */
    static final Map<String, Integer> PLANET_DISTRICT_FACTORS = Map.of("PLA01", 100, "PLA02", 80, "PLA03", 100,
            "PLA04", 90, "PLA05", 90, "PLA06", 100, "PLA07", 60, "PLA08", 120, "PLA09", 100);

    static final Map<String, String> PLANET_NOTES = Map.of(
            "PLA07", "Sin superficie habitable: la población vive en el distrito orbital (sin hábitats).",
            "PLA08", "Cinturón de asteroides: la población vive en el distrito orbital (sin hábitats).");

    /** Probabilidad (%) de ser habitable en la órbita templada; los tipos que no están no lo son nunca. */
    static final Map<String, Integer> HABITABLE_CHANCE = Map.of("PLA01", 95, "PLA02", 90, "PLA03", 50, "PLA04", 35,
            "PLA05", 15);

    static void seedPlanets(PlaceCatalogLoader.Repos r) {
        planet(r, "PLA01", "Continental", MOON_CHANCE, 1, 1, false, "#4CAF50");
        planet(r, "PLA02", "Oceánico", MOON_CHANCE, 1, 1, false, "#2196F3");
        planet(r, "PLA03", "Desértico", MOON_CHANCE, 1, 1, false, "#E0B050");
        planet(r, "PLA04", "Helado", MOON_CHANCE, 1, 1, false, "#B3E5FC");
        planet(r, "PLA05", "Volcánico", MOON_CHANCE, 1, 1, false, "#E64A19");
        planet(r, "PLA06", "Rocoso", MOON_CHANCE, 1, 1, false, "#9E9E9E");
        planet(r, "PLA07", "Gaseoso", MOON_CHANCE, 1, 1, false, "#FFB74D");
        planet(r, "PLA08", "Cinturón", 0, 0, 0, false, "#795548");
        PlanetType moon = planet(r, "PLA09", "Luna", 0, 0, 0, true, "#BDBDBD");
        moon.setNotes("Satélite de un planeta: subcolonia del mismo dueño que comparte su almacén.");
        r.planets().save(moon);
    }

    /** Franja habitable de cada estrella: primera y última órbita (0 = sin franja). */
    static final Map<String, int[]> STAR_BANDS = Map.of("EST01", new int[] {1, 1}, "EST02", new int[] {1, 2},
            "EST03", new int[] {2, 3}, "EST04", new int[] {3, 4}, "EST05", new int[] {4, 5}, "EST06", new int[] {4, 5},
            "EST07", new int[] {1, 1}, "EST08", new int[] {0, 0});

    static void seedStars(PlaceCatalogLoader.Repos r) {
        star(r, "EST01", "Enana roja", 1, 4, 60, "#E57373");
        star(r, "EST02", "Naranja", 2, 6, 85, "#FFB74D");
        star(r, "EST03", "Amarilla", 3, 7, 100, "#FFF176");
        star(r, "EST04", "Blanca", 2, 6, 120, "#F5F5F5");
        star(r, "EST05", "Gigante azul", 1, 5, 160, "#64B5F6");
        star(r, "EST06", "Gigante roja", 2, 5, 90, "#EF5350");
        star(r, "EST07", "Enana blanca", 1, 3, 50, "#E0E0E0");
        star(r, "EST08", "Púlsar", 1, 3, 70, "#CE93D8");
    }

    static void seedSectors(PlaceCatalogLoader.Repos r) {
        sector(r, "SEC01", "Brazo espiral", SectorRole.NORMAL, 5, 8, 25);
        sector(r, "SEC02", "Núcleo denso", SectorRole.NORMAL, 6, 9, 25);
        sector(r, "SEC03", "Nebulosa", SectorRole.NORMAL, 5, 7, 30);
        sector(r, "SEC04", "Marca minera", SectorRole.NORMAL, 5, 7, 25);
        sector(r, "SEC05", "Periferia", SectorRole.NORMAL, 4, 6, 30);
        sector(r, "SEC06", "Inicial de jugador", SectorRole.PLAYER_START, 5, 7, 10);
        sector(r, "SEC07", "Núcleo imperial", SectorRole.IMPERIAL_CORE, 4, 6, 10);
        sector(r, "SEC08", "Zona de facción", SectorRole.FACTION_ZONE, 5, 7, 15);
    }

    /** Cuánto cambian los rasgos de planeta la probabilidad de Suelo fértil (%). */
    static final int FERTILE_TRAIT = 150;
    static final int HOSTILE_TRAIT = -80;

    static void seedTraits(PlaceCatalogLoader.Repos r) {
        fertility(r, "RAS01", "Fértil", FERTILE_TRAIT, false);
        trait(r, "RAS02", "Rico en menas", TraitTarget.FAMILY_RICHNESS, "FAM01", 50, false);
        trait(r, "RAS03", "Rico en minerales", TraitTarget.FAMILY_RICHNESS, "FAM02", 50, false);
        trait(r, "RAS04", "Bolsas de gas", TraitTarget.FAMILY_RICHNESS, "FAM03", 50, false);
        trait(r, "RAS05", "Acuíferos", TraitTarget.FAMILY_RICHNESS, "FAM04", 50, false);
        trait(r, "RAS06", "Clima templado", TraitTarget.HABITABILITY, "", 20, false);
        trait(r, "RAS07", "Radiactivo", TraitTarget.HABITABILITY, "", DistrictRules.NEVER_HABITABLE, true);
        trait(r, "RAS08", "Gravedad alta", TraitTarget.HABITABILITY, "", -15, true);
        trait(r, "RAS09", "Tormentas perpetuas", TraitTarget.ENERGY, "", -30, true);
        trait(r, "RAS10", "Atmósfera tenue", TraitTarget.ENERGY, "", 20, false);
        TraitType ruins = new TraitType("RAS11", "Ruinas imperiales");
        ruins.setTarget(TraitTarget.NONE);
        ruins.setNotes("Restos del Imperio Caído: reliquias. Su efecto se define con las facciones (fase 8).");
        r.traits().save(ruins);
        trait(r, "RAS12", "Geotermia", TraitTarget.ENERGY, "", 30, false);
        fertility(r, "RAS13", "Ecosistema hostil", HOSTILE_TRAIT, true);
        trait(r, "RAS14", "Superficie inestable", TraitTarget.DISTRICT_COUNT, "", -20, true);
    }

    static void seedGalaxies(PlaceCatalogLoader.Repos r) {
        GalaxyTemplate g = new GalaxyTemplate("GAL01", "Galaxia pequeña (2–6 jugadores)");
        g.setShape(GalaxyShape.SPIRAL);
        g.setMinPlayers(2);
        g.setMaxPlayers(6);
        g.setMinNeutralSectors(2);
        g.setMaxNeutralSectors(4);
        g.setFactionZones(3);
        g.setImperialCore(true);
        g.setExtraRoutesPercent(30);
        g.setMinInterSectorRoutes(1);
        g.setMaxInterSectorRoutes(2);
        g.setHomePlanetType("PLA01");
        g.setHomePlanetSize("TAM4");
        g.setHomeRichness("RIQ3");
        g.setHomeDistricts(HOME_DISTRICTS);
        g.setNotes("Un sector inicial por jugador, sectores neutrales, núcleo imperial y tres zonas de facción.");
        r.galaxies().save(g);
    }

    // ---------- Porcentajes ----------

    static List<PlaceWeight> weights() {
        List<PlaceWeight> out = new ArrayList<>();
        Rows gs = new Rows(out, WeightTable.GALAXY_SECTORS, NEUTRAL_SECTORS);
        gs.row("GAL01", 40, 15, 15, 15, 15);

        Rows ss = new Rows(out, WeightTable.SECTOR_STARS, STARS);
        ss.row("SEC01", 20, 25, 25, 12, 3, 6, 6, 3);
        ss.row("SEC02", 15, 15, 10, 10, 8, 18, 14, 10);
        ss.row("SEC03", 15, 12, 10, 22, 20, 6, 8, 7);
        ss.row("SEC04", 30, 18, 10, 8, 3, 10, 12, 9);
        ss.row("SEC05", 45, 20, 10, 5, 1, 8, 8, 3);
        ss.row("SEC06", 15, 30, 35, 12, 2, 3, 2, 1);
        ss.row("SEC07", 10, 20, 25, 15, 8, 10, 7, 5);
        ss.row("SEC08", 20, 25, 25, 12, 4, 6, 5, 3);

        Rows sr = new Rows(out, WeightTable.SECTOR_RICHNESS, FAMILIES);
        sr.row("SEC01", 90, 90, 80, 120);
        sr.row("SEC02", 130, 140, 80, 70);
        sr.row("SEC03", 70, 90, 170, 90);
        sr.row("SEC04", 160, 120, 70, 80);
        sr.row("SEC05", 80, 80, 90, 150);
        sr.row("SEC06", 100, 100, 100, 100);
        sr.row("SEC07", 90, 110, 90, 90);
        sr.row("SEC08", 100, 100, 100, 100);

        Rows sp = new Rows(out, WeightTable.STAR_PLANETS, SURFACE_PLANETS);
        sp.row("EST01", 2, 2, 4, 8, 4, 10, 4, 6);
        sp.row("EST02", 7, 6, 6, 6, 4, 6, 6, 5);
        sp.row("EST03", 9, 8, 6, 5, 4, 5, 7, 5);
        sp.row("EST04", 4, 3, 9, 3, 7, 6, 7, 5);
        sp.row("EST05", 1, 1, 6, 2, 10, 5, 9, 5);
        sp.row("EST06", 2, 2, 8, 9, 3, 6, 6, 7);
        sp.row("EST07", 1, 1, 3, 6, 2, 10, 3, 9);
        sp.row("EST08", 0, 0, 2, 4, 4, 10, 3, 9);

        // Factor (%) de cada tipo de planeta según la zona orbital (7.2).
        Rows op = new Rows(out, WeightTable.ORBIT_PLANETS, SURFACE_PLANETS);
        op.row("ZOR1", 10, 10, 200, 0, 300, 150, 30, 100);
        op.row("ZOR2", 60, 60, 200, 20, 200, 120, 50, 100);
        op.row("ZOR3", 200, 200, 100, 50, 50, 100, 80, 100);
        op.row("ZOR4", 60, 60, 50, 200, 20, 100, 150, 100);
        op.row("ZOR5", 10, 10, 20, 300, 5, 100, 200, 100);

        Rows ps = new Rows(out, WeightTable.PLANET_SIZES, SIZES);
        ps.row("PLA01", 0, 15, 40, 35, 10);
        ps.row("PLA02", 0, 15, 40, 35, 10);
        ps.row("PLA03", 5, 25, 40, 25, 5);
        ps.row("PLA04", 10, 30, 35, 20, 5);
        ps.row("PLA05", 10, 35, 35, 15, 5);
        ps.row("PLA06", 20, 35, 30, 15, 0);
        ps.row("PLA07", 0, 0, 10, 40, 50);
        ps.row("PLA08", 0, 30, 50, 20, 0);
        ps.row("PLA09", 60, 35, 5, 0, 0);

        // Terrenos propios de los que no tienen superficie: Asteroides y Capas de nubes (4.2).
        Rows pd = new Rows(out, WeightTable.PLANET_DISTRICTS, OWN_TERRAINS);
        pd.row("PLA07", 12, 88);
        pd.row("PLA08", 100, 0);

        // Climas: habitables (Templado, Tropical, Árido, Helado) y no (Abrasador, Glacial, Tóxico, Sin atmósfera, Densa) (4.1).
        Rows pc = new Rows(out, WeightTable.PLANET_CLIMATES, CLIMATES);
        pc.row("PLA01", 55, 20, 15, 10, 15, 20, 65, 0, 0);
        pc.row("PLA02", 45, 40, 0, 15, 10, 30, 60, 0, 0);
        pc.row("PLA03", 10, 0, 80, 10, 45, 10, 25, 20, 0);
        pc.row("PLA04", 10, 0, 0, 90, 0, 75, 10, 15, 0);
        pc.row("PLA05", 15, 40, 45, 0, 65, 0, 30, 5, 0);
        pc.row("PLA06", 0, 0, 0, 0, 15, 15, 5, 65, 0);
        pc.row("PLA07", 0, 0, 0, 0, 0, 0, 0, 0, 100);
        pc.row("PLA08", 0, 0, 0, 0, 0, 0, 0, 100, 0);
        pc.row("PLA09", 0, 0, 0, 0, 0, 0, 0, 100, 0);

        terrainWeights(out);

        // Características (%): Costa, Geotérmica, Insolación, Irradiado, Inestable, Suelo fértil (4.3).
        Rows pz = new Rows(out, WeightTable.PLANET_ZONES, FEATURES);
        pz.row("PLA01", 12, 3, 5, 5, 3, 20);
        pz.row("PLA02", 35, 3, 5, 5, 3, 12);
        pz.row("PLA03", 0, 3, 10, 5, 3, 4);
        pz.row("PLA04", 0, 3, 5, 5, 3, 0);
        pz.row("PLA05", 0, 30, 5, 5, 15, 0);
        pz.row("PLA06", 0, 3, 5, 5, 3, 0);
        pz.row("PLA08", 0, 0, 5, 5, 0, 0);
        pz.row("PLA09", 0, 3, 5, 5, 3, 0);

        // Según la órbita (factor %): Templado, Tropical, Árido, Helado, Abrasador, Glacial y Alta insolación.
        String[] orbitZones = {"ZON01", TROPICAL, "ZON02", "ZON03", "ZON13", GLACIAL, "ZON06"};
        Rows oz = new Rows(out, WeightTable.ORBIT_ZONES, orbitZones);
        oz.row("ZOR1", 30, 50, 300, 10, 300, 10, 200);
        oz.row("ZOR2", 70, 150, 200, 30, 200, 30, 150);
        oz.row("ZOR3", 150, 120, 100, 100, 100, 100, 100);
        oz.row("ZOR4", 70, 30, 30, 200, 30, 200, 0);
        oz.row("ZOR5", 30, 0, 10, 300, 10, 300, 0);

        // Según la estrella (factor %): Alta insolación e Irradiado (la base de Irradiado es 5 %).
        String[] starZones = {"ZON06", "ZON07"};
        Rows sz = new Rows(out, WeightTable.STAR_ZONES, starZones);
        sz.row("EST01", 100, 0);
        sz.row("EST02", 100, 0);
        sz.row("EST03", 100, 0);
        sz.row("EST04", 200, 0);
        sz.row("EST05", 300, 300);
        sz.row("EST06", 100, 0);
        sz.row("EST07", 100, 0);
        sz.row("EST08", 100, 800);

        Rows pr = new Rows(out, WeightTable.PLANET_RESOURCES, EXTRACTABLE);
        pr.row("PLA01", 6, 4, 3, 3, 3, 2, 3, 1, 2, 1, 3);
        pr.row("PLA02", 10, 2, 2, 2, 2, 1, 1, 3, 2, 1, 4);
        pr.row("PLA03", 1, 4, 6, 5, 8, 3, 3, 1, 1, 2, 1);
        pr.row("PLA04", 10, 2, 1, 2, 3, 1, 2, 4, 6, 3, 3);
        pr.row("PLA05", 1, 8, 3, 6, 3, 10, 4, 2, 1, 1, 1);
        pr.row("PLA06", 2, 6, 6, 6, 6, 3, 6, 1, 1, 2, 1);
        pr.row("PLA07", 2, 1, 1, 1, 1, 2, 1, 10, 6, 10, 0);
        pr.row("PLA08", 4, 8, 7, 7, 6, 3, 6, 1, 1, 2, 1);
        pr.row("PLA09", 4, 4, 4, 4, 6, 3, 4, 1, 1, 6, 1);

        traitChances(out);
        return out;
    }

    /** Terrenos de cada clima, lo típico de cada planeta y de qué familias son los yacimientos de cada terreno (4.2). */
    private static void terrainWeights(List<PlaceWeight> out) {
        // Llanura, Colinas, Montaña, Cuenca, Volcánico, Bosque, Archipiélago, Pantano, Dunas, Casquete, Géiseres, Cráter.
        Rows ct = new Rows(out, WeightTable.CLIMATE_TERRAINS, CLIMATE_TERRAINS);
        ct.row("ZON01", 25, 20, 12, 12, 3, 18, 5, 5, 0, 0, 0, 0);
        ct.row(TROPICAL, 15, 12, 10, 10, 5, 25, 8, 15, 0, 0, 0, 0);
        ct.row("ZON02", 25, 17, 17, 8, 3, 0, 0, 0, 30, 0, 0, 0);
        ct.row("ZON03", 20, 13, 17, 10, 2, 10, 0, 0, 0, 23, 5, 0);
        ct.row("ZON13", 15, 12, 20, 8, 20, 0, 0, 0, 20, 0, 5, 0);
        ct.row(GLACIAL, 15, 10, 17, 10, 2, 0, 0, 0, 0, 30, 8, 8);
        ct.row(TOXIC, 17, 13, 13, 15, 10, 0, 8, 18, 0, 0, 6, 0);
        ct.row("ZON14", 17, 18, 25, 10, 5, 0, 0, 0, 0, 0, 0, 25);
        new Rows(out, WeightTable.CLIMATE_TERRAINS, OWN_TERRAINS).row("ZON09", 0, 100);

        // El terreno típico de cada tipo de planeta (factor %).
        factor(out, "PLA02", "TER09", 800);
        factor(out, "PLA03", "TER11", 150);
        factor(out, "PLA04", "TER12", 150);
        factor(out, "PLA05", "TER05", 400);
        factor(out, "PLA06", "TER03", 150);
        factor(out, "PLA09", "TER14", 150);

        // Metales, Minerales, Gases, Agua.
        Rows tf = new Rows(out, WeightTable.TERRAIN_FAMILIES, FAMILIES);
        tf.row("TER01", 50, 10, 0, 40);
        tf.row("TER02", 50, 40, 0, 10);
        tf.row("TER03", 60, 40, 0, 0);
        tf.row("TER04", 0, 0, 55, 45);
        tf.row("TER05", 45, 45, 10, 0);
        tf.row("TER06", 50, 30, 0, 20);
        tf.row("TER07", 0, 0, 100, 0);
        tf.row("TER08", 20, 10, 0, 70);
        tf.row("TER09", 0, 10, 20, 70);
        tf.row("TER10", 0, 10, 65, 25);
        tf.row("TER11", 20, 70, 10, 0);
        tf.row("TER12", 0, 0, 20, 80);
        tf.row("TER13", 0, 15, 65, 20);
        tf.row("TER14", 55, 30, 10, 5);
    }

    private static void factor(List<PlaceWeight> out, String planet, String terrain, int percent) {
        out.add(new PlaceWeight(WeightTable.PLANET_TERRAINS, planet, terrain, percent));
    }

    /** % de que un planeta de cada tipo tenga cada rasgo (PLANET_TRAITS: filas planeta, columnas rasgo). */
    private static void traitChances(List<PlaceWeight> out) {
        String[] habitable = {"PLA01", "PLA02", "PLA03"};
        chance(out, "RAS01", "PLA01", 10, "PLA02", 10, "PLA03", 3);
        chance(out, "RAS02", "PLA05", 10, "PLA06", 10, "PLA08", 12, "PLA03", 6);
        chance(out, "RAS03", "PLA03", 10, "PLA06", 8, "PLA09", 8, "PLA08", 8);
        chance(out, "RAS04", "PLA07", 15, "PLA04", 6);
        chance(out, "RAS05", "PLA04", 10, "PLA02", 8, "PLA01", 5);
        chance(out, "RAS06", "PLA01", 8, "PLA02", 6);
        chance(out, "RAS07", "PLA03", 5, "PLA06", 6, "PLA05", 5, "PLA09", 5);
        chance(out, "RAS08", "PLA06", 6, "PLA01", 4, "PLA03", 4);
        chance(out, "RAS09", "PLA07", 10, "PLA02", 6, "PLA03", 5);
        chance(out, "RAS10", "PLA06", 6, "PLA09", 8, "PLA03", 4);
        for (String p : habitable) {
            chance(out, "RAS11", p, 3);
        }
        chance(out, "RAS11", "PLA06", 3, "PLA09", 3);
        chance(out, "RAS12", "PLA05", 15, "PLA04", 4);
        chance(out, "RAS13", "PLA01", 4, "PLA02", 4);
        chance(out, "RAS14", "PLA05", 8, "PLA08", 5);
    }

    /** Pares planeta, % de un rasgo. */
    private static void chance(List<PlaceWeight> out, String trait, Object... planetPercent) {
        for (int i = 0; i < planetPercent.length; i += 2) {
            out.add(new PlaceWeight(WeightTable.PLANET_TRAITS, (String) planetPercent[i], trait,
                    ((Number) planetPercent[i + 1]).doubleValue()));
        }
    }

    /**
     * Filas de una tabla con sus columnas fijas. No se guarda el valor que no cambia nada: el 0 en las tablas de pesos
     * y porcentajes; el 100 en las de factores (sin dato vale ×1, y el 0 prohíbe).
     */
    private record Rows(List<PlaceWeight> out, WeightTable table, String[] columns) {
        void row(String row, double... values) {
            if (values.length != columns.length) {
                throw new IllegalArgumentException(table + " " + row + ": " + values.length + " valores para "
                        + columns.length + " columnas");
            }
            double neutral = table.getMode() == WeightTable.Mode.FACTOR ? 100 : 0;
            for (int i = 0; i < values.length; i++) {
                if (values[i] != neutral) {
                    out.add(new PlaceWeight(table, row, columns[i], values[i]));
                }
            }
        }
    }

    // ---------- Piezas ----------

    private static void size(PlaceCatalogLoader.Repos r, String code, String name) {
        PlanetSize s = new PlanetSize(code, name);
        s.setDistricts(SIZE_DISTRICTS.get(code));
        r.sizes().save(s);
    }

    private static void richness(PlaceCatalogLoader.Repos r, String code, String name, int stars, int yield) {
        RichnessLevel l = new RichnessLevel(code, name);
        l.setStars(stars);
        l.setYieldPercent(yield);
        r.richness().save(l);
    }

    private static void orbit(PlaceCatalogLoader.Repos r, String code, String name, int offset, String notes) {
        OrbitBand b = new OrbitBand(code, name);
        b.setOffset(offset);
        b.setHabitableFactorPercent(ORBIT_HABITABLE.get(code));
        b.setNotes(notes);
        r.orbits().save(b);
    }

    private static DistrictKind terrain(String code, String name, int slots, int urbanSteps, int minDeposits,
                                        int maxDeposits, String fixedClimate, String fixedFeature, String blocked,
                                        String notes) {
        DistrictKind d = new DistrictKind(code, name);
        d.setSlots(slots);
        d.setUrbanSteps(urbanSteps);
        d.setMinDeposits(minDeposits);
        d.setMaxDeposits(maxDeposits);
        d.setFixedClimate(fixedClimate);
        d.setFixedFeature(fixedFeature);
        d.setBlockedZones(blocked);
        d.setNotes(notes);
        return d;
    }

    private static DistrictZone habitable(String code, String name, Urbanizability urbanizability, boolean polar,
                                          String notes) {
        DistrictZone z = climate(code, name, urbanizability, polar, notes);
        z.setHabitable(true);
        return z;
    }

    private static DistrictZone climate(String code, String name, Urbanizability urbanizability, boolean polar,
                                        String notes) {
        DistrictZone z = new DistrictZone(code, name);
        z.setClimate(true);
        z.setUrbanizability(urbanizability);
        z.setPolar(polar);
        z.setNotes(notes);
        return z;
    }

    private static DistrictZone feature(String code, String name, String excludes, int urbanSteps, int slotsDelta,
                                        String notes) {
        DistrictZone z = new DistrictZone(code, name);
        z.setExcludes(excludes);
        z.setUrbanSteps(urbanSteps);
        z.setSlotsDelta(slotsDelta);
        z.setNotes(notes);
        return z;
    }

    private static PlanetType planet(PlaceCatalogLoader.Repos r, String code, String name, int moonChance,
                                     int minMoons, int maxMoons, boolean moon, String color) {
        PlanetType p = new PlanetType(code, name);
        p.setNotes(PLANET_NOTES.getOrDefault(code, ""));
        p.setHabitableChancePercent(HABITABLE_CHANCE.getOrDefault(code, 0));
        p.setMoonChancePercent(moonChance);
        p.setMinMoons(minMoons);
        p.setMaxMoons(maxMoons);
        p.setMoon(moon);
        p.setColor(color);
        p.setDistrictFactorPercent(PLANET_DISTRICT_FACTORS.get(code));
        r.planets().save(p);
        return p;
    }

    private static void star(PlaceCatalogLoader.Repos r, String code, String name, int minPlanets, int maxPlanets,
                             int solar, String color) {
        StarType s = new StarType(code, name);
        s.setMinPlanets(minPlanets);
        s.setMaxPlanets(maxPlanets);
        s.setSolarEnergyPercent(solar);
        s.setColor(color);
        int[] band = STAR_BANDS.get(code);
        s.setHabitableFrom(band[0]);
        s.setHabitableTo(band[1]);
        r.stars().save(s);
    }

    private static void sector(PlaceCatalogLoader.Repos r, String code, String name, SectorRole role, int minSystems,
                               int maxSystems, int variation) {
        SectorType s = new SectorType(code, name);
        s.setRole(role);
        s.setMinSystems(minSystems);
        s.setMaxSystems(maxSystems);
        s.setRichnessVariationPercent(variation);
        r.sectors().save(s);
    }

    private static void trait(PlaceCatalogLoader.Repos r, String code, String name, TraitTarget target,
                              String family, int modifier, boolean negative) {
        TraitType t = new TraitType(code, name);
        t.setTarget(target);
        t.setFamily(family);
        t.setModifierPercent(modifier);
        t.setNegative(negative);
        r.traits().save(t);
    }

    /** Rasgo que cambia la probabilidad de Suelo fértil en los distritos del planeta. */
    private static void fertility(PlaceCatalogLoader.Repos r, String code, String name, int modifier,
                                  boolean negative) {
        TraitType t = new TraitType(code, name);
        makeFertility(t, modifier);
        t.setNegative(negative);
        r.traits().save(t);
    }

    static void makeFertility(TraitType t, int modifier) {
        t.setTarget(TraitTarget.ZONE_CHANCE);
        t.setFamily("");
        t.setZone(FERTILE_SOIL);
        t.setModifierPercent(modifier);
    }
}
