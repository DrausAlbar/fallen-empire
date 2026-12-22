package com.microgames.fallenempire.warfare;

import java.util.Arrays;
import java.util.Set;
import java.util.TreeSet;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import com.microgames.fallenempire.game.entities.Game;
import com.microgames.fallenempire.map.StarSystem;

/**
 * Encuentro entre flotas hostiles en un sistema (docs/plan-colonias.md 7.1). Abierto mientras {@code endedAtGameSeconds}
 * es 0. Sus rondas de combate llegan con 7.2.
 */
@Entity
@Table(name = "fe_encounter")
public class Encounter {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "game_id", nullable = false)
    private Game game;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "system_id", nullable = false)
    private StarSystem system;

    @Column(nullable = false)
    private long startedAtGameSeconds;

    /** 0 = abierto. */
    @Column(nullable = false)
    private long endedAtGameSeconds;

    /** Jugadores (GamePlayer) con flotas en él: "3,7". */
    @Column(nullable = false, length = 200)
    private String owners = "";

    /** Rondas de combate resueltas (paso 7.2). */
    @Column(nullable = false, columnDefinition = "INT NOT NULL DEFAULT 0")
    private int rounds;

    protected Encounter() {
    }

    public Encounter(Game game, StarSystem system, long startedAt, String owners) {
        this.game = game;
        this.system = system;
        this.startedAtGameSeconds = startedAt;
        this.owners = owners;
    }

    public boolean open() {
        return endedAtGameSeconds == 0;
    }

    public void end(long at) {
        this.endedAtGameSeconds = Math.max(1, at);
    }

    public Set<Long> ownerIds() {
        Set<Long> out = new TreeSet<>();
        if (!owners.isBlank()) {
            Arrays.stream(owners.split(",")).map(String::trim).filter(s -> !s.isEmpty()).map(Long::valueOf)
                    .forEach(out::add);
        }
        return out;
    }

    public Long getId() { return id; }
    public Game getGame() { return game; }
    public StarSystem getSystem() { return system; }
    public long getStartedAtGameSeconds() { return startedAtGameSeconds; }
    public long getEndedAtGameSeconds() { return endedAtGameSeconds; }
    public String getOwners() { return owners; }
    public void setOwners(String owners) { this.owners = owners; }
    public int getRounds() { return rounds; }
    public void addRound() { this.rounds++; }
}