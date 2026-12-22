package com.microgames.fallenempire.map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.microgames.fallenempire.game.entities.Game;
import com.microgames.fallenempire.map.catalog.seed.PlaceCatalogFixture;
import com.microgames.fallenempire.map.generation.GalaxyGenerator;
import com.microgames.fallenempire.map.generation.GeneratedGalaxy;
import com.microgames.fallenempire.testsupport.MemoryTable;

/** El mapa generado se guarda entero y con sus relaciones: galaxia, sectores, sistemas, rutas, planetas y lunas. */
class GalaxyStoreTest {

    private final MemoryTable<Galaxy> galaxies = new MemoryTable<>("fe_galaxy", 1);
    private final MemoryTable<Sector> sectors = new MemoryTable<>("fe_sector", 1);
    private final MemoryTable<StarSystem> systems = new MemoryTable<>("fe_star_system", 1);
    private final MemoryTable<Hyperlane> lanes = new MemoryTable<>("fe_hyperlane", 1);
    private final MemoryTable<Planet> planets = new MemoryTable<>("fe_planet", 1);
    private final MemoryTable<PlanetDistrict> districts = new MemoryTable<>("fe_planet_district", 1);
    private final MemoryTable<DistrictSource> sources = new MemoryTable<>("fe_district_source", 1);
    private final MemoryTable<PlanetTrait> traits = new MemoryTable<>("fe_planet_trait", 1);

    private final GalaxyStore store = new GalaxyStore(new GalaxyStore.Repos(
            galaxies.repository(GalaxyRepository.class), sectors.repository(SectorRepository.class),
            systems.repository(StarSystemRepository.class), lanes.repository(HyperlaneRepository.class),
            planets.repository(PlanetRepository.class), districts.repository(PlanetDistrictRepository.class),
            sources.repository(DistrictSourceRepository.class), traits.repository(PlanetTraitRepository.class)));

    private final GeneratedGalaxy map = GalaxyGenerator.generate(PlaceCatalogFixture.seeded().catalog(), "GAL01", 4,
            77L, GalaxyService.NAMES);

    @Test
    void guardaTodoElMapa() {
        Game game = new Game();
        Galaxy g = store.save(game, map);
        assertSame(game, g.getGame());
        assertEquals(77L, g.getSeed());
        assertEquals("GAL01", g.getTemplateCode());
        assertEquals(map.width(), g.getWidth());
        assertEquals(List.of(g), galaxies.rows());
        assertEquals(map.sectors().size(), sectors.rows().size());
        assertEquals(map.systems().size(), systems.rows().size());
        assertEquals(map.lanes().size(), lanes.rows().size());
        assertEquals(map.bodies().size(), planets.rows().size());
        assertEquals(map.bodies().stream().mapToLong(b -> b.districts().size()).sum(), districts.rows().size());
        assertEquals(map.bodies().stream().flatMap(b -> b.districts().stream()).mapToLong(d -> d.sources().size()).sum(),
                sources.rows().size());
        assertEquals(map.bodies().stream().mapToLong(b -> b.traits().size()).sum(), traits.rows().size());
    }

    @Test
    void conservaLasRelacionesYLosValores() {
        Galaxy g = store.save(new Game(), map);
        for (Sector s : sectors.rows()) {
            assertSame(g, s.getGalaxy());
            assertNotNull(s.getId());
        }
        var firstSector = map.sectors().get(0);
        assertEquals(firstSector.richness(), sectors.rows().get(0).richnessByFamily());
        assertEquals(firstSector.zone(), sectors.rows().get(0).getZone());
        for (int i = 0; i < map.systems().size(); i++) {
            assertSame(sectors.rows().get(map.systems().get(i).sector()), systems.rows().get(i).getSector());
            assertEquals(map.systems().get(i).solarEnergyPercent(), systems.rows().get(i).getSolarEnergyPercent());
        }
        Planet home = planets.rows().stream().filter(Planet::isHome).findFirst().orElseThrow();
        assertNull(home.getParent());
        assertTrue(home.getDistrictCount() > 0);
        long moons = planets.rows().stream().filter(Planet::isMoon).count();
        assertEquals(map.bodies().stream().filter(b -> b.isMoon()).count(), moons);
        for (Planet p : planets.rows()) {
            if (p.isMoon()) {
                assertSame(p.getSystem(), p.getParent().getSystem());
                assertTrue(p.getName().startsWith(p.getParent().getName() + " "));
            }
        }
        for (DistrictSource s : sources.rows()) {
            assertTrue(s.getDistrict().kindCodes().contains(s.getKindCode()), "la fuente es de un tipo del distrito");
        }
    }
}