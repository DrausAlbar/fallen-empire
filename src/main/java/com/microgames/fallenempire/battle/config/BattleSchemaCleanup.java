package com.microgames.fallenempire.battle.config;

import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.DependsOn;
import org.springframework.dao.DataAccessException;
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
        dropShipEquipmentUniqueKey();
        remapThrottles();
        remapSensorTypes();
    }

    /**
     * 0.0.2e: los sensores pasan a tres frecuencias: proximidad → alta, largo alcance y red de mando → baja (antes de
     * que Hibernate lea las filas, que ya no tendrían un valor válido).
     */
    private void remapSensorTypes() {
        for (String table : List.of("fe_equipment", "fe_ship_class")) {
            try {
                int n = jdbc.update("UPDATE " + table + " SET sensor_type = CASE sensor_type"
                        + " WHEN 'PROXIMITY' THEN 'HIGH_FREQUENCY' ELSE 'LOW_FREQUENCY' END"
                        + " WHERE sensor_type IN ('PROXIMITY', 'LONG_RANGE', 'COMMAND_NETWORK')");
                if (n > 0) {
                    log.info("Frecuencia de los sensores convertida: {} filas de {}", n, table);
                }
            } catch (DataAccessException e) {
                // tabla aún sin crear (base de datos nueva): no hay nada que convertir
            }
        }
    }

    /**
     * 0.0.2e: las marchas pasan de 60/80/100 (crucero 80) a 50/75/100 (crucero 75, la marcha es el % de los
     * propulsores): los grupos y las órdenes guardados con las antiguas pasan a la nueva equivalente.
     */
    private void remapThrottles() {
        String[][] columns = { { "fe_battle_stack", "throttle" }, { "fe_battle_stack", "mission_throttle" },
                { "fe_battle_order", "throttle" } };
        for (String[] tc : columns) {
            try {
                jdbc.update("UPDATE " + tc[0] + " SET " + tc[1] + " = CASE " + tc[1] + " WHEN 80 THEN 75 WHEN 60 THEN 50 END"
                        + " WHERE " + tc[1] + " IN (60, 80)");
            } catch (DataAccessException e) {
                // tabla o columna aún sin crear (base de datos nueva): no hay nada que convertir
            }
        }
        try {
            jdbc.execute("ALTER TABLE fe_battle_stack ALTER COLUMN throttle SET DEFAULT 75");
        } catch (DataAccessException e) {
            // tabla aún sin crear
        }
    }

    /**
     * 0.0.2e: la clave única (clase, pieza) de fe_ship_class_equipment impedía montar la misma computadora de tiro
     * genérica en las dos ranuras de armas. Antes de quitarla se crea un índice sobre la clase, porque la clave
     * ajena de ship_class_id se apoyaba en ella.
     */
    private void dropShipEquipmentUniqueKey() {
        List<String> keys = jdbc.queryForList(
                "SELECT index_name FROM information_schema.statistics WHERE table_schema = DATABASE() "
                        + "AND table_name = 'fe_ship_class_equipment' AND non_unique = 0 AND index_name <> 'PRIMARY' "
                        + "GROUP BY index_name HAVING SUM(column_name = 'ship_class_id') = 1 "
                        + "AND SUM(column_name = 'equipment_id') = 1 AND COUNT(*) = 2",
                String.class);
        if (keys.isEmpty()) {
            return;
        }
        jdbc.execute("CREATE INDEX IF NOT EXISTS idx_fe_ship_class_equipment_class "
                + "ON fe_ship_class_equipment (ship_class_id)");
        for (String key : keys) {
            jdbc.execute("ALTER TABLE fe_ship_class_equipment DROP INDEX `" + key.replace("`", "") + "`");
            log.info("Clave única retirada: fe_ship_class_equipment.{}", key);
        }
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
