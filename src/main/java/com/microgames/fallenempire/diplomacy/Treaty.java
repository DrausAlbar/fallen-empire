package com.microgames.fallenempire.diplomacy;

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

import com.microgames.fallenempire.diplomacy.rules.TreatyType;
import com.microgames.fallenempire.game.entities.Game;
import com.microgames.fallenempire.game.entities.GamePlayer;

/**
 * Un tratado entre dos jugadores de una partida (docs/plan-colonias.md P14b). Propuesto por uno, vale cuando lo acepta
 * el otro (la guerra, desde {@code activeFromGameSeconds}, tras el aviso). Al romperse queda {@link Status#ENDING}
 * hasta {@code endsAtGameSeconds}; la no agresión acaba sola en esa fecha. En el protectorado, {@code playerA} es el
 * protector.
 */
@Entity
@Table(name = "fe_treaty")
public class Treaty {

    public enum Status { PROPOSED, ACTIVE, ENDING, ENDED }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "game_id", nullable = false)
    private Game game;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "player_a_id", nullable = false)
    private GamePlayer playerA;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "player_b_id", nullable = false)
    private GamePlayer playerB;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, columnDefinition = "VARCHAR(20) NOT NULL")
    private TreatyType type;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, columnDefinition = "VARCHAR(12) NOT NULL")
    private Status status = Status.PROPOSED;

    /** Quién lo propuso (o declaró la guerra, o lo rompió): id de jugador. */
    @Column(name = "proposed_by", nullable = false)
    private long proposedBy;

    @Column(name = "proposed_at_game_seconds", nullable = false)
    private long proposedAtGameSeconds;

    @Column(name = "active_from_game_seconds", nullable = false)
    private long activeFromGameSeconds;

    /** Fin (no agresión) o fin del aviso al romperse; 0 = sin fin. */
    @Column(name = "ends_at_game_seconds", nullable = false)
    private long endsAtGameSeconds;

    /** Ciclos de la no agresión. */
    @Column(nullable = false)
    private int cycles;

    /** % de impuestos del vasallo para el protector. */
    @Column(name = "tribute_percent", nullable = false)
    private int tributePercent;

    /** Si ya se avisó de que la guerra ha empezado. */
    @Column(nullable = false)
    private boolean announced;

    protected Treaty() {
    }

    public Treaty(Game game, GamePlayer playerA, GamePlayer playerB, TreatyType type, long proposedBy, long now) {
        this.game = game;
        this.playerA = playerA;
        this.playerB = playerB;
        this.type = type;
        this.proposedBy = proposedBy;
        this.proposedAtGameSeconds = now;
    }

    /** Si vale en ese momento. */
    public boolean inForce(long now) {
        if (status == Status.ACTIVE) {
            return activeFromGameSeconds <= now && (endsAtGameSeconds == 0 || now < endsAtGameSeconds);
        }
        return status == Status.ENDING && activeFromGameSeconds <= now && now < endsAtGameSeconds;
    }

    /** Si une a esos dos jugadores (en cualquier orden). */
    public boolean between(long a, long b) {
        long x = playerA.getId();
        long y = playerB.getId();
        return (x == a && y == b) || (x == b && y == a);
    }

    /** El otro jugador del tratado. */
    public GamePlayer other(long playerId) {
        return playerA.getId() == playerId ? playerB : playerA;
    }

    public void activate(long from, long endsAt) {
        this.status = Status.ACTIVE;
        this.activeFromGameSeconds = from;
        this.endsAtGameSeconds = endsAt;
    }

    public void breakOff(long by, long endsAt) {
        this.status = Status.ENDING;
        this.proposedBy = by;
        this.endsAtGameSeconds = endsAt;
    }

    public void end() {
        this.status = Status.ENDED;
    }

    public Long getId() { return id; }
    public Game getGame() { return game; }
    public GamePlayer getPlayerA() { return playerA; }
    public GamePlayer getPlayerB() { return playerB; }
    public TreatyType getType() { return type; }
    public Status getStatus() { return status; }
    public long getProposedBy() { return proposedBy; }
    public long getProposedAtGameSeconds() { return proposedAtGameSeconds; }
    public long getActiveFromGameSeconds() { return activeFromGameSeconds; }
    public long getEndsAtGameSeconds() { return endsAtGameSeconds; }
    public int getCycles() { return cycles; }
    public void setCycles(int cycles) { this.cycles = cycles; }
    public int getTributePercent() { return tributePercent; }
    public void setTributePercent(int tributePercent) { this.tributePercent = tributePercent; }
    public boolean isAnnounced() { return announced; }
    public void setAnnounced(boolean announced) { this.announced = announced; }
}