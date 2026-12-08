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

    public SecurityConfig(@Value("${fe.web-url}") String webUrl) {
        this.webUrl = webUrl;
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
                .authenticationEntryPoint((request, response, e) -> response.sendRedirect(webUrl + "/login"))
            )
            .logout(logout -> logout
                .logoutUrl("/logout")
                .logoutSuccessUrl(webUrl + "/home")
            );
        return http.build();
    }
}
