package com.microgames.fallenempire.config;

import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.microgames.fallenempire.game.entities.GameType;
import com.microgames.fallenempire.game.entities.VictoryType;
import com.microgames.fallenempire.game.services.GameService;
import com.microgames.fallenempire.game.repository.GameTypeRepository;

@Configuration
public class SeederGameType {

    @Bean
    CommandLineRunner initGameTypes(GameTypeRepository repository) {
        return args -> {
            if (!repository.existsByCode("STANDARD")) {
                repository.save(new GameType("STANDARD", "Partida estándar", false,
                        2, 20, 4.0, VictoryType.SECTOR_POINTS));
            }
            // Pruebas de batalla: dos jugadores, batallas seguidas con flotas iguales, al mejor de 5.
            if (!repository.existsByCode(GameService.BATTLE_TEST_TYPE_CODE)) {
                repository.save(new GameType(GameService.BATTLE_TEST_TYPE_CODE, "Pruebas de batalla", false,
                        2, 2, GameService.BATTLE_TEST_SPEED, VictoryType.BATTLE_WINS));
            }
            // La velocidad de las pruebas de batalla cambió de x15 a x10: el tipo ya creado se pone al día.
            repository.findByCode(GameService.BATTLE_TEST_TYPE_CODE)
                    .filter(t -> t.getMaxSpeedFactor() != GameService.BATTLE_TEST_SPEED)
                    .ifPresent(t -> {
                        t.setMaxSpeedFactor(GameService.BATTLE_TEST_SPEED);
                        repository.save(t);
                    });
        };
    }
}
