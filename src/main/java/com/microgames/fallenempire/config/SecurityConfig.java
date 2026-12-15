package com.microgames.fallenempire.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.web.SecurityFilterChain;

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
                .anyRequest().authenticated()
            )
            // No hay formulario de login aquí: quien no tiene sesión va al login de la web.
            .exceptionHandling(ex -> ex
                .authenticationEntryPoint((request, response, e) ->
                        response.sendRedirect(PublicUrls.forRequest(webUrl, request, webPublicPort) + "/login"))
            )
            .logout(logout -> logout
                .logoutUrl("/logout")
                .logoutSuccessHandler((request, response, auth) ->
                        response.sendRedirect(PublicUrls.forRequest(webUrl, request, webPublicPort) + "/home"))
            );
        return http.build();
    }
}
