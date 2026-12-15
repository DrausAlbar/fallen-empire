package com.microgames.fallenempire.player;

import java.util.Map;

import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

/**
 * Nombre y avatar de los jugadores. El nombre es el de fe_player; el avatar lo elige cada usuario en su perfil de la
 * web (user_profile.avatar_img, tabla de la web): aquí solo se lee, con SQL directo, como login_token.
 */
@Service
public class PlayerTagService {

    /** Iconos de los avatares de la web (ProfileOptions.AVATARS de MicroGames), por id. */
    private static final Map<Integer, String> AVATAR_ICONS = Map.of(
            1, "fa-user-astronaut",
            2, "fa-rocket",
            3, "fa-robot",
            4, "fa-ghost",
            5, "fa-dragon",
            6, "fa-cat",
            7, "fa-chess-knight",
            8, "fa-dice-d20");
    private static final String DEFAULT_ICON = "fa-user-astronaut";

    public static final PlayerTag BOT = new PlayerTag("Bot", "fa-microchip");

    private final PlayerAccountRepository players;
    private final JdbcTemplate jdbc;

    public PlayerTagService(PlayerAccountRepository players, JdbcTemplate jdbc) {
        this.players = players;
        this.jdbc = jdbc;
    }

    /** Jugador del bando (userId null = el bot). */
    public PlayerTag tag(Long userId) {
        if (userId == null) {
            return BOT;
        }
        String name = players.findById(userId).map(PlayerAccount::getUsername).orElse("Jugador " + userId);
        return new PlayerTag(name, avatarIcon(userId));
    }

    private String avatarIcon(Long userId) {
        try {
            Integer avatar = jdbc.query("SELECT avatar_img FROM user_profile WHERE id = ?",
                    rs -> rs.next() ? rs.getInt(1) : null, userId);
            return avatar == null ? DEFAULT_ICON : AVATAR_ICONS.getOrDefault(avatar, DEFAULT_ICON);
        } catch (DataAccessException e) {
            return DEFAULT_ICON;   // sin la tabla de la web (otra BD, pruebas): el avatar por defecto
        }
    }
}
