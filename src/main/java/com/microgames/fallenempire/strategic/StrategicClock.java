package com.microgames.fallenempire.strategic;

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

/** Estado del motor estratégico de una partida de colonias: cuántos pulsos lleva hechos. */
@Entity
@Table(name = "fe_strategic_clock")
public class StrategicClock {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "game_id", nullable = false, unique = true)
    private Game game;

    @Column(nullable = false)
    private long pulsesDone;

    protected StrategicClock() {
    }

    public StrategicClock(Game game) {
        this.game = game;
    }

    public Long getId() { return id; }
    public Game getGame() { return game; }
    public long getPulsesDone() { return pulsesDone; }
    public void setPulsesDone(long pulsesDone) { this.pulsesDone = pulsesDone; }
}