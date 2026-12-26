package com.microgames.fallenempire.colony;

import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.microgames.fallenempire.colony.rules.ColonyLayout;

/**
 * Da a las colonias ya fundadas los edificios permanentes que les falten (el astillero, desde el 26-12-2026), con
 * {@link ColonyStart#found}. Una colonia con obras en el orbital espera al siguiente arranque, para no ocupar la ranura
 * de una obra.
 */
@Configuration
public class PermanentBuildingsSeeder {

    @Bean
    CommandLineRunner givePermanentBuildings(ColonyRepository colonies, ColonyConstructionRepository constructions,
                                             ColonyStart start) {
        return args -> ensure(colonies, constructions, start);
    }

    static void ensure(ColonyRepository colonies, ColonyConstructionRepository constructions, ColonyStart start) {
        colonies.findAll().stream().filter(c -> constructions.findByColonyIdOrderById(c.getId()).stream()
                .noneMatch(w -> w.getPosition() == ColonyLayout.ORBITAL_POSITION)).forEach(start::found);
    }
}
