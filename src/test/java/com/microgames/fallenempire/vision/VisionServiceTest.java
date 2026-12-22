package com.microgames.fallenempire.vision;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.lang.reflect.Field;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;

import com.microgames.fallenempire.colony.Colony;
import com.microgames.fallenempire.colony.ColonyRepository;
import com.microgames.fallenempire.colony.SystemBase;
import com.microgames.fallenempire.colony.SystemBaseRepository;
import com.microgames.fallenempire.game.entities.Game;
import com.microgames.fallenempire.game.entities.GamePlayer;
import com.microgames.fallenempire.game.repository.GamePlayerRepository;
import com.microgames.fallenempire.map.Planet;
import com.microgames.fallenempire.map.StarSystem;
import com.microgames.fallenempire.testsupport.MemoryTable;
import com.microgames.fallenempire.vision.rules.SystemSight;

/** Visión básica: los sistemas de las colonias y las bases propias, nada de los demás. */
class VisionServiceTest {

    private static final long GAME_ID = 5L;

    private final MemoryTable<GamePlayer> players = new MemoryTable<>("fe_game_player", 1);
    private final MemoryTable<Colony> colonies = new MemoryTable<>("fe_colony", 1);
    private final MemoryTable<SystemBase> bases = new MemoryTable<>("fe_system_base", 1);
    private final Game game = new Game();
    private final VisionService vision = new VisionService(players.repository(GamePlayerRepository.class),
            colonies.repository(ColonyRepository.class), bases.repository(SystemBaseRepository.class),
            new com.microgames.fallenempire.testsupport.MemoryTable<com.microgames.fallenempire.fleet.MapFleet>(
                    "fe_map_fleet", 1).repository(com.microgames.fallenempire.fleet.MapFleetRepository.class));

    VisionServiceTest() throws Exception {
        set(game, "id", GAME_ID);
    }

    private static void set(Object o, String field, Object value) throws Exception {
        Field f = o.getClass().getDeclaredField(field);
        f.setAccessible(true);
        f.set(o, value);
    }

    private GamePlayer player(long userId) {
        GamePlayer p = new GamePlayer();
        p.setGame(game);
        p.setUserId(userId);
        return players.repository(GamePlayerRepository.class).save(p);
    }

    private static StarSystem system(long id) throws Exception {
        StarSystem s = newInstance(StarSystem.class);
        set(s, "id", id);
        return s;
    }

    private static Planet planet(StarSystem s) throws Exception {
        Planet p = newInstance(Planet.class);
        set(p, "system", s);
        return p;
    }

    private static <T> T newInstance(Class<T> c) throws Exception {
        var k = c.getDeclaredConstructor();
        k.setAccessible(true);
        return k.newInstance();
    }

    @Test
    void seesTheSystemsOfItsColoniesAndBasesOnly() throws Exception {
        GamePlayer me = player(100);
        GamePlayer other = player(200);
        colonies.repository(ColonyRepository.class).save(new Colony(game, me, planet(system(3)), null, "A", 0));
        colonies.repository(ColonyRepository.class).save(new Colony(game, me, planet(system(3)), null, "B", 0));
        colonies.repository(ColonyRepository.class).save(new Colony(game, other, planet(system(8)), null, "C", 0));
        SystemBase base = newInstance(SystemBase.class);
        set(base, "system", system(5));
        set(base, "owner", me);
        bases.repository(SystemBaseRepository.class).save(base);

        assertEquals(Set.of(3L, 5L), vision.visibleSystems(GAME_ID, 100));
        assertEquals(Set.of(8L), vision.visibleSystems(GAME_ID, 200));
        assertEquals(Set.of(), vision.visibleSystems(GAME_ID, 300), "quien no juega no ve nada");
    }

    @Test
    void theUnionIsOrderedAndWithoutRepeats() {
        assertEquals(List.of(1L, 4L, 9L), List.copyOf(SystemSight.visible(List.of(9L, 4L), List.of(4L, 1L))));
    }
}