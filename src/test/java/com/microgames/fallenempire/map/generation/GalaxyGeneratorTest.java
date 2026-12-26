package com.microgames.fallenempire.map.generation;

import com.microgames.fallenempire.map.catalog.DistrictKind;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;

import com.microgames.fallenempire.economy.catalog.Resource;
import com.microgames.fallenempire.map.catalog.DistrictRules;
import com.microgames.fallenempire.map.catalog.GalaxyTemplate;
import com.microgames.fallenempire.map.catalog.HomeLayout;
import com.microgames.fallenempire.map.catalog.OrbitZones;
import com.microgames.fallenempire.map.catalog.PlaceCatalog;
import com.microgames.fallenempire.map.catalog.SectorRole;
import com.microgames.fallenempire.map.catalog.WeightTable;
import com.microgames.fallenempire.map.catalog.seed.PlaceCatalogFixture;
import com.microgames.fallenempire.map.generation.GeneratedGalaxy.Body;
import com.microgames.fallenempire.map.generation.GeneratedGalaxy.District;
import com.microgames.fallenempire.map.generation.GeneratedGalaxy.Lane;
import com.microgames.fallenempire.map.generation.GeneratedGalaxy.Source;
import com.microgames.fallenempire.map.generation.GeneratedGalaxy.SystemSpot;
import com.microgames.fallenempire.map.generation.Geometry.Point;

class GalaxyGeneratorTest {

    private static final String TEMPLATE = "GAL01";
    private static final long[] SEEDS = { 1L, 42L, 834_221L, -7L, 2026L };

    private final PlaceCatalog catalog = PlaceCatalogFixture.seeded().catalog();
    private final GalaxyGenerator.Names names = new GalaxyGenerator.Names(
            List.of("Ardent", "Halo", "Vesper", "Ossian"), List.of("Vela", "Kesra", "Orvane", "Talis", "Myrr"));

    private GeneratedGalaxy generate(int players, long seed) {
        return GalaxyGenerator.generate(catalog, TEMPLATE, players, seed, names);
    }

    @Test
    void laMismaSemillaDaElMismoMapaYOtraSemillaOtro() {
        assertEquals(generate(4, 42L), generate(4, 42L));
        assertNotEquals(generate(4, 42L), generate(4, 43L));
    }

    @Test
    void losSectoresSiguenLaPlantilla() {
        GalaxyTemplate g = catalog.galaxy(TEMPLATE).orElseThrow();
        for (int players = g.getMinPlayers(); players <= g.getMaxPlayers(); players++) {
            for (long seed : SEEDS) {
                GeneratedGalaxy map = generate(players, seed);
                assertEquals(players, count(map, SectorRole.PLAYER_START));
                assertEquals(1, count(map, SectorRole.IMPERIAL_CORE));
                assertEquals(g.getFactionZones(), count(map, SectorRole.FACTION_ZONE));
                long neutrals = count(map, SectorRole.NORMAL);
                assertTrue(neutrals >= g.getMinNeutralSectors() && neutrals <= g.getMaxNeutralSectors(),
                        "neutrales: " + neutrals);
                Set<Integer> zones = map.sectors().stream().filter(s -> s.role() == SectorRole.FACTION_ZONE)
                        .map(s -> s.zone()).collect(Collectors.toSet());
                assertEquals(IntStream.rangeClosed(1, g.getFactionZones()).boxed().collect(Collectors.toSet()), zones);
            }
        }
    }

    @Test
    void lasRutasUnenTodaLaGalaxiaSinCruzarse() {
        for (long seed : SEEDS) {
            GeneratedGalaxy map = generate(6, seed);
            assertEquals(map.systems().size(), reachable(map), "semilla " + seed);
            List<Lane> lanes = map.lanes();
            for (int i = 0; i < lanes.size(); i++) {
                for (int j = i + 1; j < lanes.size(); j++) {
                    assertFalse(crosses(map, lanes.get(i), lanes.get(j)),
                            "semilla " + seed + ": " + lanes.get(i) + " cruza " + lanes.get(j));
                }
            }
            for (Lane l : lanes) {
                assertTrue(l.a() < l.b());
                boolean between = map.systems().get(l.a()).sector() != map.systems().get(l.b()).sector();
                assertEquals(between, l.interSector(), l.toString());
            }
        }
    }

    @Test
    void cadaSistemaTieneLosRecursosQueSusPlanetasPuedenDar() {
        Set<String> all = catalog.extractable().stream().map(Resource::getCode).collect(Collectors.toSet());
        assertFalse(all.isEmpty());
        for (long seed : SEEDS) {
            GeneratedGalaxy map = generate(4, seed);
            for (int s = 0; s < map.systems().size(); s++) {
                int system = s;
                Set<String> found = map.bodies().stream().filter(b -> b.system() == system)
                        .flatMap(b -> sources(b).stream()).map(Source::resourceCode).collect(Collectors.toSet());
                Set<String> hostable = all.stream().filter(r -> hostable(map, system, r)).collect(Collectors.toSet());
                assertTrue(found.containsAll(hostable), "semilla " + seed + ", " + map.systems().get(s).name()
                        + " no tiene " + diff(hostable, found));
            }
        }
    }

    @Test
    void cadaInicioTieneElPlanetaNatalDeSuPlantilla() {
        GalaxyTemplate g = catalog.galaxy(TEMPLATE).orElseThrow();
        List<HomeLayout.Entry> layout = HomeLayout.parse(g.getHomeDistricts());
        List<String> deposits = layout.stream().flatMap(e -> e.deposits().stream()).map(HomeLayout.Deposit::resource)
                .toList();
        assertEquals(11, deposits.size());
        String temperate = OrbitZones.temperate(catalog).orElseThrow().getCode();
        for (long seed : SEEDS) {
            GeneratedGalaxy map = generate(5, seed);
            List<Body> homes = map.bodies().stream().filter(Body::home).toList();
            assertEquals(5, homes.size());
            Set<Integer> homeSectors = new HashSet<>();
            for (Body home : homes) {
                int sector = map.systems().get(home.system()).sector();
                assertEquals(SectorRole.PLAYER_START, map.sectors().get(sector).role());
                homeSectors.add(sector);
                assertFalse(home.isMoon());
                assertEquals(g.getHomePlanetType(), home.typeCode());
                assertEquals(g.getHomePlanetSize(), home.sizeCode());
                assertTrue(home.traits().isEmpty());
                assertTrue(home.habitable());
                assertEquals(temperate, home.orbitBand());
                assertEquals(layout.size(), home.districts().size());
                for (int i = 0; i < layout.size(); i++) {
                    HomeLayout.Entry e = layout.get(i);
                    District d = home.districts().get(i);
                    assertEquals(e.kind(), d.kindCode());
                    assertEquals(e.zones(), d.zones());
                    assertEquals(e.deposits().stream().map(x -> x.resource() + "/"
                            + (x.richness().isEmpty() ? g.getHomeRichness() : x.richness())).toList(),
                            d.sources().stream().map(s -> s.resourceCode() + "/" + s.richnessCode()).toList());
                    assertEquals(IntStream.rangeClosed(1, e.deposits().size()).boxed().toList(),
                            d.sources().stream().map(Source::slot).toList(), "los primeros cupos");
                }
                assertEquals(deposits, sources(home).stream().map(Source::resourceCode).toList());
                int star = home.system();
                assertTrue(catalog.star(map.systems().get(star).starTypeCode()).orElseThrow().hasHabitableZone(),
                        "el natal va en una estrella con franja habitable");
            }
            assertEquals(5, homeSectors.size());
        }
    }

    @Test
    void losDistritosSiguenSusReglas() {
        for (long seed : SEEDS) {
            GeneratedGalaxy map = generate(4, seed);
            for (Body b : map.bodies()) {
                assertFalse(b.orbitBand().isEmpty(), b.name() + " sin zona orbital");
                boolean hasClimate = !climates(map, b).isEmpty();
                for (District d : b.districts()) {
                    DistrictKind terrain = catalog.district(d.kindCode()).orElseThrow();
                    assertEquals(DistrictRules.slots(catalog, d.kindCode(), d.zones()), d.slots(), b.name());
                    List<Integer> places = d.sources().stream().map(Source::slot).toList();
                    assertEquals(places.stream().distinct().sorted().toList(), places, "uno por cupo, en orden");
                    assertTrue(places.stream().allMatch(p -> p >= 1 && p <= d.slots()), b.name() + " " + places);
                    d.sources().forEach(s -> assertEquals(d.kindCode(), s.kindCode()));
                    List<String> climates = d.zones().stream()
                            .filter(z -> catalog.zone(z).orElseThrow().isClimate()).toList();
                    assertEquals(hasClimate ? 1 : 0, climates.size(), b.name() + " " + d.zones());
                    assertEquals(climates, d.zones().stream().limit(climates.size()).toList(), "el clima, el primero");
                    assertTrue(d.zones().size() - climates.size() <= DistrictRules.MAX_FEATURES, d.zones().toString());
                    if (!terrain.getFixedClimate().isEmpty()) {
                        assertEquals(List.of(terrain.getFixedClimate()), climates, terrain.getName());
                    }
                    assertTrue(climates.stream().allMatch(z -> !terrain.getFixedClimate().isEmpty()
                            || catalog.zone(z).orElseThrow().isHabitable() == b.habitable()), b.name() + " " + climates);
                    if (!terrain.getFixedFeature().isEmpty()) {
                        assertTrue(d.zones().contains(terrain.getFixedFeature()), terrain.getName());
                    }
                    assertTrue(d.zones().stream().noneMatch(terrain.blockedZoneCodes()::contains),
                            terrain.getName() + " " + d.zones());
                    String fixed = DistrictRules.fixedDeposit(catalog, d.zones());
                    if (!fixed.isEmpty()) {
                        assertTrue(d.sources().stream().anyMatch(s -> s.resourceCode().equals(fixed)), b.name());
                    }
                }
            }
        }
    }

    @Test
    void losAsteroidesNoTienenGasesNiLosGaseososOxigeno() {
        Set<String> gases = catalog.extractable("FAM03").stream().map(Resource::getCode).collect(Collectors.toSet());
        assertEquals(Set.of("RES008", "RES009", "RES010", "RES011"), gases);
        int giants = 0;
        for (long seed : SEEDS) {
            for (Body b : generate(4, seed).bodies()) {
                for (District d : b.districts()) {
                    List<String> found = d.sources().stream().map(Source::resourceCode).toList();
                    if (d.kindCode().equals("TER06")) {
                        assertTrue(found.stream().noneMatch(gases::contains), b.name() + " " + found);
                    }
                    if (d.kindCode().equals("TER07")) {
                        giants++;
                        assertTrue(gases.containsAll(found) && !found.contains("RES011"), b.name() + " " + found);
                    }
                }
            }
        }
        assertTrue(giants > 0, "salen gaseosos");
    }

    @Test
    void enClimaAbrasadorNoHayYacimientosDeAgua() {
        int scorching = 0;
        for (long seed : SEEDS) {
            for (Body b : generate(4, seed).bodies()) {
                for (District d : b.districts()) {
                    if (d.zones().contains("ZON13")) {
                        scorching++;
                        assertTrue(d.sources().stream().noneMatch(s -> s.resourceCode().equals("RES000")), b.name());
                    }
                }
            }
        }
        assertTrue(scorching > 0, "salen distritos abrasadores");
        Map<String, Double> families = DistrictRules.families(catalog, "TER01", List.of("ZON13"));
        assertEquals(Set.of("FAM01", "FAM02"), families.keySet());
        assertEquals(50 / 60.0, families.get("FAM01"), 1e-9, "la parte del agua se reparte");
    }

    @Test
    void losPlanetasGrandesTienenPolosYVariosClimas() {
        int several = 0;
        for (long seed : SEEDS) {
            for (Body b : generate(4, seed).bodies()) {
                if (b.home()) {
                    continue;
                }
                List<String> climates = b.districts().stream().flatMap(d -> d.zones().stream())
                        .filter(z -> catalog.zone(z).orElseThrow().isClimate()).toList();
                DistrictRules.polarClimate(catalog, b.typeCode(), b.habitable(), b.districts().size()).ifPresent(polar ->
                        assertTrue(climates.contains(polar), b.name() + " sin polo: " + climates));
                several += new HashSet<>(climates).size() > 1 ? 1 : 0;
            }
        }
        assertTrue(several > 0, "hay planetas con varios climas");
    }

    @Test
    void unoDeCadaCuatroPlanetasEsHabitable() {
        long planets = 0;
        long habitable = 0;
        for (long seed : SEEDS) {
            List<Body> bodies = generate(6, seed).bodies().stream().filter(b -> !b.home() && !b.isMoon()).toList();
            planets += bodies.size();
            habitable += bodies.stream().filter(Body::habitable).count();
        }
        double share = (double) habitable / planets;
        assertTrue(share > 0.18 && share < 0.33, "habitables: " + share);
    }

    @Test
    void losDistritosTienenVariosYacimientosDentroDeLoQueDiceSuTerreno() {
        long several = 0;
        for (long seed : SEEDS) {
            GeneratedGalaxy map = generate(4, seed);
            for (Body b : map.bodies()) {
                for (District d : b.districts()) {
                    several += d.sources().size() > 1 ? 1 : 0;
                    if (!b.home()) {
                        assertTrue(d.sources().size() >= DistrictRules.minDeposits(
                                catalog.district(d.kindCode()).orElseThrow(), d.slots()), b.name() + " " + d);
                    }
                }
            }
        }
        assertTrue(several > 0);
    }

    @Test
    void laOrbitaDecideLaZonaYPesaEnElTipoDePlaneta() {
        long innerHot = 0;
        long innerAll = 0;
        long outerCold = 0;
        long outerAll = 0;
        for (long seed : SEEDS) {
            GeneratedGalaxy map = generate(6, seed);
            for (Body b : map.bodies()) {
                if (b.isMoon() || b.home()) {
                    continue;
                }
                int offset = catalog.orbit(b.orbitBand()).orElseThrow().getOffset();
                boolean hot = b.typeCode().equals("PLA05") || b.typeCode().equals("PLA03");
                boolean cold = b.typeCode().equals("PLA04") || b.typeCode().equals("PLA07");
                if (offset < 0) {
                    innerAll++;
                    innerHot += hot ? 1 : 0;
                } else if (offset > 0) {
                    outerAll++;
                    outerCold += cold ? 1 : 0;
                }
            }
        }
        double hotInside = (double) innerHot / innerAll;
        double coldOutside = (double) outerCold / outerAll;
        assertTrue(hotInside > 0.4, "volcánicos y desérticos dentro: " + hotInside);
        assertTrue(coldOutside > 0.4, "helados y gaseosos fuera: " + coldOutside);
    }

    @Test
    void losSectoresInicialesSonIguales() {
        for (long seed : SEEDS) {
            GeneratedGalaxy map = generate(4, seed);
            List<String> first = null;
            for (int s = 0; s < map.sectors().size(); s++) {
                if (map.sectors().get(s).role() != SectorRole.PLAYER_START) {
                    continue;
                }
                List<String> shape = startShape(map, s);
                if (first == null) {
                    first = shape;
                } else {
                    assertEquals(first, shape, "semilla " + seed);
                }
                assertEquals(map.sectors().stream().filter(x -> x.role() == SectorRole.PLAYER_START)
                        .findFirst().orElseThrow().richness(), map.sectors().get(s).richness());
            }
        }
    }

    @Test
    void lasLunasCuelganDeUnPlanetaDeSuSistema() {
        GeneratedGalaxy map = generate(6, 2026L);
        for (Body b : map.bodies()) {
            if (b.isMoon()) {
                Body parent = map.bodies().get(b.parent());
                assertFalse(parent.isMoon());
                assertEquals(parent.system(), b.system());
                assertTrue(b.name().startsWith(parent.name() + " "));
            }
            assertFalse(b.districts().isEmpty(), b.name());
        }
        assertTrue(map.width() > 0 && map.height() > 0);
        assertTrue(map.systems().stream().allMatch(s -> s.x() >= 0 && s.y() >= 0
                && s.x() <= map.width() && s.y() <= map.height()));
    }

    @Test
    void comoMuchoUnaLunaYEnPocosPlanetas() {
        long planets = 0;
        long moons = 0;
        for (long seed : SEEDS) {
            GeneratedGalaxy map = generate(6, seed);
            for (int i = 0; i < map.bodies().size(); i++) {
                int parent = i;
                long own = map.bodies().stream().filter(b -> b.parent() == parent).count();
                assertTrue(own <= 1, map.bodies().get(i).name() + " tiene " + own + " lunas");
            }
            planets += map.bodies().stream().filter(b -> !b.isMoon()).count();
            moons += map.bodies().stream().filter(Body::isMoon).count();
        }
        double ratio = (double) moons / planets;
        assertTrue(ratio > 0.04 && ratio < 0.16, "lunas por planeta: " + ratio);
    }
    @Test
    void losNombresNoSeRepitenAunqueSeAcabeLaLista() {
        GeneratedGalaxy map = generate(6, 1L);
        List<String> systemNames = map.systems().stream().map(SystemSpot::name).toList();
        assertEquals(systemNames.size(), new HashSet<>(systemNames).size());
        List<String> sectorNames = map.sectors().stream().map(s -> s.name()).toList();
        assertEquals(sectorNames.size(), new HashSet<>(sectorNames).size());
    }

    @Test
    void rechazaPlantillaDesconocidaOJugadoresFueraDeRango() {
        GalaxyTemplate g = catalog.galaxy(TEMPLATE).orElseThrow();
        assertThrows(IllegalArgumentException.class, () -> GalaxyGenerator.generate(catalog, "GAL99", 4, 1L, names));
        assertThrows(IllegalArgumentException.class, () -> generate(g.getMinPlayers() - 1, 1L));
        assertThrows(IllegalArgumentException.class, () -> generate(g.getMaxPlayers() + 1, 1L));
    }

    // ---------- Ayudas ----------

    /** Los climas que pueden salir en ese cuerpo. */
    private Set<String> climates(GeneratedGalaxy map, Body b) {
        return DistrictRules.climates(catalog, b.typeCode(), b.habitable(), b.orbitBand(),
                map.systems().get(b.system()).starTypeCode()).keySet();
    }

    /** Si algún cuerpo del sistema puede dar ese recurso: uno de sus terrenos puede traer yacimientos de su familia. */
    private boolean hostable(GeneratedGalaxy map, int system, String resource) {
        String family = catalog.extractable().stream().filter(r -> r.getCode().equals(resource)).findFirst()
                .orElseThrow().getFamily().getCode();
        return map.bodies().stream().filter(b -> b.system() == system && !b.home()
                && catalog.weight(WeightTable.PLANET_RESOURCES, b.typeCode(), resource) > 0).anyMatch(b -> climates(map, b)
                .stream().flatMap(z -> DistrictRules.terrains(catalog, b.typeCode(), z).keySet().stream())
                .anyMatch(k -> DistrictRules.carries(catalog, catalog.district(k).orElseThrow(), family)));
    }

    private static long count(GeneratedGalaxy map, SectorRole role) {
        return map.sectors().stream().filter(s -> s.role() == role).count();
    }

    private static List<Source> sources(Body b) {
        return b.districts().stream().flatMap(d -> d.sources().stream()).toList();
    }

    private static Set<String> diff(Set<String> all, Set<String> found) {
        Set<String> out = new HashSet<>(all);
        out.removeAll(found);
        return out;
    }

    /** Sistemas alcanzables desde el primero siguiendo las rutas. */
    private static int reachable(GeneratedGalaxy map) {
        List<List<Integer>> adj = new ArrayList<>();
        map.systems().forEach(s -> adj.add(new ArrayList<>()));
        for (Lane l : map.lanes()) {
            adj.get(l.a()).add(l.b());
            adj.get(l.b()).add(l.a());
        }
        Set<Integer> seen = new HashSet<>(List.of(0));
        Deque<Integer> queue = new ArrayDeque<>(List.of(0));
        while (!queue.isEmpty()) {
            for (int n : adj.get(queue.poll())) {
                if (seen.add(n)) {
                    queue.add(n);
                }
            }
        }
        return seen.size();
    }

    private static boolean crosses(GeneratedGalaxy map, Lane p, Lane q) {
        return Geometry.crosses(point(map, p.a()), point(map, p.b()), point(map, q.a()), point(map, q.b()));
    }

    private static Point point(GeneratedGalaxy map, int system) {
        SystemSpot s = map.systems().get(system);
        return new Point(s.x(), s.y());
    }

    /** Lo que hace igual a un sector inicial: sus estrellas y, por cuerpo, tipo, tamaño, distritos y fuentes. */
    private static List<String> startShape(GeneratedGalaxy map, int sector) {
        List<String> out = new ArrayList<>();
        for (int s = 0; s < map.systems().size(); s++) {
            SystemSpot sys = map.systems().get(s);
            if (sys.sector() != sector) {
                continue;
            }
            out.add("*" + sys.starTypeCode() + "/" + sys.solarEnergyPercent());
            int system = s;
            map.bodies().stream().filter(b -> b.system() == system)
                    .forEach(b -> out.add((b.isMoon() ? "  luna " : " ") + b.orbit() + " " + b.typeCode() + " "
                            + b.sizeCode() + " " + b.habitable() + " " + b.home() + " " + b.traits() + " "
                            + b.orbitBand() + " " + " "
                            + b.districts().stream().map(d -> d.kindCode() + d.zones() + d.sources())
                            .toList()));
        }
        return out;
    }
}
