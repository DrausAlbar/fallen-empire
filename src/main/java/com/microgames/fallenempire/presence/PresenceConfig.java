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

import com.microgames.fallenempire.security.GamePrincipal;

/** Apunta en OnlinePlayers cada petición de un jugador con sesión (páginas, sondeos del estado y formularios). */
@Configuration
public class PresenceConfig implements WebMvcConfigurer {

    private final OnlinePlayers onlinePlayers;

    public PresenceConfig(OnlinePlayers onlinePlayers) {
        this.onlinePlayers = onlinePlayers;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new HandlerInterceptor() {
            @Override
            public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
                Authentication auth = SecurityContextHolder.getContext().getAuthentication();
                if (auth != null && auth.getPrincipal() instanceof GamePrincipal p) {
                    onlinePlayers.touch(p.getUserId(), Instant.now());
                }
                return true;
            }
        });
    }
}
