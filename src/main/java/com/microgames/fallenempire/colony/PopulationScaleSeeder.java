package com.microgames.fallenempire.colony;

import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Pasa las colonias de antes de los grupos de población a la escala nueva; cada una, una sola vez. */
@Configuration
public class PopulationScaleSeeder {

    @Bean
    CommandLineRunner scaleColonyPopulation(ColonyRepository colonies) {
        return args -> ensure(colonies);
    }

    static void ensure(ColonyRepository colonies) {
        colonies.findAll().stream().filter(Colony::ensurePopulationScale).forEach(colonies::save);
    }
}
