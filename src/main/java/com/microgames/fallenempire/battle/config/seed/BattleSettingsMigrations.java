package com.microgames.fallenempire.battle.config.seed;

import com.microgames.fallenempire.battle.entities.BattleSettings;
import com.microgames.fallenempire.battle.repository.BattleSettingsRepository;

/**
 * Ajustes de batalla por defecto.
 */
final class BattleSettingsMigrations {

    private BattleSettingsMigrations() {
    }

    /** Ajustes generales de las batallas: una sola fila, con los suministros iniciales por defecto (1000). */
    static void ensureBattleSettings(BattleSettingsRepository repo) {
        if (repo.count() == 0) {
            repo.save(new BattleSettings());
        }
    }
}
