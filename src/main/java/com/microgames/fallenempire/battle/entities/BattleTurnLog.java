package com.microgames.fallenempire.battle.entities;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Lob;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

/**
 * Informe de cada turno resuelto.
 */
@Entity
@Table(name = "fe_battle_turn_log",
       uniqueConstraints = @UniqueConstraint(columnNames = { "battle_id", "turn_number" }))
public class BattleTurnLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "battle_id")
    private Battle battle;

    @Column(name = "turn_number", nullable = false)
    private int turnNumber;

    @Column(nullable = false)
    private long gameSeconds;

    /** Informe del turno (JSON). */
    @Lob
    @Column(columnDefinition = "TEXT", nullable = false)
    private String summary;

    public Long getId() { return id; }
    public Battle getBattle() { return battle; }
    public void setBattle(Battle battle) { this.battle = battle; }
    public int getTurnNumber() { return turnNumber; }
    public void setTurnNumber(int turnNumber) { this.turnNumber = turnNumber; }
    public long getGameSeconds() { return gameSeconds; }
    public void setGameSeconds(long gameSeconds) { this.gameSeconds = gameSeconds; }
    public String getSummary() { return summary; }
    public void setSummary(String summary) { this.summary = summary; }
}
