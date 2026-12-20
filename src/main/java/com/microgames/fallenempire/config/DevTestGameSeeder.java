package com.microgames.fallenempire.config;

import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.microgames.fallenempire.game.entities.Game;
import com.microgames.fallenempire.battle.objective.ObjectiveSettings;
import com.microgames.fallenempire.game.entities.GameType;
import com.microgames.fallenempire.game.entities.VictoryType;
import com.microgames.fallenempire.game.repository.GameRepository;
import com.microgames.fallenempire.game.repository.GameTypeRepository;

/**
 * SOLO DESARROLLO. Crea una partida de prueba (tipo TEST, mínimo 1 jugador, x60).
 * Se activa con fe.dev.test-game=true. Para quitarlo: borrar esta clase y la propiedad.
 */
@Configuration
@ConditionalOnProperty(name = "fe.dev.test-game", havingValue = "true")
public class DevTestGameSeeder {

    private static final String TEST_TYPE_CODE = "TEST";

    @Bean
    CommandLineRunner initTestGame(GameTypeRepository types, GameRepository games) {
        return args -> {
            GameType testType = types.findByCode(TEST_TYPE_CODE).orElseGet(() -> {
                GameType t = new GameType(TEST_TYPE_CODE, "Prueba (solo desarrollo)", true,
                        1, 5, 60.0, VictoryType.SECTOR_POINTS);
                t.setObjective(ObjectiveSettings.none());   // partida de sectores: sin objetivo de batalla
                return types.save(t);
            });

            if (!games.existsByGameTypeCode(TEST_TYPE_CODE)) {
                Game game = new Game();
                game.setName("Partida de prueba");
                game.setGameType(testType);
                game.setObjective(testType.getObjective().copy());
                game.setCreatedById(0L); // 0 = sistema; no se une nadie automáticamente
                game.setMaxPlayers(5);
                game.setSpeedFactor(1.0); // 1 minuto real = 1 hora de juego
                games.save(game);
            }
        };
    }
}