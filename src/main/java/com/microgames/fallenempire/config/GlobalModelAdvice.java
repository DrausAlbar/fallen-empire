package com.microgames.fallenempire.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

import com.microgames.fallenempire.security.GamePrincipal;

/** Datos disponibles en todas las plantillas. */
@ControllerAdvice
public class GlobalModelAdvice {

    private final String webUrl;

    public GlobalModelAdvice(@Value("${fe.web-url}") String webUrl) {
        this.webUrl = webUrl;
    }

    @ModelAttribute("webUrl")
    public String webUrl() {
        return webUrl;
    }

    @ModelAttribute("currentUsername")
    public String currentUsername(@AuthenticationPrincipal GamePrincipal principal) {
        return principal != null ? principal.getUsername() : null;
    }
}
