package com.microgames.fallenempire.game.engine;

import com.microgames.fallenempire.game.entities.Game;
import com.microgames.fallenempire.game.entities.GamePlayer;

import jakarta.persistence.Column;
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

/** Un suceso del registro de un imperio: informes y avisos al jugador (docs/plan-colonias.md 3.4). */
@Entity
@Table(name = "fe_empire_log")
public class EmpireLogEntry {

    public static final int MAX_TITLE = 80;
    public static final int MAX_TEXT = 500;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "game_id", nullable = false)
    private Game game;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "player_id", nullable = false)
    private GamePlayer player;

    @Column(nullable = false)
    private long atGameSeconds;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16, columnDefinition = "VARCHAR(16) NOT NULL DEFAULT 'REPORT'")
    private LogKind kind = LogKind.REPORT;

    @Column(nullable = false, length = MAX_TITLE)
    private String title;

    @Column(nullable = false, length = MAX_TEXT)
    private String text;

    /** Si el jugador ya lo ha visto (al abrir el registro). */
    @Column(nullable = false)
    private boolean seen;

    protected EmpireLogEntry() {
    }

    public EmpireLogEntry(Game game, GamePlayer player, long atGameSeconds, LogKind kind, String title, String text) {
        this.game = game;
        this.player = player;
        this.atGameSeconds = atGameSeconds;
        this.kind = kind;
        this.title = cut(title, MAX_TITLE);
        this.text = cut(text == null ? "" : text, MAX_TEXT);
    }

    private static String cut(String s, int max) {
        return s.length() > max ? s.substring(0, max) : s;
    }

    public Long getId() { return id; }
    public Game getGame() { return game; }
    public GamePlayer getPlayer() { return player; }
    public long getAtGameSeconds() { return atGameSeconds; }
    public LogKind getKind() { return kind; }
    public String getTitle() { return title; }
    public String getText() { return text; }
    public boolean isSeen() { return seen; }
    public void setSeen(boolean seen) { this.seen = seen; }
}