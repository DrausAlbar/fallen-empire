package com.microgames.fallenempire.fleet.catalog.seed;

import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;

import com.microgames.fallenempire.fleet.ShipCosts;

/**
 * Coste estratégico de las clases de nave: guarda el borrador de las clases que aún no tienen (las nuevas también);
 * lo que ya está guardado no se toca. Va el último, detrás de la siembra del catálogo de naves.
 */
@Configuration
public class ShipCostSeeder {

    @Bean
    @Order(Ordered.LOWEST_PRECEDENCE)
    CommandLineRunner seedShipCosts(ShipCosts costs) {
        return args -> costs.ensureAll();
    }
}