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
            new String[] { "fe_planet_type", "habitability_percent" }, // 0.0.6m: planeta habitable sí/no, clima → terreno
            new String[] { "fe_orbit_band", "habitability_points" },
            new String[] { "fe_planet", "habitability_percent" },
            new String[] { "fe_district_kind", "habitability_effect_percent" },
            new String[] { "fe_district_kind", "source_families" },    //         varios yacimientos por distrito
            new String[] { "fe_district_kind", "deposit_chance_percent" },
            new String[] { "fe_colony_stock", "auto_grow" },           // 0.0.6m: sin aumento automático ni espacio dinámico
            new String[] { "fe_colony_stock", "auto_cap" },
            new String[] { "fe_colony", "water_reserve" },             // 0.0.6m: reservas por recurso (reserved)
            new String[] { "fe_district_kind", "habitable" },          // 0.0.6m: climas, terrenos y urbanizabilidad
            new String[] { "fe_district_kind", "habitability_factor_percent" },
            new String[] { "fe_district_zone", "size_steps" },
            new String[] { "fe_planet_district", "size_code" },
            new String[] { "fe_weapon", "reveal_gain" },               // 0.0.3f: el disparo emite (emission, emission_type)
            new String[] { "fe_weapon", "reveal_cap" },
            new String[] { "fe_equipment", "sensor_focus" },           // 0.0.3f: el radar ya no tiene foco (cono y frecuencia)
            new String[] { "fe_ship_class", "sensor_focus" },
            new String[] { "fe_equipment", "afterburner_signature" },  // 0.0.3f: pasa a afterburner_thermal (copyAfterburnerThermal)
            new String[] { "fe_ship_class", "afterburner_signature" },
            new String[] { "fe_battle_side", "intelligence" },          // 0.0.1f: la inteligencia se rehará con las estrategias
            new String[] { "fe_battle_side", "intelligence_max" },
            new String[] { "fe_order_type", "intelligence_per_turn" },
            new String[] { "fe_weapon", "tracking" },                   // 0.0.1g: sustituido por trackingSpeed
            new String[] { "fe_weapon", "accuracy" },                   // 0.0.2d: puntería nueva (firma, información y esquive)
            new String[] { "fe_ship_class", "evasion" },                // 0.0.2d: sustituida por la maniobrabilidad
            new String[] { "fe_ship_class", "acquisition" },            // 0.0.2d: pasa a la computadora de tiro de cada arma
            new String[] { "fe_order_type", "fast_return" },            // 0.0.2d: la vuelta rápida pasa a los postquemadores
            new String[] { "fe_weapon", "supply_per_shot" },            // 0.0.2d: munición (se paga al reponerla)
            new String[] { "fe_ship_class", "supply_per_turn" },        // 0.0.2d: los suministros no se ganan
            new String[] { "fe_battle_visibility", "visibility_level" }, // 0.0.2f: inteligencia; el nivel se deriva
            new String[] { "fe_battle_visibility", "info" },            // 0.0.2f: pasa a intel
            new String[] { "fe_battle_visibility", "last_zone" },       // 0.0.2f: retroceder ya no resta
            new String[] { "fe_battle_zone", "reach_penalty" },         // 0.0.2f: la distancia va en unidades
            new String[] { "fe_battle_zone", "travel_units_from_previous" },   // 0.0.2f: anchos en BattleRules
            new String[] { "fe_ship_class", "missile_defense" },   // 0.0.2f: la sustituyen las bengalas (tercera ranura)
            new String[] { "fe_battle_zone", "detection_modifier" },    // 0.0.2f: sustituido por la actividad de la zona
            new String[] { "fe_order_type", "detection_factor" },       // 0.0.2f: el sigilo es bajar la firma
            new String[] { "fe_order_type", "recon_zone_info" },        // 0.0.2f: el reconocimiento suma INTEL_TARGET
            new String[] { "fe_order_type", "recon_next_zone_info" },
            new String[] { "fe_weapon", "min_visibility" },             // 0.0.2f: pasa a min_intel (convertMinIntel)
            new String[] { "fe_ship_class", "sensors" },                // 0.0.2f: sensores nuevos (foco, amplitud,
            new String[] { "fe_ship_class", "sensor_type" },            //        frecuencia y emisión)
            new String[] { "fe_ship_class", "wave_type" },
            new String[] { "fe_equipment", "power" },
            new String[] { "fe_equipment", "sensor_type" },
            new String[] { "fe_equipment", "wave_type" },
            new String[] { "fe_ship_class_weapon", "acquisition" },   // 0.0.2f: una computadora de tiro por grupo
            new String[] { "fe_ship_class_weapon", "channels" },      //        (ShipClass.trackAcquisition y trackChannels)
            new String[] { "fe_battle_stack", "slot1_target_request" }, // 0.0.2f: el jugador elige el blanco prioritario
            new String[] { "fe_battle_stack", "slot2_target_request" },
            new String[] { "fe_weapon", "range_zones" },              // 0.0.2f: alcance en unidades (convertRangeUnits)
            new String[] { "fe_weapon", "traverse" },                 // 0.0.2f: el esquive de cerca lo da el seguimiento
            // fe_battle_side.morale se quitó en la 0.0.2f y vuelve en la 0.0.3b (moral del bando, objetivo): no se borra
            new String[] { "fe_ship_class", "resupply_ammo" },         // 0.0.2f: reabastecen las bahías
            new String[] { "fe_battle_stack", "barrage_turn" },         // 0.0.3f: fuera las órdenes antiguas (artillería
            new String[] { "fe_battle_stack", "effect_order_id" },      //        móvil y órdenes con efecto)
            new String[] { "fe_battle_stack", "effect_until_turn" },
            new String[] { "fe_order_type", "side_wide" },
            // fe_battle_stack.mission_target_id se quitó en la 0.0.3f (incursión) y vuelve en la 0.0.3g (objetivo del
            // bombardeo, pista Objetivo): no se borra
            new String[] { "fe_order_type", "covert" },                 // 0.0.3f: sin misiones encubiertas antiguas
            new String[] { "fe_order_type", "covert_strike" },
            new String[] { "fe_order_type", "modifiers_on_station" },   // 0.0.3f: basta OrderTypeModifier.onStation
            new String[] { "fe_order_type", "command_point_cost" },     // 0.0.3f: ninguna orden cuesta puntos de mando
            new String[] { "fe_district_kind", "excludes" },            // 0.0.6m: distritos nuevos (habitable por habitabilidad)
            new String[] { "fe_district_kind", "fallback" },
            new String[] { "fe_planet_district", "kinds" });            // 0.0.6m: un tipo por distrito (kind_code)

    /** Estadísticas de modificador que ya no existen: sus filas se borran antes de que Hibernate las lea. */
    private static final List<String> REMOVED_STATS = List.of("CLOSE_DETECTION",   // 0.0.2f
            "NEIGHBOR_RANGE", "INTERCEPTION", "CANNON_REVEAL", "NEAREST_TARGET", "SENSORS_SAME_ZONE",   // 0.0.3f: solo
            "SENSORS_NEXT_ZONE", "SENSORS_FAR_ZONE", "SERVICE_CADENCE", "CADENCE");   // las usaban órdenes borradas
    private static final List<String> MODIFIER_TABLES = List.of("fe_battle_modifier", "fe_order_type_modifier",
            "fe_strategy_type_modifier", "fe_tactic_modifier");

    /**
     * {tabla, columna, definición}: columnas creadas como ENUM nativo que necesitan valores nuevos. Hibernate no
     * cambia el tipo de una columna existente, así que se pasan a VARCHAR (solo si siguen siendo ENUM).
     */
    private static final List<String[]> ENUM_TO_VARCHAR = List.<String[]>of(
            new String[] { "fe_game_type", "victory_type", "VARCHAR(30) NOT NULL" },    // 0.0.1i: BATTLE_WINS
            new String[] { "fe_battle_modifier", "stat", "VARCHAR(30) NOT NULL" },        // 0.0.2b: REVEAL
            new String[] { "fe_order_type_modifier", "stat", "VARCHAR(30) NOT NULL" },
            new String[] { "fe_strategy_type_modifier", "stat", "VARCHAR(30) NOT NULL" },
            new String[] { "fe_battle", "end_reason", "VARCHAR(30) NULL" },                // 0.0.2c: TURN_LIMIT
            new String[] { "fe_battle_modifier", "modifier_source", "VARCHAR(20) NOT NULL" }, // 0.0.2f: TACTIC
            new String[] { "fe_tactic_modifier", "stat", "VARCHAR(30) NOT NULL" });

    private final JdbcTemplate jdbc;

    public BattleSchemaCleanup(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @PostConstruct
    void cleanSchema() {
        convertMinIntel();
        lowerScanningMinIntel();
        convertRangeUnits();
        dropWeaponChannelLocks();
        deleteRemovedStats();
        neutralizeRemovedBehaviors();
        copyAfterburnerThermal();
        fixStorageLimits();
        moveWaterReserve();
        dropRemovedColumns();
        dropRemovedTables();
        deleteRemovedWeightTables();
        convertEnumColumns();
        renameStats();
        dropShipEquipmentUniqueKey();
        dropSourceKindUniqueKey();
        remapThrottles();
    }

    /**
     * 0.0.2f: la visibilidad mínima de las armas (nivel 0/1/2) pasa a inteligencia mínima: contacto 20, posición fijada
     * → Analizando 60, identificado → Escaneando 80. Antes de borrar min_visibility.
     */
    private void convertMinIntel() {
        if (!columnExists("fe_weapon", "min_visibility") || !columnExists("fe_weapon", "min_intel")) {
            return;
        }
        int n = jdbc.update("UPDATE fe_weapon SET min_intel = CASE min_visibility WHEN 0 THEN 20 WHEN 2 THEN 80"
                + " ELSE 60 END");
        log.info("Inteligencia mínima de las armas convertida: {} armas", n);
    }

    /**
     * 0.0.2f: las armas que pedían Escaneando (80) pasan a Posicionando (40), lo mínimo con lo que se rastrea. Una sola
     * vez: en el mismo arranque que borra fe_ship_class_weapon.acquisition (después se puede volver a elegir 80).
     */
    private void lowerScanningMinIntel() {
        if (!columnExists("fe_ship_class_weapon", "acquisition") || !columnExists("fe_weapon", "min_intel")) {
            return;
        }
        int n = jdbc.update("UPDATE fe_weapon SET min_intel = 40 WHERE min_intel = 80");
        log.info("Inteligencia mínima de las armas de Escaneando a Posicionando: {} armas", n);
    }

    /**
     * 0.0.2f: el alcance de las armas pasa de zonas a unidades del eje (RANGE_UNITS_BY_ZONES[zonas]). Antes de borrar
     * range_zones; solo las que aún no tienen alcance en unidades.
     */
    static final int[] RANGE_UNITS_BY_ZONES = { 350, 650, 1000, 1350, 1700 };

    /** Alcance en unidades que equivale a un alcance antiguo en zonas. */
    public static int unitsForZones(int zones) {
        return RANGE_UNITS_BY_ZONES[Math.max(0, Math.min(RANGE_UNITS_BY_ZONES.length - 1, zones))];
    }

    private void convertRangeUnits() {
        if (!columnExists("fe_weapon", "range_zones") || !columnExists("fe_weapon", "range_units")) {
            return;
        }
        int n = 0;
        for (int z = 0; z < RANGE_UNITS_BY_ZONES.length; z++) {
            n += jdbc.update("UPDATE fe_weapon SET range_units = ? WHERE range_units = 0 AND range_zones = ?",
                    RANGE_UNITS_BY_ZONES[z], z);
        }
        jdbc.update("UPDATE fe_weapon SET range_units = ? WHERE range_units = 0 AND range_zones > ?",
                RANGE_UNITS_BY_ZONES[RANGE_UNITS_BY_ZONES.length - 1], RANGE_UNITS_BY_ZONES.length - 1);
        log.info("Alcance de las armas en unidades: {} armas", n);
    }

    /**
     * 0.0.2f: el rastreo pasa de una computadora por arma (canales en la ranura 1 o 2) a un pool de pistas del grupo
     * (ranura 0) y la fijación propia de los misiles (canal WEAPON): las filas antiguas se borran (sus barras no valen).
     */
    private void dropWeaponChannelLocks() {
        try {
            int n = jdbc.update("DELETE FROM fe_battle_lock WHERE slot <> 0 AND (channel IS NULL OR channel <> 'WEAPON')");
            if (n > 0) {
                log.info("Fijaciones antiguas por arma borradas: {}", n);
            }
        } catch (DataAccessException e) {
            // tabla aún sin crear
        }
    }

    /**
     * 0.0.3f: el multiplicador de los postquemadores pasa de la firma a la emisión térmica: copia
     * afterburner_signature en afterburner_thermal antes de borrarla (una sola vez: después ya no existe).
     */
    private void copyAfterburnerThermal() {
        for (String table : List.of("fe_equipment", "fe_ship_class")) {
            if (columnExists(table, "afterburner_signature") && columnExists(table, "afterburner_thermal")) {
                int n = jdbc.update("UPDATE " + table + " SET afterburner_thermal = afterburner_signature");
                log.info("Postquemadores: térmica copiada de la firma en {} ({} filas)", table, n);
            }
        }
    }

    /** {antiguo, nuevo}: estadísticas de modificador que cambian de nombre (después de pasar las columnas a VARCHAR). */
    private static final List<String[]> RENAMED_STATS = List.<String[]>of(
            new String[] { "EXPOSURE", "TRACKABILITY" });   // 0.0.2f: facilidad de fijación

    private void renameStats() {
        for (String table : MODIFIER_TABLES) {
            for (String[] r : RENAMED_STATS) {
                try {
                    int n = jdbc.update("UPDATE " + table + " SET stat = ? WHERE stat = ?", r[1], r[0]);
                    if (n > 0) {
                        log.info("Modificadores renombrados: {} filas {} → {} en {}", n, r[0], r[1], table);
                    }
                } catch (DataAccessException e) {
                    // tabla aún sin crear
                }
            }
        }
    }

    private void deleteRemovedStats() {
        for (String table : MODIFIER_TABLES) {
            for (String stat : REMOVED_STATS) {
                try {
                    int n = jdbc.update("DELETE FROM " + table + " WHERE stat = ?", stat);
                    if (n > 0) {
                        log.info("Modificadores retirados: {} filas {} de {}", n, stat, table);
                    }
                } catch (DataAccessException e) {
                    // tabla aún sin crear
                }
            }
        }
    }

    /**
     * 0.0.6m: sin espacio dinámico, lo que lo ocupaba (recursos sin espacio asignado ni aumento automático) se queda como
     * límite, redondeado al paso del reparto. Una sola vez: en el mismo arranque que borra auto_grow.
     */
    private void fixStorageLimits() {
        if (columnExists("fe_colony_stock", "auto_grow")) {
            int n = jdbc.update("UPDATE fe_colony_stock SET assigned = CEIL(amount / 10) * 10"
                    + " WHERE assigned = 0 AND auto_grow = FALSE AND amount > 0");
            log.info("Espacio dinámico pasado a límites: {} recursos", n);
        }
    }

    /** 0.0.6m: la reserva de agua de la colonia pasa a la línea del agua de su almacén. Antes de borrar water_reserve. */
    private void moveWaterReserve() {
        if (columnExists("fe_colony", "water_reserve") && columnExists("fe_colony_stock", "reserved")) {
            int n = jdbc.update("UPDATE fe_colony_stock s JOIN fe_colony c ON c.id = s.colony_id"
                    + " SET s.reserved = c.water_reserve WHERE s.resource_code = 'RES000' AND c.water_reserve > 0");
            log.info("Reservas de agua pasadas al almacén: {} colonias", n);
        }
    }

    private boolean columnExists(String table, String column) {
        Integer found = jdbc.queryForObject("SELECT COUNT(*) FROM information_schema.columns "
                + "WHERE table_schema = DATABASE() AND table_name = ? AND column_name = ?", Integer.class, table, column);
        return found != null && found > 0;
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
        dropUniqueKey("fe_ship_class_equipment", "ship_class_id", "equipment_id", "idx_fe_ship_class_equipment_class");
    }

    /** 0.0.6m: un distrito puede tener varios yacimientos de la misma familia; ahora la clave única es (distrito, cupo). */
    private void dropSourceKindUniqueKey() {
        dropUniqueKey("fe_district_source", "district_id", "kind_code", "idx_fe_district_source_district");
    }

    /** Quita la clave única de esas dos columnas; antes crea {@code index} sobre la primera, la de la clave ajena. */
    private void dropUniqueKey(String table, String owner, String other, String index) {
        List<String> keys = jdbc.queryForList(
                "SELECT index_name FROM information_schema.statistics WHERE table_schema = DATABASE() "
                        + "AND table_name = ? AND non_unique = 0 AND index_name <> 'PRIMARY' "
                        + "GROUP BY index_name HAVING SUM(column_name = ?) = 1 "
                        + "AND SUM(column_name = ?) = 1 AND COUNT(*) = 2",
                String.class, table, owner, other);
        if (keys.isEmpty()) {
            return;
        }
        jdbc.execute("CREATE INDEX IF NOT EXISTS " + index + " ON " + table + " (" + owner + ")");
        for (String key : keys) {
            jdbc.execute("ALTER TABLE " + table + " DROP INDEX `" + key.replace("`", "") + "`");
            log.info("Clave única retirada: {}.{}", table, key);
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
            "fe_district_size",                                         // 0.0.6m: los cupos los da el terreno
            "fe_weapon_range",                                          // 0.0.2d: la distancia ya no usa tabla de eficacia
            "fe_battle_acquisition",                                    // 0.0.2d: fijaciones por arma y canal (fe_battle_lock)
            "fe_damage_multiplier");                                    // 0.0.2f: matriz de eficacia entre clases, siempre vacía

    private void dropRemovedTables() {
        for (String table : REMOVED_TABLES) {
            if (table.startsWith("fe_")) {
                jdbc.execute("DROP TABLE IF EXISTS " + table);
            }
        }
    }

    /** 0.0.6m: tablas de porcentajes de los tamaños de distrito: sin sus filas, Hibernate puede leer las demás. */
    private static final List<String> REMOVED_WEIGHT_TABLES = List.of("SIZE_DISTRICT_SIZES", "PLANET_DIST_SIZES");

    private void deleteRemovedWeightTables() {
        try {
            for (String table : REMOVED_WEIGHT_TABLES) {
                int n = jdbc.update("DELETE FROM fe_place_weight WHERE weight_table = ?", table);
                if (n > 0) {
                    log.info("Porcentajes retirados: {} filas de {}", n, table);
                }
            }
        } catch (DataAccessException e) {
            // tabla aún sin crear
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
                dropForeignKeys(table, column);
                jdbc.execute("ALTER TABLE " + table + " DROP COLUMN " + column);
                log.info("Columna retirada: {}.{}", table, column);
            }
        }
    }

    /** Claves ajenas de la columna: hay que quitarlas antes de borrarla (MariaDB no la deja borrar con ellas). */
    private void dropForeignKeys(String table, String column) {
        List<String> keys = jdbc.queryForList("SELECT constraint_name FROM information_schema.key_column_usage "
                + "WHERE table_schema = DATABASE() AND table_name = ? AND column_name = ? "
                + "AND referenced_table_name IS NOT NULL", String.class, table, column);
        for (String key : keys) {
            jdbc.execute("ALTER TABLE " + table + " DROP FOREIGN KEY `" + key.replace("`", "") + "`");
        }
    }

    /**
     * 0.0.3f: comportamientos de orden que ya no existen. Sus órdenes las borra el seeder (OBSOLETE_ORDERS), pero si
     * alguna batalla aún las referencia se quedan: se pasan a STANDARD para que Hibernate pueda leerlas.
     */
    private static final List<String> REMOVED_BEHAVIORS = List.of("BARRAGE", "EFFECT", "ENERGY_TRANSFER", "STRIKE");

    private void neutralizeRemovedBehaviors() {
        try {
            for (String behavior : REMOVED_BEHAVIORS) {
                int n = jdbc.update("UPDATE fe_order_type SET behavior = 'STANDARD' WHERE behavior = ?", behavior);
                if (n > 0) {
                    log.info("Órdenes con comportamiento retirado {} pasadas a STANDARD: {}", behavior, n);
                }
            }
        } catch (DataAccessException e) {
            // tabla aún sin crear
        }
    }
}
