package com.microgames.fallenempire.config;

import jakarta.servlet.http.HttpServletRequest;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

import com.microgames.fallenempire.player.PlayerTagService;
import com.microgames.fallenempire.player.ThemedFavicon;
import com.microgames.fallenempire.player.WebProfile;
import com.microgames.fallenempire.security.GamePrincipal;

/** Datos disponibles en todas las plantillas. */
@ControllerAdvice
public class GlobalModelAdvice {

    private final String webUrl;

    private final int webPublicPort;

    private final PlayerTagService playerTags;

    private final ThemedFavicon favicon;

    public GlobalModelAdvice(@Value("${fe.web-url}") String webUrl,
                             @Value("${fe.web-public-port:0}") int webPublicPort,
                             PlayerTagService playerTags,
                             ThemedFavicon favicon) {
        this.webUrl = webUrl;
        this.webPublicPort = webPublicPort;
        this.playerTags = playerTags;
        this.favicon = favicon;
    }

    /** Avatar y tema del perfil de la web del jugador (los de por defecto sin sesión). */
    @ModelAttribute("currentProfile")
    public WebProfile currentProfile(@AuthenticationPrincipal GamePrincipal principal) {
        return principal != null ? playerTags.profile(principal.getUserId()) : WebProfile.DEFAULT;
    }

    /**
     * Favicon con el tema del perfil (ThemedFavicon), a partir del mismo currentProfile para no volver a leerlo. Va
     * en el modelo porque Thymeleaf no deja llamar a beans (@bean) en las expresiones de las plantillas.
     */
    @ModelAttribute("faviconHref")
    public String faviconHref(@ModelAttribute("currentProfile") WebProfile profile) {
        return favicon.href(profile);
    }

    /** Dirección de la web tal como la verá el navegador de este jugador (PublicUrls). */
    @ModelAttribute("webUrl")
    public String webUrl(HttpServletRequest request) {
        return PublicUrls.forRequest(webUrl, request, webPublicPort);
    }

    /** Personal (moderadores y masters): ve el enlace a la herramienta de administración. */
    @ModelAttribute("currentStaff")
    public boolean currentStaff(@AuthenticationPrincipal GamePrincipal principal) {
        return principal != null && principal.isStaff();
    }

    @ModelAttribute("currentUsername")
    public String currentUsername(@AuthenticationPrincipal GamePrincipal principal) {
        return principal != null ? principal.getUsername() : null;
    }
}
