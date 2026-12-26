package com.microgames.fallenempire.game.services;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Borra una partida entera (solo el personal): sus batallas con todo lo que cuelga de ellas, su motor estratégico
 * (eventos, reloj del pulso y registro de los imperios), sus imperios y colonias,
 * su galaxia (sectores,
 * sistemas, rutas, planetas, distritos, fuentes, rasgos y bases estelares) y sus jugadores. El historial de los
 * jugadores (fe_player_stats) se conserva. Solo toca tablas fe_*. Las tablas de los paquetes map y colony que
 * cuelgan de una partida las vigila GameDeletionCoverageTest.
 */
@Service
public class GameDeletionService {

    /** Grupos de todas las batallas de la partida. */
    private static final String STACKS = "SELECT st.id FROM fe_battle_stack st"
            + " JOIN fe_battle_side sd ON sd.id = st.side_id JOIN fe_battle b ON b.id = sd.battle_id WHERE b.game_id = ?";
    /** Bandos de todas las batallas de la partida. */
    private static final String SIDES = "SELECT sd.id FROM fe_battle_side sd"
            + " JOIN fe_battle b ON b.id = sd.battle_id WHERE b.game_id = ?";
    /** Galaxia de la partida. */
    private static final String GALAXY = "SELECT g.id FROM fe_galaxy g WHERE g.game_id = ?";

    private final JdbcTemplate jdbc;

    public GameDeletionService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** @return false si la partida no existe */
    @Transactional
    public boolean delete(long gameId) {
        // bloquea la fila: el tic no puede estar procesando la partida a la vez
        if (jdbc.queryForList("SELECT id FROM fe_game WHERE id = ? FOR UPDATE", Long.class, gameId).isEmpty()) {
            return false;
        }
        jdbc.update("DELETE FROM fe_battle_lock WHERE attacker_stack_id IN (" + STACKS + ") OR target_stack_id IN (" + STACKS + ")",
                gameId, gameId);
        jdbc.update("DELETE FROM fe_battle_cooldown WHERE stack_id IN (" + STACKS + ")", gameId);
        jdbc.update("DELETE FROM fe_battle_order WHERE stack_id IN (" + STACKS + ") OR target_stack_id IN (" + STACKS + ")",
                gameId, gameId);
        jdbc.update("DELETE FROM fe_battle_modifier WHERE side_id IN (" + SIDES + ") OR stack_id IN (" + STACKS + ")",
                gameId, gameId);
        jdbc.update("DELETE FROM fe_battle_visibility WHERE observer_side_id IN (" + SIDES + ") OR target_stack_id IN (" + STACKS + ")",
                gameId, gameId);
        jdbc.update("DELETE FROM fe_battle_contact WHERE observer_side_id IN (" + SIDES + ")", gameId);
        jdbc.update("DELETE FROM fe_battle_ghost WHERE observer_side_id IN (" + SIDES + ")", gameId);
        jdbc.update("DELETE st FROM fe_battle_stack st JOIN fe_battle_side sd ON sd.id = st.side_id"
                + " JOIN fe_battle b ON b.id = sd.battle_id WHERE b.game_id = ?", gameId);
        jdbc.update("DELETE sd FROM fe_battle_side sd JOIN fe_battle b ON b.id = sd.battle_id WHERE b.game_id = ?", gameId);
        jdbc.update("DELETE l FROM fe_battle_turn_log l JOIN fe_battle b ON b.id = l.battle_id WHERE b.game_id = ?", gameId);
        jdbc.update("DELETE FROM fe_battle WHERE game_id = ?", gameId);
        jdbc.update("DELETE FROM fe_game_event WHERE game_id = ?", gameId);
        jdbc.update("DELETE FROM fe_strategic_clock WHERE game_id = ?", gameId);
        jdbc.update("DELETE FROM fe_empire_log WHERE game_id = ?", gameId);
        deleteEmpires(gameId);
        deleteGalaxy(gameId);
        jdbc.update("DELETE FROM fe_game_player WHERE game_id = ?", gameId);
        jdbc.update("DELETE FROM fe_game WHERE id = ?", gameId);
        return true;
    }

    /**
     * Imperios y colonias, con sus edificios, obras y almacenes (antes que la galaxia y los jugadores, a los que
     * apuntan; las subcolonias primero).
     */
    private void deleteEmpires(long gameId) {
        jdbc.update("DELETE m FROM fe_alliance_member m JOIN fe_alliance a ON a.id = m.alliance_id WHERE a.game_id = ?",
                gameId);
        jdbc.update("DELETE FROM fe_alliance WHERE game_id = ?", gameId);
        jdbc.update("DELETE FROM fe_treaty WHERE game_id = ?", gameId);
        jdbc.update("DELETE FROM fe_encounter WHERE game_id = ?", gameId);
        jdbc.update("DELETE FROM fe_logistics_order WHERE game_id = ?", gameId);
        jdbc.update("DELETE FROM fe_trade_route WHERE game_id = ?", gameId);
        jdbc.update("DELETE s FROM fe_map_fleet_ship s JOIN fe_map_fleet f ON f.id = s.fleet_id WHERE f.game_id = ?",
                gameId);
        jdbc.update("DELETE FROM fe_map_fleet WHERE game_id = ?", gameId);
        jdbc.update("DELETE FROM fe_ship_order WHERE game_id = ?", gameId);
        jdbc.update("DELETE b FROM fe_colony_building b JOIN fe_colony c ON c.id = b.colony_id WHERE c.game_id = ?",
                gameId);
        jdbc.update("DELETE q FROM fe_colony_construction q JOIN fe_colony c ON c.id = q.colony_id WHERE c.game_id = ?",
                gameId);
        jdbc.update("DELETE s FROM fe_colony_stock s JOIN fe_colony c ON c.id = s.colony_id WHERE c.game_id = ?",
                gameId);
        jdbc.update("DELETE FROM fe_colony WHERE parent_id IS NOT NULL AND game_id = ?", gameId);
        jdbc.update("DELETE FROM fe_colony WHERE game_id = ?", gameId);
        jdbc.update("DELETE FROM fe_empire WHERE game_id = ?", gameId);
    }

    /** La galaxia con todo lo que cuelga de ella, de las hojas a la raíz (las lunas antes que sus planetas). */
    private void deleteGalaxy(long gameId) {
        jdbc.update("DELETE FROM fe_system_base WHERE system_id IN (SELECT id FROM fe_star_system WHERE galaxy_id IN ("
                + GALAXY + "))", gameId);
        jdbc.update("DELETE s FROM fe_district_source s JOIN fe_planet_district d ON d.id = s.district_id"
                + " JOIN fe_planet p ON p.id = d.planet_id WHERE p.galaxy_id IN (" + GALAXY + ")", gameId);
        jdbc.update("DELETE d FROM fe_planet_district d JOIN fe_planet p ON p.id = d.planet_id"
                + " WHERE p.galaxy_id IN (" + GALAXY + ")", gameId);
        jdbc.update("DELETE t FROM fe_planet_trait t JOIN fe_planet p ON p.id = t.planet_id"
                + " WHERE p.galaxy_id IN (" + GALAXY + ")", gameId);
        jdbc.update("DELETE FROM fe_planet WHERE parent_id IS NOT NULL AND galaxy_id IN (" + GALAXY + ")", gameId);
        jdbc.update("DELETE FROM fe_planet WHERE galaxy_id IN (" + GALAXY + ")", gameId);
        jdbc.update("DELETE FROM fe_hyperlane WHERE galaxy_id IN (" + GALAXY + ")", gameId);
        jdbc.update("DELETE FROM fe_star_system WHERE galaxy_id IN (" + GALAXY + ")", gameId);
        jdbc.update("DELETE FROM fe_sector WHERE galaxy_id IN (" + GALAXY + ")", gameId);
        jdbc.update("DELETE FROM fe_galaxy WHERE game_id = ?", gameId);
    }
}
