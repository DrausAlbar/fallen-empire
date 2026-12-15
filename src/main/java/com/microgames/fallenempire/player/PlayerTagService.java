package com.microgames.fallenempire.player;


import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

/**
 * Nombre, avatar y tema de los jugadores. El nombre es el de fe_player; el avatar y el tema los elige cada usuario en
 * su perfil de la web (user_profile.avatar_img y user_profile.theme, tabla de la web): aquí solo se leen, con SQL
 * directo, como login_token.
 */
@Service
public class PlayerTagService {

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
        return new PlayerTag(name, profile(userId).avatarIcon());
    }

    /** Avatar y tema del perfil de la web; los de por defecto si no tiene perfil o no se puede leer. */
    public WebProfile profile(Long userId) {
        if (userId == null) {
            return WebProfile.DEFAULT;
        }
        try {
            WebProfile p = jdbc.query("SELECT avatar_img, theme FROM user_profile WHERE id = ?",
                    rs -> rs.next() ? WebProfile.of(rs.getInt(1), rs.getInt(2)) : null, userId);
            return p == null ? WebProfile.DEFAULT : p;
        } catch (DataAccessException e) {
            return WebProfile.DEFAULT;   // sin la tabla de la web (otra BD, pruebas): los valores por defecto
        }
    }
}
