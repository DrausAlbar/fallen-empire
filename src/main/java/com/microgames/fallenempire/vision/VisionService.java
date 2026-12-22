package com.microgames.fallenempire.vision;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.microgames.fallenempire.colony.ColonyRepository;
import com.microgames.fallenempire.diplomacy.Diplomacy;
import com.microgames.fallenempire.diplomacy.rules.Relations;
import com.microgames.fallenempire.fleet.MapFleetRepository;
import com.microgames.fallenempire.colony.SystemBaseRepository;
import com.microgames.fallenempire.game.entities.GamePlayer;
import com.microgames.fallenempire.game.repository.GamePlayerRepository;
import com.microgames.fallenempire.map.MapSight;
import com.microgames.fallenempire.vision.rules.SystemSight;

/**
 * Qué sistemas ve cada jugador (docs/plan-colonias.md 2.4): los de sus colonias (también las de las lunas) y sus bases
 * estelares, y donde están sus flotas (si viajan, el último sistema que dejaron).
 */
@Service
public class VisionService implements MapSight {

    private final GamePlayerRepository players;
    private final ColonyRepository colonies;
    private final SystemBaseRepository bases;
    private final MapFleetRepository fleets;
    private final Diplomacy diplomacy;

    /** Sin diplomacia: nadie comparte visión. */
    public VisionService(GamePlayerRepository players, ColonyRepository colonies, SystemBaseRepository bases,
                         MapFleetRepository fleets) {
        this(players, colonies, bases, fleets, (game, now) -> Relations.none());
    }

    @Autowired
    public VisionService(GamePlayerRepository players, ColonyRepository colonies, SystemBaseRepository bases,
                         MapFleetRepository fleets, Diplomacy diplomacy) {
        this.diplomacy = diplomacy;
        this.fleets = fleets;
        this.players = players;
        this.colonies = colonies;
        this.bases = bases;
    }

    @Override
    @Transactional(readOnly = true)
    public Set<Long> visibleSystems(long gameId, long userId) {
        Optional<GamePlayer> player = players.findByGameIdAndUserId(gameId, userId);
        if (player.isEmpty()) {
            return Set.of();
        }
        long id = player.get().getId();
        Set<Long> out = new TreeSet<>(own(id));
        // Aliados e intercambio de visión (paso 11): se ve también lo que ven ellos.
        long now = player.get().getGame().currentGameSeconds(Instant.now());
        Relations relations = diplomacy.relations(gameId, now);
        for (GamePlayer other : players.findByGameIdOrderById(gameId)) {
            if (relations.sharesVision(id, other.getId())) {
                out.addAll(own(other.getId()));
            }
        }
        return out;
    }

    /** Lo que ve un jugador por sí mismo. */
    private Set<Long> own(long id) {
        List<Long> colonySystems = colonies.findByOwnerIdOrderById(id).stream()
                .map(c -> c.getPlanet().getSystem().getId()).toList();
        List<Long> baseSystems = bases.findByOwnerIdOrderById(id).stream()
                .map(b -> b.getSystem().getId()).toList();
        List<Long> fleetSystems = fleets.findByOwnerIdOrderById(id).stream().map(f -> f.getSystem().getId()).toList();
        return SystemSight.visible(colonySystems, baseSystems, fleetSystems);
    }
}