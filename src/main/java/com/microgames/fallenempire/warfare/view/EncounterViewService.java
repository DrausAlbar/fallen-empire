package com.microgames.fallenempire.warfare.view;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.microgames.fallenempire.fleet.MapFleet;
import com.microgames.fallenempire.fleet.MapFleetRepository;
import com.microgames.fallenempire.game.entities.Game;
import com.microgames.fallenempire.game.entities.GamePlayer;
import com.microgames.fallenempire.game.repository.GamePlayerRepository;
import com.microgames.fallenempire.game.repository.GameRepository;
import com.microgames.fallenempire.game.rules.ImperialCalendar;
import com.microgames.fallenempire.warfare.Encounter;
import com.microgames.fallenempire.warfare.EncounterRepository;

/** Encuentros abiertos en los que está el jugador, para la pantalla de flotas (paso 7.1). */
@Service
public class EncounterViewService {

    private final GameRepository games;
    private final GamePlayerRepository players;
    private final EncounterRepository encounters;
    private final MapFleetRepository fleets;

    public EncounterViewService(GameRepository games, GamePlayerRepository players, EncounterRepository encounters,
                                MapFleetRepository fleets) {
        this.games = games;
        this.players = players;
        this.encounters = encounters;
        this.fleets = fleets;
    }

    /** Un encuentro: el sistema, desde cuándo, tus flotas allí, cuántas flotas ajenas hay y las rondas combatidas. */
    public record EncounterRow(String system, String since, List<String> ownFleets, int foreignFleets, int rounds) {
    }

    @Transactional(readOnly = true)
    public List<EncounterRow> open(long gameId, long userId) {
        Optional<Game> game = games.findById(gameId);
        Optional<GamePlayer> player = players.findByGameIdAndUserId(gameId, userId);
        if (game.isEmpty() || player.isEmpty()) {
            return List.of();
        }
        long now = game.get().currentGameSeconds(Instant.now());
        Long me = player.get().getId();
        List<MapFleet> all = fleets.findByGameIdOrderById(gameId);
        List<EncounterRow> out = new ArrayList<>();
        for (Encounter e : encounters.findByGameIdOrderById(gameId)) {
            if (!e.open() || !e.ownerIds().contains(me)) {
                continue;
            }
            Long system = e.getSystem().getId();
            List<MapFleet> here = all.stream().filter(f -> !f.moving() && f.getSystem().getId().equals(system))
                    .toList();
            List<String> own = here.stream().filter(f -> f.getOwner().getId().equals(me)).map(MapFleet::getName)
                    .toList();
            int foreign = (int) here.stream().filter(f -> !f.getOwner().getId().equals(me)).count();
            out.add(new EncounterRow(e.getSystem().getName(),
                    ImperialCalendar.duration(Math.max(0, now - e.getStartedAtGameSeconds())), own, foreign,
                    e.getRounds()));
        }
        return out;
    }
}