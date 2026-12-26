package com.microgames.fallenempire.config;

import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.microgames.fallenempire.battle.core.ObjectiveSettings;
import com.microgames.fallenempire.game.entities.GameType;
import com.microgames.fallenempire.game.entities.VictoryType;
import com.microgames.fallenempire.game.services.GameService;
import com.microgames.fallenempire.game.repository.GameTypeRepository;
import com.microgames.fallenempire.game.rules.ColonyRules;

@Configuration
public class SeederGameType {

    static final int COLONIES_MIN_PLAYERS = 2;
    static final int COLONIES_MAX_PLAYERS = 6;
    static final double COLONIES_MAX_SPEED = 1.0;
    /** Galaxia pequeña (2–6 jugadores) del catálogo de lugares. */
    static final String COLONIES_GALAXY = "GAL01";

    @Bean
    CommandLineRunner initGameTypes(GameTypeRepository repository,
                                    com.microgames.fallenempire.game.repository.GameRepository games) {
        return args -> {
            // Tipo de los jugadores: la partida normal de dos jugadores (código interno BATTLE_TEST), a x1, con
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
            // Colonias (docs/plan-colonias.md 0.1): solo para el personal hasta el hito D; su mapa sale de la
            // plantilla de galaxia pequeña, con las reglas prediseñadas de ColonyRules (0.2).
            if (!repository.existsByCode(GameService.COLONIES_TYPE_CODE)) {
                GameType colonies = new GameType(GameService.COLONIES_TYPE_CODE, "Colonias", false,
                        COLONIES_MIN_PLAYERS, COLONIES_MAX_PLAYERS, COLONIES_MAX_SPEED, VictoryType.SECTOR_POINTS);
                colonies.setColony(ColonyRules.standard(COLONIES_GALAXY));
                repository.save(colonies);
            }
            repository.findByCode(GameService.COLONIES_TYPE_CODE)
                    .filter(t -> t.getColony().ensureStartingCredits())
                    .ifPresent(repository::save);
            // Los demás tipos se borraron (las partidas estándar y las de desarrollo); solo si nadie los usa.
            for (String old : java.util.List.of("STANDARD", "TEST")) {
                repository.findByCode(old)
                        .filter(t -> !games.existsByGameTypeCode(old))
                        .ifPresent(repository::delete);
            }
        };
    }
}
