package com.microgames.fallenempire.map.generation;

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
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;

import com.microgames.fallenempire.economy.catalog.Resource;
import com.microgames.fallenempire.map.catalog.GalaxyTemplate;
import com.microgames.fallenempire.map.catalog.PlaceCatalog;
import com.microgames.fallenempire.map.catalog.SectorRole;
import com.microgames.fallenempire.map.catalog.seed.PlaceCatalogFixture;
import com.microgames.fallenempire.map.generation.GeneratedGalaxy.Body;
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
    void cadaSistemaTieneTodosLosRecursosExtraibles() {
        Set<String> all = catalog.extractable().stream().map(Resource::getCode).collect(Collectors.toSet());
        assertFalse(all.isEmpty());
        for (long seed : SEEDS) {
            GeneratedGalaxy map = generate(4, seed);
            for (int s = 0; s < map.systems().size(); s++) {
                int system = s;
                Set<String> found = map.bodies().stream().filter(b -> b.system() == system)
                        .flatMap(b -> sources(b).stream()).map(Source::resourceCode).collect(Collectors.toSet());
                assertTrue(found.containsAll(all), "semilla " + seed + ", " + map.systems().get(s).name()
                        + " no tiene " + diff(all, found));
            }
        }
    }

    @Test
    void cadaInicioTieneUnPlanetaNatalConTodo() {
        GalaxyTemplate g = catalog.galaxy(TEMPLATE).orElseThrow();
        Set<String> all = catalog.extractable().stream().map(Resource::getCode).collect(Collectors.toSet());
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
                List<String> resources = sources(home).stream().map(Source::resourceCode).toList();
                assertEquals(all, new HashSet<>(resources));
                assertEquals(all.size(), resources.size(), "una fuente de cada recurso");
                assertTrue(sources(home).stream().allMatch(src -> src.richnessCode().equals(g.getHomeRichness())));
            }
            assertEquals(5, homeSectors.size());
        }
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
                            + b.sizeCode() + " " + b.habitabilityPercent() + " " + b.home() + " " + b.traits() + " "
                            + b.districts().stream().map(d -> d.kinds() + "" + d.sources()).toList()));
        }
        return out;
    }
}
