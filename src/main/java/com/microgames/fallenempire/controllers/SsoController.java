package com.microgames.fallenempire.controllers;

import java.util.List;
import java.util.Optional;

import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.microgames.fallenempire.game.services.GameService;
import com.microgames.fallenempire.security.GamePrincipal;
import com.microgames.fallenempire.security.SsoService;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Punto de entrada desde la web: canjea el token de un solo uso y crea la sesión del juego. Con join (una invitación
 * del chat de la web), además intenta unir al jugador a esa partida: GameService.join lo comprueba todo. Con next (la
 * página que se pidió sin sesión, desde /play/resume de la web), vuelve a ella.
 */
@Controller
public class SsoController {

    private final SsoService ssoService;
    private final GameService gameService;
    private final SecurityContextRepository securityContextRepository = new HttpSessionSecurityContextRepository();

    public SsoController(SsoService ssoService, GameService gameService) {
        this.ssoService = ssoService;
        this.gameService = gameService;
    }

    @GetMapping("/sso")
    public String sso(@RequestParam(name = "token", required = false) String token,
                      @RequestParam(name = "join", required = false) Long join,
                      @RequestParam(name = "next", required = false) String next,
                      HttpServletRequest request,
                      HttpServletResponse response,
                      RedirectAttributes redirectAttributes) {

        if (token == null || token.isBlank()) {
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            return "sso-error";
        }

        Optional<GamePrincipal> principal = ssoService.consume(token.trim());
        if (principal.isEmpty()) {
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            return "sso-error";
        }

        // Evita la fijación de sesión: si ya había una sesión, se le cambia el id.
        if (request.getSession(false) != null) {
            request.changeSessionId();
        }

        Authentication authentication = UsernamePasswordAuthenticationToken.authenticated(
                principal.get(), null, List.of(new SimpleGrantedAuthority("ROLE_PLAYER")));
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(authentication);
        SecurityContextHolder.setContext(context);
        securityContextRepository.saveContext(context, request, response);

        if (join != null) {
            GamePrincipal player = principal.get();
            var errors = gameService.join(join, player.getUserId(), player.isStaff());
            if (errors.isEmpty()) {
                redirectAttributes.addFlashAttribute("message", "Te has unido a la partida.");
                return "redirect:/games/" + join;
            }
            if (gameService.isPlayer(join, player.getUserId())) {
                return "redirect:/games/" + join;   // ya estaba en la partida: se le lleva a ella
            }
            redirectAttributes.addFlashAttribute("errors", errors);
            return "redirect:/games";
        }
        String target = safeNext(next);
        return "redirect:" + (target == null ? "/" : target);
    }

    /**
     * Página del juego a la que volver tras el login (la que se pidió sin sesión). Solo rutas propias del juego: empieza
     * por una barra, sin una segunda (otro host), sin barras invertidas ni saltos de línea y sin volver a /sso.
     */
    static String safeNext(String next) {
        if (next == null || next.length() > 500 || !next.startsWith("/") || next.startsWith("//")
                || next.contains("\\") || next.contains("\r") || next.contains("\n") || next.startsWith("/sso")) {
            return null;
        }
        return next;
    }
}
