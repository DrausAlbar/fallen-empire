package com.microgames.fallenempire.colony;

import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import org.springframework.stereotype.Component;

import com.microgames.fallenempire.colony.rules.StartSectors;
import com.microgames.fallenempire.game.engine.EmpireLog;
import com.microgames.fallenempire.game.engine.LogKind;
import com.microgames.fallenempire.game.entities.Game;
import com.microgames.fallenempire.game.entities.GamePlayer;
import com.microgames.fallenempire.game.rules.ImperialCalendar;
import com.microgames.fallenempire.game.repository.GamePlayerRepository;
import com.microgames.fallenempire.map.Galaxy;
import com.microgames.fallenempire.map.GalaxyRepository;
import com.microgames.fallenempire.map.Planet;
import com.microgames.fallenempire.map.PlanetRepository;
import com.microgames.fallenempire.map.Sector;
import com.microgames.fallenempire.map.SectorRepository;
import com.microgames.fallenempire.map.catalog.SectorRole;

/**
 * Nacimiento de los imperios (docs/plan-colonias.md 2.2 y 2.3): con la partida ya bloqueada por quien llama, crea el
 * imperio del jugador en su sector inicial y su primera colonia en el planeta natal. La flota inicial llega con las
 * flotas del mapa (paso 5.3).
 */
@Component
public class EmpireFounding {

    private final GamePlayerRepository players;
    private final GalaxyRepository galaxies;
    private final SectorRepository sectors;
    private final PlanetRepository planets;
    private final EmpireRepository empires;
    private final ColonyRepository colonies;
    private final EmpireLog log;
    private final List<EmpireFoundedListener> listeners;

    public EmpireFounding(GamePlayerRepository players, GalaxyRepository galaxies, SectorRepository sectors,
                          PlanetRepository planets, EmpireRepository empires, ColonyRepository colonies,
                          EmpireLog log, List<EmpireFoundedListener> listeners) {
        this.log = log;
        this.listeners = List.copyOf(listeners);
        this.players = players;
        this.galaxies = galaxies;
        this.sectors = sectors;
        this.planets = planets;
        this.empires = empires;
        this.colonies = colonies;
    }

    /** El jugador elige su sector inicial. Devuelve los errores (vacío = hecho). */
    public List<String> choose(Game game, GamePlayer player, long sectorId, Instant now) {
        if (empires.findByPlayerId(player.getId()).isPresent()) {
            return List.of("Ya tienes sector inicial.");
        }
        List<Sector> starts = startSectors(game);
        String problem = StartSectors.problem(sectorId, sectorIds(starts), taken(game));
        if (problem != null) {
            return List.of(problem);
        }
        Sector sector = starts.stream().filter(s -> s.getId() == sectorId).findFirst().orElseThrow();
        return found(game, player, sector, now).isPresent() ? List.of()
                : List.of("El sector no tiene planeta natal.");
    }

    /** Al empezar la partida: sector para cada jugador que no lo eligió. Devuelve cuántos imperios ha creado. */
    public int assignRemaining(Game game, Instant now) {
        Set<Long> withEmpire = new HashSet<>();
        empires.findByGameIdOrderById(game.getId()).forEach(e -> withEmpire.add(e.getPlayer().getId()));
        List<GamePlayer> without = players.findByGameIdOrderById(game.getId()).stream()
                .filter(p -> !withEmpire.contains(p.getId())).toList();
        List<Sector> starts = startSectors(game);
        Map<Long, Long> plan = StartSectors.assign(without.stream().map(GamePlayer::getId).toList(),
                sectorIds(starts), taken(game));
        int created = 0;
        for (GamePlayer p : without) {
            Long sectorId = plan.get(p.getId());
            Optional<Sector> sector = starts.stream().filter(s -> s.getId().equals(sectorId)).findFirst();
            if (sector.isPresent() && found(game, p, sector.get(), now).isPresent()) {
                created++;
            }
        }
        return created;
    }

    /** Los sectores iniciales de la partida, por id. */
    public List<Sector> startSectors(Game game) {
        Optional<Galaxy> g = galaxies.findByGameId(game.getId());
        if (g.isEmpty()) {
            return List.of();
        }
        return sectors.findByGalaxyIdOrderById(g.get().getId()).stream()
                .filter(s -> s.getRole() == SectorRole.PLAYER_START).toList();
    }

    /** Sectores iniciales ya elegidos. */
    public Set<Long> taken(Game game) {
        Set<Long> out = new HashSet<>();
        empires.findByGameIdOrderById(game.getId()).forEach(e -> out.add(e.getHomeSector().getId()));
        return out;
    }

    private Optional<Empire> found(Game game, GamePlayer player, Sector sector, Instant now) {
        Optional<Planet> home = planets.findBySystemSectorIdOrderById(sector.getId()).stream()
                .filter(Planet::isHome).findFirst();
        if (home.isEmpty()) {
            return Optional.empty();
        }
        long at = game.currentGameSeconds(now);
        Empire empire = empires.save(new Empire(game, player, sector, home.get(),
                game.getColony().getStartingCredits(), at));
        if (at > 0) {
            // Nace con la partida empezada: protección de novato (la protección de la partida decide si vale).
            empire.setProtectedUntilGameSeconds(at + game.getColony().getNewcomerCycles() * ImperialCalendar.CYCLE_SECONDS);
        }
        colonies.save(new Colony(game, player, home.get(), null, home.get().getName(), at));
        log.add(game, player, at, LogKind.REPORT, "Nace tu Dominio", "Tu Dominio empieza en el sector "
                + sector.getName() + ". El planeta natal, " + home.get().getName() + ", es tu primera colonia.");
        listeners.forEach(l -> l.founded(game, empire, at));
        return Optional.of(empire);
    }

    private static List<Long> sectorIds(List<Sector> items) {
        return items.stream().map(Sector::getId).toList();
    }
}