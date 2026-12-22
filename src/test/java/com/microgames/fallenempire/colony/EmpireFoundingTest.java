package com.microgames.fallenempire.colony;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Field;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.Test;

import com.microgames.fallenempire.colony.view.StartViewService;
import com.microgames.fallenempire.colony.view.StartViews;
import com.microgames.fallenempire.game.engine.EmpireLog;
import com.microgames.fallenempire.game.engine.EmpireLogEntry;
import com.microgames.fallenempire.game.engine.EmpireLogRepository;
import com.microgames.fallenempire.game.entities.Game;
import com.microgames.fallenempire.game.entities.GamePlayer;
import com.microgames.fallenempire.game.entities.GameStatus;
import com.microgames.fallenempire.game.repository.GamePlayerRepository;
import com.microgames.fallenempire.game.rules.ColonyRules;
import com.microgames.fallenempire.map.DistrictSource;
import com.microgames.fallenempire.map.DistrictSourceRepository;
import com.microgames.fallenempire.map.Galaxy;
import com.microgames.fallenempire.map.GalaxyRepository;
import com.microgames.fallenempire.map.GalaxyService;
import com.microgames.fallenempire.map.GalaxyStore;
import com.microgames.fallenempire.map.Hyperlane;
import com.microgames.fallenempire.map.HyperlaneRepository;
import com.microgames.fallenempire.map.Planet;
import com.microgames.fallenempire.map.PlanetDistrict;
import com.microgames.fallenempire.map.PlanetDistrictRepository;
import com.microgames.fallenempire.map.PlanetRepository;
import com.microgames.fallenempire.map.PlanetTrait;
import com.microgames.fallenempire.map.PlanetTraitRepository;
import com.microgames.fallenempire.map.Sector;
import com.microgames.fallenempire.map.SectorRepository;
import com.microgames.fallenempire.map.StarSystem;
import com.microgames.fallenempire.map.StarSystemRepository;
import com.microgames.fallenempire.map.catalog.SectorRole;
import com.microgames.fallenempire.map.catalog.seed.PlaceCatalogFixture;
import com.microgames.fallenempire.map.generation.GalaxyGenerator;
import com.microgames.fallenempire.testsupport.MemoryTable;

/** Nacimiento de los imperios: elegir sector inicial, repartir los que falten y empezar por cupo. */
class EmpireFoundingTest {

    private static final long GAME_ID = 5L;
    private static final int SEATS = 3;
    private static final Instant NOW = Instant.parse("2026-12-22T10:00:00Z");

    private final MemoryTable<GamePlayer> players = new MemoryTable<>("fe_game_player", 1);
    private final MemoryTable<Galaxy> galaxies = new MemoryTable<>("fe_galaxy", 1);
    private final MemoryTable<Sector> sectors = new MemoryTable<>("fe_sector", 1);
    private final MemoryTable<StarSystem> systems = new MemoryTable<>("fe_star_system", 1);
    private final MemoryTable<Planet> planets = new MemoryTable<>("fe_planet", 1);
    private final MemoryTable<Empire> empires = new MemoryTable<>("fe_empire", 1);
    private final MemoryTable<Colony> colonies = new MemoryTable<>("fe_colony", 1);
    private final MemoryTable<EmpireLogEntry> logs = new MemoryTable<>("fe_empire_log", 1);

    private final Game game = new Game();
    private final EmpireFounding founding;

    EmpireFoundingTest() throws Exception {
        Field id = Game.class.getDeclaredField("id");
        id.setAccessible(true);
        id.set(game, GAME_ID);
        game.setColony(ColonyRules.standard("GAL01"));
        game.setMaxPlayers(SEATS);
        game.setClockRealAt(NOW);
        new GalaxyStore(new GalaxyStore.Repos(galaxies.repository(GalaxyRepository.class),
                sectors.repository(SectorRepository.class), systems.repository(StarSystemRepository.class),
                new MemoryTable<Hyperlane>("fe_hyperlane", 1).repository(HyperlaneRepository.class),
                planets.repository(PlanetRepository.class),
                new MemoryTable<PlanetDistrict>("fe_planet_district", 1).repository(PlanetDistrictRepository.class),
                new MemoryTable<DistrictSource>("fe_district_source", 1).repository(DistrictSourceRepository.class),
                new MemoryTable<PlanetTrait>("fe_planet_trait", 1).repository(PlanetTraitRepository.class)))
                .save(game, GalaxyGenerator.generate(PlaceCatalogFixture.seeded().catalog(), "GAL01", SEATS, 7L,
                        GalaxyService.NAMES));
        founding = new EmpireFounding(players.repository(GamePlayerRepository.class),
                galaxies.repository(GalaxyRepository.class), sectors.repository(SectorRepository.class),
                planets.repository(PlanetRepository.class), empires.repository(EmpireRepository.class),
                colonies.repository(ColonyRepository.class), new EmpireLog(logs.repository(EmpireLogRepository.class),
                players.repository(GamePlayerRepository.class)), List.of());
    }

    private GamePlayer join(long userId) {
        GamePlayer p = new GamePlayer();
        p.setGame(game);
        p.setUserId(userId);
        return players.repository(GamePlayerRepository.class).save(p);
    }

    private List<Sector> starts() {
        return founding.startSectors(game);
    }

    @Test
    void choosingAStartSectorFoundsTheEmpireAndItsHomeColony() {
        GamePlayer p = join(100);
        Sector sector = starts().get(1);
        assertEquals(List.of(), founding.choose(game, p, sector.getId(), NOW));

        Empire e = empires.rows().get(0);
        assertSame(p, e.getPlayer());
        assertSame(sector, e.getHomeSector());
        assertTrue(e.getHomePlanet().isHome());
        assertSame(sector, e.getHomePlanet().getSystem().getSector());
        assertEquals(ColonyRules.STANDARD_STARTING_CREDITS, e.getCredits());
        assertEquals(0, e.getPoints());
        assertEquals(0, e.getProtectedUntilGameSeconds(), "antes de empezar no hay novatos: cubre la paz");

        Colony c = colonies.rows().get(0);
        assertSame(e.getHomePlanet(), c.getPlanet());
        assertSame(p, c.getOwner());
        assertEquals(e.getHomePlanet().getName(), c.getName());
        assertEquals(1, logs.rows().size(), "el registro cuenta el nacimiento");
        assertSame(p, logs.rows().get(0).getPlayer());
    }

    @Test
    void onlyFreeStartSectorsAndOnlyOnce() {
        GamePlayer a = join(100);
        GamePlayer b = join(101);
        Sector first = starts().get(0);
        long neutral = sectors.rows().stream().filter(s -> s.getRole() != SectorRole.PLAYER_START).findFirst()
                .orElseThrow().getId();
        assertEquals(List.of("Ese sector no es inicial."), founding.choose(game, a, neutral, NOW));
        assertEquals(List.of(), founding.choose(game, a, first.getId(), NOW));
        assertEquals(List.of("Ya tienes sector inicial."), founding.choose(game, a, starts().get(1).getId(), NOW));
        assertEquals(List.of("Ese sector ya lo ha elegido otro jugador."), founding.choose(game, b, first.getId(), NOW));
        assertEquals(1, empires.rows().size());
        assertEquals(1, colonies.rows().size());
    }

    @Test
    void atTheStartPlayersWithoutSectorGetAFreeOne() {
        GamePlayer a = join(100);
        join(101);
        join(102);
        founding.choose(game, a, starts().get(2).getId(), NOW);

        assertEquals(2, founding.assignRemaining(game, NOW));
        assertEquals(SEATS, empires.rows().size());
        Set<Long> homes = new HashSet<>();
        empires.rows().forEach(e -> homes.add(e.getHomeSector().getId()));
        assertEquals(SEATS, homes.size(), "cada imperio en su sector");
        assertEquals(0, founding.assignRemaining(game, NOW), "nada que repartir dos veces");
    }

    @Test
    void theGameStartsWhenEverySeatHasAnEmpire() {
        EmpireService service = new EmpireService(null, null, empires.repository(EmpireRepository.class), founding);
        for (int i = 0; i < SEATS; i++) {
            founding.choose(game, join(100 + i), starts().get(i).getId(), NOW);
            service.startIfFull(game, NOW);
            assertEquals(i < SEATS - 1 ? GameStatus.LOBBY : GameStatus.RUNNING, game.getStatus());
        }
    }

    @Test
    void theMapShowsTheFreeStartSectorsUntilChoosing() {
        GamePlayer a = join(100);
        GamePlayer b = join(101);
        StartViewService view = new StartViewService(null, null, null, founding);
        StartViews.StartChoice before = view.choice(game, Optional.empty());
        assertTrue(before.mustChoose());
        assertEquals(SEATS, before.options().size());
        assertTrue(before.options().stream().allMatch(StartViews.StartOption::free));

        founding.choose(game, a, starts().get(0).getId(), NOW);
        Empire mine = empires.rows().get(0);
        StartViews.StartChoice after = view.choice(game, Optional.of(mine));
        assertFalse(after.mustChoose());
        assertEquals(starts().get(0).getName(), after.homeSector());
        assertEquals(mine.getHomePlanet().getSystem().getId(), after.homeSystemId());
        assertEquals(1, view.choice(game, Optional.empty()).options().stream().filter(o -> !o.free()).count());
        assertTrue(empires.repository(EmpireRepository.class).findByPlayerId(b.getId()).isEmpty());
    }

    @Test
    void choosingNeedsAMapAPlayerAndAGameNotFinished() {
        assertEquals(List.of(), EmpireService.chooseProblems(game, Optional.of(new GamePlayer())));
        assertEquals(List.of("No participas en esa partida."), EmpireService.chooseProblems(game, Optional.empty()));
        Game battle = new Game();
        battle.setColony(ColonyRules.none());
        assertEquals(List.of("Esta partida no tiene mapa."),
                EmpireService.chooseProblems(battle, Optional.of(new GamePlayer())));
    }
}