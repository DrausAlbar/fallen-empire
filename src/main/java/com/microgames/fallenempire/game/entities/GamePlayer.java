package com.microgames.fallenempire.game.entities;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

/** Un jugador dentro de una partida concreta. No existe operación de salida. */
@Entity
@Table(name = "fe_game_player",
       uniqueConstraints = @UniqueConstraint(columnNames = { "game_id", "user_id" }))
public class GamePlayer {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "game_id")
    private Game game;

    /** userId de la web (coincide con PlayerAccount.id). */
    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(nullable = false)
    private Instant joinedAt = Instant.now();

    public Long getId() { return id; }

    public Game getGame() { return game; }
    public void setGame(Game game) { this.game = game; }

    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }

    public Instant getJoinedAt() { return joinedAt; }
}
