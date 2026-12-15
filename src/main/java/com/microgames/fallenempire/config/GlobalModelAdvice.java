package com.microgames.fallenempire.config;

import jakarta.servlet.http.HttpServletRequest;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

import com.microgames.fallenempire.security.GamePrincipal;

/** Datos disponibles en todas las plantillas. */
@ControllerAdvice
public class GlobalModelAdvice {

    private final String webUrl;

    private final int webPublicPort;

    public GlobalModelAdvice(@Value("${fe.web-url}") String webUrl,
                             @Value("${fe.web-public-port:0}") int webPublicPort) {
        this.webUrl = webUrl;
        this.webPublicPort = webPublicPort;
    }

    /** Dirección de la web tal como la verá el navegador de este jugador (PublicUrls). */
    @ModelAttribute("webUrl")
    public String webUrl(HttpServletRequest request) {
        return PublicUrls.forRequest(webUrl, request, webPublicPort);
    }

    @ModelAttribute("currentUsername")
    public String currentUsername(@AuthenticationPrincipal GamePrincipal principal) {
        return principal != null ? principal.getUsername() : null;
    }
}
