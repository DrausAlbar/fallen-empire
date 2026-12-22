package com.microgames.fallenempire.map.catalog.seed;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import com.microgames.fallenempire.map.catalog.DistrictKind;
import com.microgames.fallenempire.map.catalog.DistrictKindRepository;
import com.microgames.fallenempire.map.catalog.GalaxyShape;
import com.microgames.fallenempire.map.catalog.GalaxyTemplate;
import com.microgames.fallenempire.map.catalog.GalaxyTemplateRepository;
import com.microgames.fallenempire.map.catalog.PlaceWeight;
import com.microgames.fallenempire.map.catalog.PlaceWeightRepository;
import com.microgames.fallenempire.map.catalog.PlanetSize;
import com.microgames.fallenempire.map.catalog.PlanetSizeRepository;
import com.microgames.fallenempire.map.catalog.PlanetType;
import com.microgames.fallenempire.map.catalog.PlanetTypeRepository;
import com.microgames.fallenempire.map.catalog.RichnessLevel;
import com.microgames.fallenempire.map.catalog.RichnessLevelRepository;
import com.microgames.fallenempire.map.catalog.SectorRole;
import com.microgames.fallenempire.map.catalog.SectorType;
import com.microgames.fallenempire.map.catalog.SectorTypeRepository;
import com.microgames.fallenempire.map.catalog.StarType;
import com.microgames.fallenempire.map.catalog.StarTypeRepository;
import com.microgames.fallenempire.map.catalog.TraitTarget;
import com.microgames.fallenempire.map.catalog.TraitType;
import com.microgames.fallenempire.map.catalog.TraitTypeRepository;
import com.microgames.fallenempire.map.catalog.WeightTable;

/**
 * Borrador inicial del catálogo de lugares (docs/plan-colonias.md 2.3 y 6.1): tamaños, niveles de riqueza, tipos de
 * distrito, planeta, estrella y sector, rasgos, la plantilla de galaxia pequeña y sus porcentajes. Son números de
 * partida para editar en la herramienta (pestaña Lugares): cada catálogo se carga solo si su tabla está vacía, y los
 * porcentajes solo si no hay ninguno.
 */
final class PlaceCatalogBaseline {

    private PlaceCatalogBaseline() {
    }

    // Columnas de las tablas de porcentajes, en el orden de las filas de abajo.
    static final String[] SIZES = {"TAM1", "TAM2", "TAM3", "TAM4", "TAM5"};
    static final String[] DISTRICTS = {"DIS01", "DIS02", "DIS03", "DIS04"};
    static final String[] FAMILIES = {"FAM01", "FAM02", "FAM03", "FAM04", "FAM05"};
    static final String[] STARS = {"EST01", "EST02", "EST03", "EST04", "EST05", "EST06", "EST07", "EST08"};
    static final String[] SURFACE_PLANETS = {"PLA01", "PLA02", "PLA03", "PLA04", "PLA05", "PLA06", "PLA07", "PLA08"};
    static final String[] NEUTRAL_SECTORS = {"SEC01", "SEC02", "SEC03", "SEC04", "SEC05"};
    /** Agua, hematita, bauxita, calcopirita, cuarzo, azufre, grafito, H, N, He, O, vegetal, animal, agrícolas. */
    static final String[] EXTRACTABLE = {"RES000", "RES002", "RES003", "RES004", "RES005", "RES006", "RES007",
            "RES008", "RES009", "RES010", "RES011", "RES013", "RES014", "RES015"};

    record Repos(GalaxyTemplateRepository galaxies, SectorTypeRepository sectors, StarTypeRepository stars,
                 PlanetTypeRepository planets, PlanetSizeRepository sizes, DistrictKindRepository districts,
                 TraitTypeRepository traits, RichnessLevelRepository richness, PlaceWeightRepository weights) {
    }

    static void seed(Repos r) {
        if (r.sizes().count() == 0) {
            seedSizes(r.sizes());
        }
        if (r.richness().count() == 0) {
            seedRichness(r.richness());
        }
        if (r.districts().count() == 0) {
            seedDistricts(r.districts());
        }
        if (r.planets().count() == 0) {
            seedPlanets(r.planets());
        }
        if (r.stars().count() == 0) {
            seedStars(r.stars());
        }
        if (r.sectors().count() == 0) {
            seedSectors(r.sectors());
        }
        if (r.traits().count() == 0) {
            seedTraits(r.traits());
        }
        ensureMoonChance(r.planets());
        if (r.galaxies().count() == 0) {
            seedGalaxies(r.galaxies());
        }
        if (r.weights().count() == 0) {
            r.weights().saveAll(weights());
        }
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
    static void ensureMoonChance(PlanetTypeRepository repo) {
        for (PlanetType p : repo.findAll()) {
            int[] old = FIRST_DRAFT_MOONS.get(p.getCode());
            if (old != null && p.getMoonChancePercent() == 0 && p.getMinMoons() == old[0] && p.getMaxMoons() == old[1]) {
                p.setMoonChancePercent(MOON_CHANCE);
                p.setMinMoons(1);
                p.setMaxMoons(1);
                repo.save(p);
            }
        }
    }

    // ---------- Fichas ----------

    static void seedSizes(PlanetSizeRepository repo) {
        size(repo, "TAM1", "Diminuto", 3);
        size(repo, "TAM2", "Pequeño", 5);
        size(repo, "TAM3", "Mediano", 8);
        size(repo, "TAM4", "Grande", 11);
        size(repo, "TAM5", "Enorme", 14);
    }

    static void seedRichness(RichnessLevelRepository repo) {
        richness(repo, "RIQ1", "Escaso", 1, 25);
        richness(repo, "RIQ2", "Pobre", 2, 60);
        richness(repo, "RIQ3", "Normal", 3, 100);
        richness(repo, "RIQ4", "Rico", 4, 150);
        richness(repo, "RIQ5", "Muy rico", 5, 220);
    }

    static void seedDistricts(DistrictKindRepository repo) {
        district(repo, "DIS01", "Habitable", "", "", false, "Admite viviendas y la mayor parte de la industria.");
        district(repo, "DIS02", "Fértil", "", "FAM05", false, "Granjas: su fuente es un recurso agrícola.");
        district(repo, "DIS03", "Yacimiento", "", "FAM01,FAM02,FAM03,FAM04", false,
                "Minas, canteras, pozos y gasíferas: su fuente es una mena, un mineral, un gas o agua.");
        district(repo, "DIS04", "Yermo", "DIS01,DIS02", "", true,
                "Terreno sin uso natural: industria pesada y plantas eléctricas. Queda si no sale ningún otro tipo.");
    }

    static void seedPlanets(PlanetTypeRepository repo) {
        planet(repo, "PLA01", "Continental", 80, MOON_CHANCE, 1, 1, false, "#4CAF50", "");
        planet(repo, "PLA02", "Oceánico", 70, MOON_CHANCE, 1, 1, false, "#2196F3", "");
        planet(repo, "PLA03", "Desértico", 40, MOON_CHANCE, 1, 1, false, "#E0B050", "");
        planet(repo, "PLA04", "Helado", 20, MOON_CHANCE, 1, 1, false, "#B3E5FC", "");
        planet(repo, "PLA05", "Volcánico", 10, MOON_CHANCE, 1, 1, false, "#E64A19", "");
        planet(repo, "PLA06", "Rocoso", 15, MOON_CHANCE, 1, 1, false, "#9E9E9E", "");
        planet(repo, "PLA07", "Gaseoso", 0, MOON_CHANCE, 1, 1, false, "#FFB74D",
                "Sin superficie habitable: la población vive en el distrito orbital y en hábitats.");
        planet(repo, "PLA08", "Cinturón", 0, 0, 0, 0, false, "#795548",
                "Cinturón de asteroides: la población vive en el distrito orbital y en hábitats.");
        planet(repo, "PLA09", "Luna", 10, 0, 0, 0, true, "#BDBDBD",
                "Satélite de un planeta: subcolonia del mismo dueño que comparte su almacén.");
    }

    static void seedStars(StarTypeRepository repo) {
        star(repo, "EST01", "Enana roja", 1, 4, 60, "#E57373");
        star(repo, "EST02", "Naranja", 2, 6, 85, "#FFB74D");
        star(repo, "EST03", "Amarilla", 3, 7, 100, "#FFF176");
        star(repo, "EST04", "Blanca", 2, 6, 120, "#F5F5F5");
        star(repo, "EST05", "Gigante azul", 1, 5, 160, "#64B5F6");
        star(repo, "EST06", "Gigante roja", 2, 5, 90, "#EF5350");
        star(repo, "EST07", "Enana blanca", 1, 3, 50, "#E0E0E0");
        star(repo, "EST08", "Púlsar", 1, 3, 70, "#CE93D8");
    }

    static void seedSectors(SectorTypeRepository repo) {
        sector(repo, "SEC01", "Brazo espiral", SectorRole.NORMAL, 5, 8, 25);
        sector(repo, "SEC02", "Núcleo denso", SectorRole.NORMAL, 6, 9, 25);
        sector(repo, "SEC03", "Nebulosa", SectorRole.NORMAL, 5, 7, 30);
        sector(repo, "SEC04", "Marca minera", SectorRole.NORMAL, 5, 7, 25);
        sector(repo, "SEC05", "Periferia", SectorRole.NORMAL, 4, 6, 30);
        sector(repo, "SEC06", "Inicial de jugador", SectorRole.PLAYER_START, 5, 7, 10);
        sector(repo, "SEC07", "Núcleo imperial", SectorRole.IMPERIAL_CORE, 4, 6, 10);
        sector(repo, "SEC08", "Zona de facción", SectorRole.FACTION_ZONE, 5, 7, 15);
    }

    static void seedTraits(TraitTypeRepository repo) {
        trait(repo, "RAS01", "Fértil", TraitTarget.FAMILY_RICHNESS, "FAM05", 50, false);
        trait(repo, "RAS02", "Rico en menas", TraitTarget.FAMILY_RICHNESS, "FAM01", 50, false);
        trait(repo, "RAS03", "Rico en minerales", TraitTarget.FAMILY_RICHNESS, "FAM02", 50, false);
        trait(repo, "RAS04", "Bolsas de gas", TraitTarget.FAMILY_RICHNESS, "FAM03", 50, false);
        trait(repo, "RAS05", "Acuíferos", TraitTarget.FAMILY_RICHNESS, "FAM04", 50, false);
        trait(repo, "RAS06", "Clima templado", TraitTarget.HABITABILITY, "", 20, false);
        trait(repo, "RAS07", "Radiactivo", TraitTarget.HABITABILITY, "", -30, true);
        trait(repo, "RAS08", "Gravedad alta", TraitTarget.HABITABILITY, "", -15, true);
        trait(repo, "RAS09", "Tormentas perpetuas", TraitTarget.ENERGY, "", -30, true);
        trait(repo, "RAS10", "Atmósfera tenue", TraitTarget.ENERGY, "", 20, false);
        TraitType ruins = new TraitType("RAS11", "Ruinas imperiales");
        ruins.setTarget(TraitTarget.NONE);
        ruins.setNotes("Restos del Imperio Caído: reliquias. Su efecto se define con las facciones (fase 8).");
        repo.save(ruins);
        trait(repo, "RAS12", "Geotermia", TraitTarget.ENERGY, "", 30, false);
        trait(repo, "RAS13", "Ecosistema hostil", TraitTarget.FAMILY_RICHNESS, "FAM05", -40, true);
        trait(repo, "RAS14", "Superficie inestable", TraitTarget.DISTRICT_COUNT, "", -20, true);
    }

    static void seedGalaxies(GalaxyTemplateRepository repo) {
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
        g.setNotes("Un sector inicial por jugador, sectores neutrales, núcleo imperial y tres zonas de facción.");
        repo.save(g);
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
        sr.row("SEC01", 90, 90, 80, 120, 140);
        sr.row("SEC02", 130, 140, 80, 70, 70);
        sr.row("SEC03", 70, 90, 170, 90, 80);
        sr.row("SEC04", 160, 120, 70, 80, 70);
        sr.row("SEC05", 80, 80, 90, 150, 60);
        sr.row("SEC06", 100, 100, 100, 100, 100);
        sr.row("SEC07", 90, 110, 90, 90, 90);
        sr.row("SEC08", 100, 100, 100, 100, 100);

        Rows sp = new Rows(out, WeightTable.STAR_PLANETS, SURFACE_PLANETS);
        sp.row("EST01", 2, 2, 4, 8, 4, 10, 4, 6);
        sp.row("EST02", 7, 6, 6, 6, 4, 6, 6, 5);
        sp.row("EST03", 9, 8, 6, 5, 4, 5, 7, 5);
        sp.row("EST04", 4, 3, 9, 3, 7, 6, 7, 5);
        sp.row("EST05", 1, 1, 6, 2, 10, 5, 9, 5);
        sp.row("EST06", 2, 2, 8, 9, 3, 6, 6, 7);
        sp.row("EST07", 1, 1, 3, 6, 2, 10, 3, 9);
        sp.row("EST08", 0, 0, 2, 4, 4, 10, 3, 9);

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

        Rows pd = new Rows(out, WeightTable.PLANET_DISTRICTS, DISTRICTS);
        pd.row("PLA01", 70, 55, 30, 10);
        pd.row("PLA02", 55, 60, 25, 5);
        pd.row("PLA03", 35, 10, 50, 40);
        pd.row("PLA04", 15, 5, 55, 45);
        pd.row("PLA05", 5, 5, 70, 50);
        pd.row("PLA06", 10, 5, 60, 55);
        pd.row("PLA07", 0, 0, 80, 30);
        pd.row("PLA08", 0, 0, 85, 30);
        pd.row("PLA09", 5, 0, 65, 50);

        Rows pr = new Rows(out, WeightTable.PLANET_RESOURCES, EXTRACTABLE);
        pr.row("PLA01", 6, 4, 3, 3, 3, 2, 3, 1, 2, 1, 3, 8, 7, 8);
        pr.row("PLA02", 10, 2, 2, 2, 2, 1, 1, 3, 2, 1, 4, 6, 9, 5);
        pr.row("PLA03", 1, 4, 6, 5, 8, 3, 3, 1, 1, 2, 1, 2, 1, 3);
        pr.row("PLA04", 10, 2, 1, 2, 3, 1, 2, 4, 6, 3, 3, 1, 1, 1);
        pr.row("PLA05", 1, 8, 3, 6, 3, 10, 4, 2, 1, 1, 1, 1, 1, 1);
        pr.row("PLA06", 2, 6, 6, 6, 6, 3, 6, 1, 1, 2, 1, 1, 1, 1);
        pr.row("PLA07", 2, 1, 1, 1, 1, 2, 1, 10, 6, 10, 5, 1, 1, 1);
        pr.row("PLA08", 4, 8, 7, 7, 6, 3, 6, 1, 1, 2, 1, 1, 1, 1);
        pr.row("PLA09", 4, 4, 4, 4, 6, 3, 4, 1, 1, 6, 1, 1, 1, 1);

        traitChances(out);
        return out;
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

    /** Filas de una tabla con sus columnas fijas; los ceros no se guardan. */
    private record Rows(List<PlaceWeight> out, WeightTable table, String[] columns) {
        void row(String row, double... values) {
            if (values.length != columns.length) {
                throw new IllegalArgumentException(table + " " + row + ": " + values.length + " valores para "
                        + columns.length + " columnas");
            }
            for (int i = 0; i < values.length; i++) {
                if (values[i] != 0) {
                    out.add(new PlaceWeight(table, row, columns[i], values[i]));
                }
            }
        }
    }

    // ---------- Piezas ----------

    private static void size(PlanetSizeRepository repo, String code, String name, int districts) {
        PlanetSize s = new PlanetSize(code, name);
        s.setDistricts(districts);
        repo.save(s);
    }

    private static void richness(RichnessLevelRepository repo, String code, String name, int stars, int yield) {
        RichnessLevel r = new RichnessLevel(code, name);
        r.setStars(stars);
        r.setYieldPercent(yield);
        repo.save(r);
    }

    private static void district(DistrictKindRepository repo, String code, String name, String excludes,
                                 String families, boolean fallback, String notes) {
        DistrictKind d = new DistrictKind(code, name);
        d.setExcludes(excludes);
        d.setSourceFamilies(families);
        d.setFallback(fallback);
        d.setNotes(notes);
        repo.save(d);
    }

    private static void planet(PlanetTypeRepository repo, String code, String name, int habitability,
                               int moonChance, int minMoons, int maxMoons, boolean moon, String color,
                               String notes) {
        PlanetType p = new PlanetType(code, name);
        p.setNotes(notes);
        p.setHabitabilityPercent(habitability);
        p.setMoonChancePercent(moonChance);
        p.setMinMoons(minMoons);
        p.setMaxMoons(maxMoons);
        p.setMoon(moon);
        p.setColor(color);
        repo.save(p);
    }

    private static void star(StarTypeRepository repo, String code, String name, int minPlanets, int maxPlanets,
                             int solar, String color) {
        StarType s = new StarType(code, name);
        s.setMinPlanets(minPlanets);
        s.setMaxPlanets(maxPlanets);
        s.setSolarEnergyPercent(solar);
        s.setColor(color);
        repo.save(s);
    }

    private static void sector(SectorTypeRepository repo, String code, String name, SectorRole role, int minSystems,
                               int maxSystems, int variation) {
        SectorType s = new SectorType(code, name);
        s.setRole(role);
        s.setMinSystems(minSystems);
        s.setMaxSystems(maxSystems);
        s.setRichnessVariationPercent(variation);
        repo.save(s);
    }

    private static void trait(TraitTypeRepository repo, String code, String name, TraitTarget target,
                              String family, int modifier, boolean negative) {
        TraitType t = new TraitType(code, name);
        t.setTarget(target);
        t.setFamily(family);
        t.setModifierPercent(modifier);
        t.setNegative(negative);
        repo.save(t);
    }
}
