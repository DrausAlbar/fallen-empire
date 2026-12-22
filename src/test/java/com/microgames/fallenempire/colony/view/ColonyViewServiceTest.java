package com.microgames.fallenempire.colony.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;

import com.microgames.fallenempire.colony.Colony;
import com.microgames.fallenempire.colony.ColonyBuildingRepository;
import com.microgames.fallenempire.colony.ColonyConstructionRepository;
import com.microgames.fallenempire.colony.ColonyFixture;
import com.microgames.fallenempire.colony.ColonyRepository;
import com.microgames.fallenempire.colony.EmpireRepository;
import com.microgames.fallenempire.colony.catalog.ConstructionType;
import com.microgames.fallenempire.colony.catalog.ConstructionTypeRepository;
import com.microgames.fallenempire.colony.rules.BuildRules;
import com.microgames.fallenempire.colony.rules.ColonyLayout;
import com.microgames.fallenempire.economy.catalog.ResourceFamilyRepository;
import com.microgames.fallenempire.economy.catalog.ResourceRepository;
import com.microgames.fallenempire.game.entities.Game;
import com.microgames.fallenempire.game.repository.GamePlayerRepository;
import com.microgames.fallenempire.game.repository.GameRepository;
import com.microgames.fallenempire.game.rules.ColonyRules;
import com.microgames.fallenempire.map.DistrictSourceRepository;
import com.microgames.fallenempire.map.catalog.DistrictKindRepository;
import com.microgames.fallenempire.map.catalog.GalaxyTemplateRepository;
import com.microgames.fallenempire.map.catalog.PlaceCatalogLoader;
import com.microgames.fallenempire.map.catalog.PlaceWeightRepository;
import com.microgames.fallenempire.map.catalog.PlanetSizeRepository;
import com.microgames.fallenempire.map.catalog.PlanetTypeRepository;
import com.microgames.fallenempire.map.catalog.RichnessLevelRepository;
import com.microgames.fallenempire.map.catalog.SectorTypeRepository;
import com.microgames.fallenempire.map.catalog.StarTypeRepository;
import com.microgames.fallenempire.map.catalog.TraitTypeRepository;
import com.microgames.fallenempire.testsupport.MemoryTable;

/** Pantalla de colonia y resumen del imperio: solo para el dueño, con sus ranuras, opciones y cola. */
class ColonyViewServiceTest {

    private static final String HEMATITE = "RES002";
    private static final String MINE = "CON07";

    private final ColonyFixture f = new ColonyFixture(2);
    private final Colony home = f.homeColony(100);
    private final ColonyViewService views = service();

    private ColonyViewService service() {
        MemoryTable<Game> games = new MemoryTable<>("fe_game", 1);
        games.repository(GameRepository.class).save(f.game);
        var c = f.catalog;
        PlaceCatalogLoader loader = new PlaceCatalogLoader(c.galaxies.repository(GalaxyTemplateRepository.class),
                c.sectors.repository(SectorTypeRepository.class), c.stars.repository(StarTypeRepository.class),
                c.planets.repository(PlanetTypeRepository.class), c.sizes.repository(PlanetSizeRepository.class),
                c.districts.repository(DistrictKindRepository.class), c.traits.repository(TraitTypeRepository.class),
                c.richness.repository(RichnessLevelRepository.class),
                c.economy.families.repository(ResourceFamilyRepository.class),
                c.economy.resources.repository(ResourceRepository.class),
                c.weights.repository(PlaceWeightRepository.class));
        return new ColonyViewService(games.repository(GameRepository.class),
                f.players.repository(GamePlayerRepository.class), f.empires.repository(EmpireRepository.class),
                f.colonies.repository(ColonyRepository.class), f.buildings.repository(ColonyBuildingRepository.class),
                f.constructions.repository(ColonyConstructionRepository.class),
                f.types.repository(ConstructionTypeRepository.class), f.sites, f.warehouse,
                f.sources.repository(DistrictSourceRepository.class),
                c.economy.resources.repository(ResourceRepository.class), loader, f.economy);
    }

    @Test
    void theEmpireListsItsColoniesAndOnlyForItsOwner() {
        var page = views.empire(ColonyFixture.GAME_ID, 100).orElseThrow();
        assertEquals(ColonyRules.STANDARD_STARTING_CREDITS, page.head().credits());
        assertEquals(1, page.colonies().size());
        assertEquals(home.getId(), page.colonies().get(0).id());
        assertTrue(views.empire(ColonyFixture.GAME_ID, 999).isEmpty());
        assertTrue(views.colony(ColonyFixture.GAME_ID, 999, home.getId()).isEmpty());
    }

    @Test
    void theColonyShowsItsOrbitalFirstAndWhatEachSlotAllows() {
        var page = views.colony(ColonyFixture.GAME_ID, 100, home.getId()).orElseThrow();
        var orbital = page.sites().get(0);
        assertEquals(ColonyLayout.ORBITAL_POSITION, orbital.position());
        assertEquals(ColonyLayout.ORBITAL_SLOTS, orbital.slots().size());
        assertTrue(orbital.slots().get(0).options().stream().noneMatch(o -> o.code().equals(MINE)));
        int ore = f.positionWithSource(home, HEMATITE);
        var district = page.sites().stream().filter(s -> s.position() == ore).findFirst().orElseThrow();
        assertTrue(district.sourceStars() > 0);
        assertTrue(district.slots().get(0).options().stream().anyMatch(o -> o.code().equals(MINE)));
        assertEquals(1 + f.districts.rows().stream().filter(d -> d.getPlanet() == home.getPlanet()).count(),
                page.sites().size());
    }

    @Test
    void anOrderAppearsInItsSlotAndInTheQueue() {
        int ore = f.positionWithSource(home, HEMATITE);
        assertEquals(List.of(), f.orders.order(f.game, home.getOwner(), home, ore, 1, MINE, 0));
        var page = views.colony(ColonyFixture.GAME_ID, 100, home.getId()).orElseThrow();
        var slot = page.sites().stream().filter(s -> s.position() == ore).findFirst().orElseThrow().slots().get(0);
        assertTrue(slot.options().isEmpty());
        assertTrue(slot.queued().startsWith("Mina"));
        assertEquals(1, page.queue().size());
        assertTrue(page.queue().get(0).running());
        assertEquals(ColonyViewService.where(ore, 1), page.queue().get(0).where());
    }

    @Test
    void anOccupiedSlotOnlyOffersToUpgradeItsBuilding() {
        ConstructionType mine = f.types.rows().stream().filter(t -> t.getCode().equals(MINE)).findFirst()
                .orElseThrow();
        Map<String, ConstructionType> byCode = new LinkedHashMap<>();
        f.types.rows().forEach(t -> byCode.put(t.getCode(), t));
        var site = new BuildRules.Site(3, Set.of("DIS03"), mine.getProductionBuilding());
        var options = ColonyViewService.options(byCode, site, new BuildRules.Occupant(MINE, 1));
        assertEquals(1, options.size());
        assertTrue(options.get(0).label().startsWith("Subir a nivel 2"));
        assertTrue(ColonyViewService.options(byCode, site, new BuildRules.Occupant(MINE, mine.getMaxLevel()))
                .isEmpty());
    }
}
