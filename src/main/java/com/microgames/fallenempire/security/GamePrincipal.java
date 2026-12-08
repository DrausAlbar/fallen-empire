package com.microgames.fallenempire.security;

import java.io.Serializable;

/** Identidad del jugador dentro del juego: solo el id de usuario de la web y su nombre. */
public class GamePrincipal implements Serializable {

    private static final long serialVersionUID = 1L;

    private final Long userId;
    private final String username;

    public GamePrincipal(Long userId, String username) {
        this.userId = userId;
        this.username = username;
    }

    public Long getUserId() {
        return userId;
    }

    public String getUsername() {
        return username;
    }
}
