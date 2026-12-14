package com.microgames.fallenempire.battle.config;

import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.DependsOn;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import jakarta.annotation.PostConstruct;

/**
 * Borra columnas de tablas fe_* que ya no existen en las entidades. ddl-auto=update nunca las quita, y si son
 * NOT NULL sin valor por defecto harían fallar los INSERT. Idempotente: comprueba antes en information_schema.
 * Se ejecuta al crear el contexto (después de que Hibernate actualice el esquema y antes de que empiece el tick).
 */
@Component
@DependsOn("entityManagerFactory")
public class BattleSchemaCleanup {

    private static final Logger log = LoggerFactory.getLogger(BattleSchemaCleanup.class);

    /** {tabla, columna}. Solo tablas del juego (fe_*). */
    private static final List<String[]> REMOVED_COLUMNS = List.of(
            new String[] { "fe_battle_side", "intelligence" },          // 0.0.1f: la inteligencia se rehará con las estrategias
            new String[] { "fe_battle_side", "intelligence_max" },
            new String[] { "fe_order_type", "intelligence_per_turn" },
            new String[] { "fe_weapon", "tracking" });                  // 0.0.1g: sustituido por trackingSpeed

    private final JdbcTemplate jdbc;

    public BattleSchemaCleanup(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @PostConstruct
    void dropRemovedColumns() {
        for (String[] tc : REMOVED_COLUMNS) {
            String table = tc[0];
            String column = tc[1];
            if (!table.startsWith("fe_")) {
                continue;
            }
            Integer found = jdbc.queryForObject(
                    "SELECT COUNT(*) FROM information_schema.columns "
                            + "WHERE table_schema = DATABASE() AND table_name = ? AND column_name = ?",
                    Integer.class, table, column);
            if (found != null && found > 0) {
                jdbc.execute("ALTER TABLE " + table + " DROP COLUMN " + column);
                log.info("Columna retirada: {}.{}", table, column);
            }
        }
    }
}
