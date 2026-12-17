package com.microgames.fallenempire.battle.config;

import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.DependsOn;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import jakarta.annotation.PostConstruct;

/**
 * Ajusta el esquema de las tablas fe_* donde ddl-auto=update no llega:
 *  - borra columnas que ya no existen en las entidades (update nunca las quita, y si son NOT NULL sin valor por
 *    defecto harían fallar los INSERT);
 *  - pasa a VARCHAR las columnas ENUM nativas que necesitan valores nuevos.
 * Idempotente: comprueba antes en information_schema.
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
            new String[] { "fe_weapon", "tracking" },                   // 0.0.1g: sustituido por trackingSpeed
            new String[] { "fe_weapon", "accuracy" },                   // 0.0.2d: puntería nueva (firma, información y esquive)
            new String[] { "fe_ship_class", "evasion" },                // 0.0.2d: sustituida por la maniobrabilidad
            new String[] { "fe_ship_class", "acquisition" },            // 0.0.2d: pasa a la computadora de tiro de cada arma
            new String[] { "fe_order_type", "fast_return" },            // 0.0.2d: la vuelta rápida pasa a los postquemadores
            new String[] { "fe_weapon", "supply_per_shot" },            // 0.0.2d: munición (se paga al reponerla)
            new String[] { "fe_ship_class", "supply_per_turn" });       // 0.0.2d: los suministros no se ganan

    /**
     * {tabla, columna, definición}: columnas creadas como ENUM nativo que necesitan valores nuevos. Hibernate no
     * cambia el tipo de una columna existente, así que se pasan a VARCHAR (solo si siguen siendo ENUM).
     */
    private static final List<String[]> ENUM_TO_VARCHAR = List.<String[]>of(
            new String[] { "fe_game_type", "victory_type", "VARCHAR(30) NOT NULL" },    // 0.0.1i: BATTLE_WINS
            new String[] { "fe_battle_modifier", "stat", "VARCHAR(30) NOT NULL" },        // 0.0.2b: REVEAL
            new String[] { "fe_order_type_modifier", "stat", "VARCHAR(30) NOT NULL" },
            new String[] { "fe_strategy_type_modifier", "stat", "VARCHAR(30) NOT NULL" },
            new String[] { "fe_battle", "end_reason", "VARCHAR(30) NULL" });                // 0.0.2c: TURN_LIMIT

    private final JdbcTemplate jdbc;

    public BattleSchemaCleanup(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @PostConstruct
    void cleanSchema() {
        dropRemovedColumns();
        dropRemovedTables();
        convertEnumColumns();
    }

    private void convertEnumColumns() {
        for (String[] tc : ENUM_TO_VARCHAR) {
            String table = tc[0];
            String column = tc[1];
            if (!table.startsWith("fe_")) {
                continue;
            }
            Integer found = jdbc.queryForObject(
                    "SELECT COUNT(*) FROM information_schema.columns WHERE table_schema = DATABASE() "
                            + "AND table_name = ? AND column_name = ? AND data_type = 'enum'",
                    Integer.class, table, column);
            if (found != null && found > 0) {
                jdbc.execute("ALTER TABLE " + table + " MODIFY COLUMN " + column + " " + tc[2]);
                log.info("Columna ENUM pasada a VARCHAR: {}.{}", table, column);
            }
        }
    }

    /** Tablas fe_* que ya no tienen entidad (update nunca las borra). */
    private static final List<String> REMOVED_TABLES = List.of(
            "fe_weapon_range",                                          // 0.0.2d: la distancia ya no usa tabla de eficacia
            "fe_battle_acquisition");                                   // 0.0.2d: fijaciones por arma y canal (fe_battle_lock)

    private void dropRemovedTables() {
        for (String table : REMOVED_TABLES) {
            if (table.startsWith("fe_")) {
                jdbc.execute("DROP TABLE IF EXISTS " + table);
            }
        }
    }

    private void dropRemovedColumns() {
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
