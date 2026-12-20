package com.microgames.fallenempire.presence;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.stereotype.Component;

/**
 * Jugadores conectados: la última petición de cada usuario con sesión, en memoria (se pierde al reiniciar y no se
 * comparte entre servidores). Cuenta como conectado quien ha hecho alguna en ACTIVE_WINDOW; la batalla sondea su estado
 * cada pocos segundos, así que un jugador con la página abierta nunca caduca.
 */
@Component
public class OnlinePlayers {

    /** Tiempo sin peticiones tras el que un jugador deja de contar como conectado. */
    public static final Duration ACTIVE_WINDOW = Duration.ofMinutes(5);

    private final Map<Long, Instant> lastSeen = new ConcurrentHashMap<>();

    /** Apunta una petición del usuario. */
    public void touch(Long userId, Instant now) {
        if (userId != null) {
            lastSeen.put(userId, now);
        }
    }

    /** Usuarios con alguna petición en ACTIVE_WINDOW; de paso olvida a los demás. */
    public int count(Instant now) {
        Instant since = now.minus(ACTIVE_WINDOW);
        lastSeen.values().removeIf(t -> t.isBefore(since));
        return lastSeen.size();
    }
}
