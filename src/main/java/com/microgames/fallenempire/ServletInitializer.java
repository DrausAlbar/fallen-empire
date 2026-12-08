package com.microgames.fallenempire;

import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.web.servlet.support.SpringBootServletInitializer;

import jakarta.servlet.ServletContext;
import jakarta.servlet.ServletException;

public class ServletInitializer extends SpringBootServletInitializer {

    @Override
    protected SpringApplicationBuilder configure(SpringApplicationBuilder application) {
        return application.sources(FallenEmpireApplication.class);
    }

    /**
     * En Tomcat externo las propiedades server.servlet.session.* no se aplican,
     * así que se fijan aquí. El nombre distinto evita que la cookie JSESSIONID de la web
     * (ruta "/") se mezcle con la del juego (ruta "/game").
     */
    @Override
    public void onStartup(ServletContext servletContext) throws ServletException {
        servletContext.getSessionCookieConfig().setName("FESESSION");
        servletContext.setSessionTimeout(120); // minutos
        super.onStartup(servletContext);
    }
}
