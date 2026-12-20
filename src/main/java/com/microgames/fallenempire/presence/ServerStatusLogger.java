package com.microgames.fallenempire.presence;

import java.time.Instant;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.core.env.Environment;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Avisos en la consola del servidor: que está online al terminar de arrancar y, cada CHECK_MS, cuántos jugadores hay
 * conectados (OnlinePlayers), solo cuando cambia la cifra para no llenar el registro.
 */
@Component
public class ServerStatusLogger {

    private static final Logger log = LoggerFactory.getLogger(ServerStatusLogger.class);

    /** Cada cuánto se mira el número de jugadores conectados. */
    static final long CHECK_MS = 60_000;

    private final OnlinePlayers onlinePlayers;
    private final Environment env;
    private int lastCount = -1;

    public ServerStatusLogger(OnlinePlayers onlinePlayers, Environment env) {
        this.onlinePlayers = onlinePlayers;
        this.env = env;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void online() {
        log.info("==================================================");
        log.info(" Fallen Empire: servidor ONLINE{}", address());
        log.info("==================================================");
    }

    @Scheduled(initialDelay = CHECK_MS, fixedDelay = CHECK_MS)
    public void reportPlayers() {
        int count = onlinePlayers.count(Instant.now());
        if (count != lastCount) {
            log.info("Jugadores online: {} (actividad en los últimos {} min)", count,
                    OnlinePlayers.ACTIVE_WINDOW.toMinutes());
            lastCount = count;
        }
    }

    /** " en el puerto 8091 (/game)" con el servidor embebido; vacío en un Tomcat externo, que no lo publica. */
    private String address() {
        String port = env.getProperty("local.server.port");
        if (port == null) {
            return "";
        }
        return " en el puerto " + port + " (" + env.getProperty("server.servlet.context-path", "/") + ")";
    }
}
