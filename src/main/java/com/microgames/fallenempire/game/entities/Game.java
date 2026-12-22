package com.microgames.fallenempire.game.entities;

import java.time.Duration;
import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import com.microgames.fallenempire.battle.core.ObjectiveSettings;
import com.microgames.fallenempire.game.rules.ColonyRules;

/**
 * Una partida, con su propio reloj de juego.
 *
 * tiempoJuego = clockGameSeconds + (ahora - clockRealAt) * speedFactor
 * Al cambiar la velocidad se vuelve a anclar, así el tiempo acumulado no se rompe.
 * Los eventos futuros deben guardarse en segundos de juego, no en fecha real.
 */
@Entity
@Table(name = "fe_game")
public class Game {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 60)
    private String name;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "game_type_id")
    private GameType gameType;

    /** userId de la web (el juego no conoce las entidades de usuario). */
    @Column(name = "created_by_id", nullable = false)
    private Long createdById;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private GameStatus status = GameStatus.LOBBY;

    @Column(nullable = false)
    private int maxPlayers;

    /**
     * Reglas del objetivo de sus batallas: las del tipo de partida al crearla (aquí irán las opciones elegidas al
     * crear); cada batalla las copia al empezar.
     */
    @Embedded
    private ObjectiveSettings objective = ObjectiveSettings.standard();

    /** Reglas de colonias de la partida: las de su tipo con las opciones elegidas al crearla. */
    @Embedded
    private ColonyRules colony = ColonyRules.none();

    @Column(nullable = false)
    private double speedFactor = 1.0;

    @Column(nullable = false)
    private Instant createdAt = Instant.now();

    @Column(nullable = false)
    private Instant startsAt = Instant.now();

    @Column
    private Instant finishedAt;

    /** Ganador de la partida (userId); null mientras no termine o si no tiene ganador. */
    @Column
    private Long winnerUserId;

    @Column(nullable = false)
    private long clockGameSeconds = 0;

    @Column(nullable = false)
    private Instant clockRealAt = Instant.now();

    // ---------- Reloj ----------

    public long currentGameSeconds(Instant now) {
        if (status != GameStatus.RUNNING) {
            return clockGameSeconds;
        }
        long realMillis = Math.max(0, Duration.between(clockRealAt, now).toMillis());
        return clockGameSeconds + (long) (realMillis / 1000.0 * speedFactor);
    }

    public void start(Instant now) {
        this.status = GameStatus.RUNNING;
        this.clockGameSeconds = 0;
        this.clockRealAt = now;
    }

    public void changeSpeed(double newFactor, Instant now) {
        this.clockGameSeconds = currentGameSeconds(now);
        this.clockRealAt = now;
        this.speedFactor = newFactor;
    }

    public void finish(Instant now) {
        this.clockGameSeconds = currentGameSeconds(now);
        this.clockRealAt = now;
        this.finishedAt = now;
        this.status = GameStatus.FINISHED;
    }

    public Instant realInstantAt(long targetGameSeconds, Instant now) {
        long remaining = targetGameSeconds - currentGameSeconds(now);
        if (remaining <= 0) {
            return now;
        }
        return now.plusMillis((long) (remaining * 1000 / speedFactor));
    }

    // ---------- Getters y setters ----------

    public Long getId() { return id; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public GameType getGameType() { return gameType; }
    public void setGameType(GameType gameType) { this.gameType = gameType; }
    public ObjectiveSettings getObjective() { return objective; }
    public void setObjective(ObjectiveSettings objective) { this.objective = objective; }
    public ColonyRules getColony() { return colony; }
    public void setColony(ColonyRules colony) { this.colony = colony; }

    public Long getCreatedById() { return createdById; }
    public void setCreatedById(Long createdById) { this.createdById = createdById; }

    public GameStatus getStatus() { return status; }
    public void setStatus(GameStatus status) { this.status = status; }

    public int getMaxPlayers() { return maxPlayers; }
    public void setMaxPlayers(int maxPlayers) { this.maxPlayers = maxPlayers; }

    public double getSpeedFactor() { return speedFactor; }
    public void setSpeedFactor(double speedFactor) { this.speedFactor = speedFactor; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }

    public Instant getStartsAt() { return startsAt; }
    public void setStartsAt(Instant startsAt) { this.startsAt = startsAt; }

    public Instant getFinishedAt() { return finishedAt; }
    public Long getWinnerUserId() { return winnerUserId; }
    public void setWinnerUserId(Long winnerUserId) { this.winnerUserId = winnerUserId; }

    public long getClockGameSeconds() { return clockGameSeconds; }
    public Instant getClockRealAt() { return clockRealAt; }
    public void setClockRealAt(Instant clockRealAt) { this.clockRealAt = clockRealAt; }
}
