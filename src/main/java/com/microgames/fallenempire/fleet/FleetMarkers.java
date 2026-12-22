package com.microgames.fallenempire.fleet;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.microgames.fallenempire.fleet.rules.TravelRules;
import com.microgames.fallenempire.game.entities.Game;
import com.microgames.fallenempire.game.entities.GamePlayer;
import com.microgames.fallenempire.game.repository.GamePlayerRepository;
import com.microgames.fallenempire.game.repository.GameRepository;
import com.microgames.fallenempire.map.MapFleets;

/** Las flotas de una partida para la pantalla del mapa, con lo recorrido del tramo en curso. */
@Component
public class FleetMarkers implements MapFleets {

    private final GameRepository games;
    private final GamePlayerRepository players;
    private final MapFleetRepository fleets;
    private final MapFleetShipRepository ships;

    public FleetMarkers(GameRepository games, GamePlayerRepository players, MapFleetRepository fleets,
                        MapFleetShipRepository ships) {
        this.games = games;
        this.players = players;
        this.fleets = fleets;
        this.ships = ships;
    }

    @Override
    @Transactional(readOnly = true)
    public List<Marker> markers(long gameId, long userId) {
        Optional<Game> game = games.findById(gameId);
        if (game.isEmpty()) {
            return List.of();
        }
        long now = game.get().currentGameSeconds(Instant.now());
        long me = players.findByGameIdAndUserId(gameId, userId).map(GamePlayer::getId).orElse(-1L);
        List<Marker> out = new ArrayList<>();
        for (MapFleet f : fleets.findByGameIdOrderById(gameId)) {
            int count = ships.findByFleetIdOrderByClassCode(f.getId()).stream().mapToInt(MapFleetShip::getCount).sum();
            boolean own = f.getOwner().getId() == me;
            String label = own ? f.getName() + " (" + count + ")" : "Flota ajena (" + count + ")";
            out.add(new Marker(f.getSystem().getId(), f.moving() ? f.getNextSystem().getId() : 0,
                    f.moving() ? TravelRules.progress(f.getLegStartAtGameSeconds(), f.getLegEndAtGameSeconds(), now)
                            : 0, own, label));
        }
        return out;
    }
}