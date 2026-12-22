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

    /** Última vez que el jugador abrió una página de la partida (paso 9.4: inactividad); null = nunca. */
    @Column(name = "last_seen_at")
    private Instant lastSeenAt;

    /** Batallas ganadas en una partida de pruebas de batalla. */
    @Column(nullable = false, columnDefinition = "INT NOT NULL DEFAULT 0")
    private int battleWins = 0;

    public Long getId() { return id; }

    public Game getGame() { return game; }
    public void setGame(Game game) { this.game = game; }

    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }

    public Instant getJoinedAt() { return joinedAt; }
    public Instant getLastSeenAt() { return lastSeenAt; }
    public void setLastSeenAt(Instant lastSeenAt) { this.lastSeenAt = lastSeenAt; }

    public int getBattleWins() { return battleWins; }
    public void setBattleWins(int battleWins) { this.battleWins = battleWins; }
}
