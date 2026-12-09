package com.microgames.fallenempire.map;

import java.time.Instant;

import com.microgames.fallenempire.game.entities.Game;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;

/**
 * Mapa completo de una partida. Hay exactamente una galaxia por partida.
 * Es dato estático: se genera al crear la partida y no cambia después.
 * El estado que cambia (colonias, control) va en otras entidades.
 */
@Entity
@Table(name = "fe_galaxy")
public class Galaxy {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "game_id", nullable = false, unique = true)
    private Game game;

    /** Semilla del generador: permite reproducir el mismo mapa. */
    @Column(nullable = false)
    private long seed;

    /** Dimensiones del plano en unidades de mapa (las coordenadas de sectores y sistemas caen dentro). */
    @Column(nullable = false)
    private int width;

    @Column(nullable = false)
    private int height;

    @Column(nullable = false)
    private Instant generatedAt = Instant.now();

    protected Galaxy() {
    }

    public Galaxy(Game game, long seed, int width, int height) {
        this.game = game;
        this.seed = seed;
        this.width = width;
        this.height = height;
    }

    public Long getId() { return id; }
    public Game getGame() { return game; }
    public long getSeed() { return seed; }
    public int getWidth() { return width; }
    public int getHeight() { return height; }
    public Instant getGeneratedAt() { return generatedAt; }
}