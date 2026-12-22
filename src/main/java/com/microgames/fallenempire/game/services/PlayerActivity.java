package com.microgames.fallenempire.game.services;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.microgames.fallenempire.game.repository.GamePlayerRepository;

/**
 * Última visita de cada jugador a cada partida (paso 9.4), para la inactividad del modo colonias: se apunta al abrir
 * cualquier página de la partida, como mucho una escritura cada {@link #THROTTLE} por jugador y partida.
 */
@Service
public class PlayerActivity {

    public static final Duration THROTTLE = Duration.ofMinutes(10);
    private static final Pattern GAME_PATH = Pattern.compile("^/games/(\\d+)(/|$)");

    private final GamePlayerRepository players;
    private final Map<String, Instant> recent = new ConcurrentHashMap<>();

    public PlayerActivity(GamePlayerRepository players) {
        this.players = players;
    }

    /** El id de partida de una ruta del juego ("/games/5/fleets"), o null. */
    public static Long gameId(String path) {
        Matcher m = GAME_PATH.matcher(path == null ? "" : path);
        return m.find() ? Long.valueOf(m.group(1)) : null;
    }

    @Transactional
    public void seen(Long gameId, Long userId, Instant now) {
        if (gameId == null || userId == null) {
            return;
        }
        String key = gameId + ":" + userId;
        Instant last = recent.get(key);
        if (last != null && last.isAfter(now.minus(THROTTLE))) {
            return;
        }
        recent.put(key, now);
        players.markSeen(gameId, userId, now, now.minus(THROTTLE));
    }
}