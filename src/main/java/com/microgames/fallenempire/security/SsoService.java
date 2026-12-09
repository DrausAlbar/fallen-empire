package com.microgames.fallenempire.security;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Optional;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.microgames.fallenempire.player.PlayerAccountService;

/**
 * Canjea el token de un solo uso emitido por la web.
 * La tabla login_token es propiedad de la web; aquí solo se lee y se marca como usada,
 * con SQL directo para no mapear (ni alterar con ddl-auto) tablas ajenas.
 * Columnas esperadas: token_hash, user_id, username, expires_at_epoch, used.
 */
@Service
public class SsoService {

    private final JdbcTemplate jdbc;
    private final PlayerAccountService playerAccountService;

    public SsoService(JdbcTemplate jdbc, PlayerAccountService playerAccountService) {
        this.jdbc = jdbc;
        this.playerAccountService = playerAccountService;
    }

    @Transactional
    public Optional<GamePrincipal> consume(String rawToken) {
        String hash = sha256Hex(rawToken);
        long now = Instant.now().getEpochSecond();

        // Una sola operación atómica: solo uno puede pasar de used=0 a used=1.
        int updated = jdbc.update(
                "UPDATE login_token SET used = 1 WHERE token_hash = ? AND used = 0 AND expires_at_epoch > ?",
                hash, now);
        if (updated != 1) {
            return Optional.empty();
        }

GamePrincipal principal = jdbc.queryForObject(
        "SELECT user_id, username, authority_name FROM login_token WHERE token_hash = ?",
        (rs, rowNum) -> new GamePrincipal(rs.getLong("user_id"), rs.getString("username"),
                rs.getString("authority_name")),
        hash);

        playerAccountService.registerLogin(principal.getUserId(), principal.getUsername());
        return Optional.of(principal);
    }

    private static String sha256Hex(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
