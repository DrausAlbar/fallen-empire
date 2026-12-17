package com.microgames.fallenempire.config;

import jakarta.servlet.http.HttpServletResponse;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.web.SecurityFilterChain;

import com.microgames.fallenempire.security.GamePrincipal;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    private final String webUrl;

    private final int webPublicPort;

    public SecurityConfig(@Value("${fe.web-url}") String webUrl,
                          @Value("${fe.web-public-port:0}") int webPublicPort) {
        this.webUrl = webUrl;
        this.webPublicPort = webPublicPort;
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/sso", "/css/**", "/js/**", "/images/**", "/error").permitAll()
                // Herramienta de administración: solo el personal (moderadores y masters). AdminController lo vuelve a
                // comprobar y responde 404.
                .requestMatchers("/admin", "/admin/**").access((authentication, context) -> new AuthorizationDecision(
                        authentication.get().getPrincipal() instanceof GamePrincipal p && p.isStaff()))
                .anyRequest().authenticated()
            )
            // No hay formulario de login aquí. Quien entra en una página sin sesión va a la web, que le da un token
            // nuevo y le devuelve a la misma página (si la web le recuerda, sin pasar por su login): así la sesión del
            // juego dura lo que la de la web. Las peticiones que no son una página (consultas del estado, formularios)
            // reciben 401.
            .exceptionHandling(ex -> ex
                .authenticationEntryPoint((request, response, e) -> {
                    String accept = request.getHeader("Accept");
                    if (!"GET".equals(request.getMethod()) || accept == null || !accept.contains("text/html")) {
                        response.sendError(HttpServletResponse.SC_UNAUTHORIZED);
                        return;
                    }
                    String next = request.getRequestURI().substring(request.getContextPath().length())
                            + (request.getQueryString() == null ? "" : "?" + request.getQueryString());
                    response.sendRedirect(PublicUrls.forRequest(webUrl, request, webPublicPort)
                            + "/play/resume?next=" + URLEncoder.encode(next, StandardCharsets.UTF_8));
                })
            )
            .logout(logout -> logout
                .logoutUrl("/logout")
                .logoutSuccessHandler((request, response, auth) ->
                        response.sendRedirect(PublicUrls.forRequest(webUrl, request, webPublicPort) + "/home"))
            );
        return http.build();
    }
}
