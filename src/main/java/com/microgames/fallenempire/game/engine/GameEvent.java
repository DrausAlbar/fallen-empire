package com.microgames.fallenempire.game.engine;

import com.microgames.fallenempire.game.entities.Game;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/**
 * Algo que pasa en un instante concreto de una partida de colonias (fin de una construcción, llegada de una flota,
 * siguiente ronda de un combate…). Se ejecutan en orden de instante y, a igual instante, de id; al ejecutarse se
 * borran. Lo ejecuta el manejador de su tipo ({@link GameEventHandler}).
 */
@Entity
@Table(name = "fe_game_event", indexes = @Index(name = "ix_fe_game_event_due", columnList = "game_id, at_game_seconds"))
public class GameEvent {

    public static final int MAX_TYPE = 40;
    public static final int MAX_DATA = 255;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "game_id", nullable = false)
    private Game game;

    /** Segundo de juego en que ocurre. */
    @Column(name = "at_game_seconds", nullable = false)
    private long atGameSeconds;

    /** Tipo: decide su manejador. */
    @Column(nullable = false, length = MAX_TYPE)
    private String type;

    /** Id de lo que afecta (una colonia, una flota…), según el tipo. */
    private Long refId;

    /** Datos extra, según el tipo. */
    @Column(nullable = false, length = MAX_DATA)
    private String data = "";

    @Column(nullable = false)
    private long createdAtGameSeconds;

    protected GameEvent() {
    }

    public GameEvent(Game game, long atGameSeconds, String type, Long refId, String data, long createdAtGameSeconds) {
        this.game = game;
        this.atGameSeconds = atGameSeconds;
        this.type = type;
        this.refId = refId;
        this.data = data == null ? "" : data;
        this.createdAtGameSeconds = createdAtGameSeconds;
    }

    public Long getId() { return id; }
    public Game getGame() { return game; }
    public long getAtGameSeconds() { return atGameSeconds; }
    public String getType() { return type; }
    public Long getRefId() { return refId; }
    public String getData() { return data; }
    public long getCreatedAtGameSeconds() { return createdAtGameSeconds; }
}