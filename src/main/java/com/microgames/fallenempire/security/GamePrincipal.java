package com.microgames.fallenempire.security;

import java.io.Serializable;

/**
 * Identidad del jugador dentro del juego: solo el id de usuario de la web y su
 * nombre.
 */
public class GamePrincipal implements Serializable {

    private static final long serialVersionUID = 1L;

    private final Long userId;
    private final String username;

    private final String authorityName;

    public GamePrincipal(Long userId, String username, String authorityName) {
        this.userId = userId;
        this.username = username;
        this.authorityName = authorityName;
    }

    public String getAuthorityName() {
        return authorityName;
    }

    /** Moderadores y masters. Sesiones antiguas (sin rol) devuelven false. */
    public boolean isStaff() {
        return "ROLE_MODERATOR".equals(authorityName) || "ROLE_MASTER".equals(authorityName);
    }

    public Long getUserId() {
        return userId;
    }

    public String getUsername() {
        return username;
    }
}
