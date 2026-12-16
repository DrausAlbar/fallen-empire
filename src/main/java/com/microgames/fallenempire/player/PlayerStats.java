package com.microgames.fallenempire.player;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Historial de cada jugador: victorias y derrotas en batallas y en partidas. Una fila por jugador, con su userId de
 * la web como id (igual que fe_player). Solo cuentan los enfrentamientos entre jugadores, no las escaramuzas con el bot.
 */
@Entity
@Table(name = "fe_player_stats")
public class PlayerStats {

    @Id
    private Long id;

    @Column(nullable = false, columnDefinition = "INT NOT NULL DEFAULT 0")
    private int battlesWon;

    @Column(nullable = false, columnDefinition = "INT NOT NULL DEFAULT 0")
    private int battlesLost;

    @Column(nullable = false, columnDefinition = "INT NOT NULL DEFAULT 0")
    private int battlesDrawn;

    @Column(nullable = false, columnDefinition = "INT NOT NULL DEFAULT 0")
    private int gamesWon;

    @Column(nullable = false, columnDefinition = "INT NOT NULL DEFAULT 0")
    private int gamesLost;

    @Column(nullable = false, columnDefinition = "INT NOT NULL DEFAULT 0")
    private int gamesDrawn;

    protected PlayerStats() {
    }

    public PlayerStats(Long userId) {
        this.id = userId;
    }

    public void addBattleWin() { battlesWon++; }
    public void addBattleLoss() { battlesLost++; }
    public void addBattleDraw() { battlesDrawn++; }
    public void addGameWin() { gamesWon++; }
    public void addGameLoss() { gamesLost++; }
    public void addGameDraw() { gamesDrawn++; }

    public Long getId() { return id; }
    public int getBattlesWon() { return battlesWon; }
    public int getBattlesLost() { return battlesLost; }
    public int getBattlesDrawn() { return battlesDrawn; }
    public int getGamesWon() { return gamesWon; }
    public int getGamesLost() { return gamesLost; }
    public int getGamesDrawn() { return gamesDrawn; }
}
