package com.microgames.fallenempire.game.services;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Borra una partida entera (solo el personal): sus batallas con todo lo que cuelga de ellas, su galaxia y sus
 * jugadores. El historial de los jugadores (fe_player_stats) se conserva. Solo toca tablas fe_*.
 */
@Service
public class GameDeletionService {

    /** Grupos de todas las batallas de la partida. */
    private static final String STACKS = "SELECT st.id FROM fe_battle_stack st"
            + " JOIN fe_battle_side sd ON sd.id = st.side_id JOIN fe_battle b ON b.id = sd.battle_id WHERE b.game_id = ?";
    /** Bandos de todas las batallas de la partida. */
    private static final String SIDES = "SELECT sd.id FROM fe_battle_side sd"
            + " JOIN fe_battle b ON b.id = sd.battle_id WHERE b.game_id = ?";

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
        jdbc.update("DELETE FROM fe_galaxy WHERE game_id = ?", gameId);
        jdbc.update("DELETE FROM fe_game_player WHERE game_id = ?", gameId);
        jdbc.update("DELETE FROM fe_game WHERE id = ?", gameId);
        return true;
    }
}
