package com.microgames.fallenempire.victory;

import java.util.HashMap;
import java.util.Map;

import org.springframework.stereotype.Component;

import com.microgames.fallenempire.game.entities.GamePlayer;
import com.microgames.fallenempire.game.repository.GamePlayerRepository;
import com.microgames.fallenempire.map.MapControl;
import com.microgames.fallenempire.player.PlayerAccount;
import com.microgames.fallenempire.player.PlayerAccountRepository;

/** Los dueños del control para el mapa: el jugador que mira y el nombre de cada jugador de la partida. */
@Component
public class ControlOwners implements MapControl {

    private final GamePlayerRepository players;
    private final PlayerAccountRepository accounts;

    public ControlOwners(GamePlayerRepository players, PlayerAccountRepository accounts) {
        this.players = players;
        this.accounts = accounts;
    }

    @Override
    public Owners owners(long gameId, long userId) {
        long viewer = 0;
        Map<Long, String> names = new HashMap<>();
        for (GamePlayer p : players.findByGameIdOrderById(gameId)) {
            if (p.getUserId() != null && p.getUserId() == userId) {
                viewer = p.getId();
            }
            names.put(p.getId(), accounts.findById(p.getUserId()).map(PlayerAccount::getUsername)
                    .orElse("Jugador " + p.getUserId()));
        }
        return new Owners(viewer, names);
    }
}