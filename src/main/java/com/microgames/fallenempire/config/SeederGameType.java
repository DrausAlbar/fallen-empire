package com.microgames.fallenempire.config;

import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.microgames.fallenempire.battle.objective.ObjectiveSettings;
import com.microgames.fallenempire.game.entities.GameType;
import com.microgames.fallenempire.game.entities.VictoryType;
import com.microgames.fallenempire.game.services.GameService;
import com.microgames.fallenempire.game.repository.GameTypeRepository;

@Configuration
public class SeederGameType {

    @Bean
    CommandLineRunner initGameTypes(GameTypeRepository repository,
                                    com.microgames.fallenempire.game.repository.GameRepository games) {
        return args -> {
            // Único tipo de partida: la partida normal de dos jugadores (código interno BATTLE_TEST), a x1, con
            // batallas seguidas con flotas iguales, al mejor de 5, y el objetivo de Tierra de nadie con la moral.
            // Las filas ya creadas toman el objetivo por los valores por defecto de sus columnas (ObjectiveSettings).
            if (!repository.existsByCode(GameService.BATTLE_TEST_TYPE_CODE)) {
                GameType normal = new GameType(GameService.BATTLE_TEST_TYPE_CODE, "Partida normal", false,
                        2, 2, GameService.BATTLE_TEST_SPEED, VictoryType.BATTLE_WINS);
                normal.setObjective(ObjectiveSettings.standard());
                repository.save(normal);
            }
            repository.findByCode(GameService.BATTLE_TEST_TYPE_CODE)
                    .filter(t -> t.getMaxSpeedFactor() != GameService.BATTLE_TEST_SPEED
                            || !"Partida normal".equals(t.getName()))
                    .ifPresent(t -> {
                        t.setMaxSpeedFactor(GameService.BATTLE_TEST_SPEED);
                        t.setName("Partida normal");
                        repository.save(t);
                    });
            // Los demás tipos se borraron (las partidas estándar y las de desarrollo); solo si nadie los usa.
            for (String old : java.util.List.of("STANDARD", "TEST")) {
                repository.findByCode(old)
                        .filter(t -> !games.existsByGameTypeCode(old))
                        .ifPresent(repository::delete);
            }
        };
    }
}
