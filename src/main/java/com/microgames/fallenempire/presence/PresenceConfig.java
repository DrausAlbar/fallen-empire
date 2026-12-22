package com.microgames.fallenempire.presence;

import java.time.Instant;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.context.annotation.Configuration;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import com.microgames.fallenempire.game.services.PlayerActivity;
import com.microgames.fallenempire.security.GamePrincipal;

/**
 * Apunta en OnlinePlayers cada petición de un jugador con sesión (páginas, sondeos del estado y formularios), y su visita a
 * la partida de la ruta, si la hay ({@link PlayerActivity}).
 */
@Configuration
public class PresenceConfig implements WebMvcConfigurer {

    private final OnlinePlayers onlinePlayers;
    private final PlayerActivity activity;

    public PresenceConfig(OnlinePlayers onlinePlayers, PlayerActivity activity) {
        this.onlinePlayers = onlinePlayers;
        this.activity = activity;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new HandlerInterceptor() {
            @Override
            public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
                Authentication auth = SecurityContextHolder.getContext().getAuthentication();
                if (auth != null && auth.getPrincipal() instanceof GamePrincipal p) {
                    Instant now = Instant.now();
                    onlinePlayers.touch(p.getUserId(), now);
                    // Visita a una partida (inactividad del modo colonias, paso 9.4).
                    activity.seen(PlayerActivity.gameId(request.getRequestURI().substring(request.getContextPath().length())),
                            p.getUserId(), now);
                }
                return true;
            }
        });
    }
}
