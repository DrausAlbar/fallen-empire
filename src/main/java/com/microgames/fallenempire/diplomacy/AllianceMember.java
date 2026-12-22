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

import com.microgames.fallenempire.game.entities.GamePlayer;

/**
 * Un jugador en una alianza: invitado, miembro o saliendo (sigue contando hasta {@code endsAtGameSeconds}, el aviso).
 */
@Entity
@Table(name = "fe_alliance_member")
public class AllianceMember {

    public enum Status { INVITED, MEMBER, LEAVING }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "alliance_id", nullable = false)
    private Alliance alliance;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "player_id", nullable = false)
    private GamePlayer player;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, columnDefinition = "VARCHAR(10) NOT NULL")
    private Status status = Status.INVITED;

    @Column(name = "since_game_seconds", nullable = false)
    private long sinceGameSeconds;

    @Column(name = "ends_at_game_seconds", nullable = false)
    private long endsAtGameSeconds;

    protected AllianceMember() {
    }

    public AllianceMember(Alliance alliance, GamePlayer player, Status status, long now) {
        this.alliance = alliance;
        this.player = player;
        this.status = status;
        this.sinceGameSeconds = now;
    }

    /** Si cuenta como miembro en ese momento. */
    public boolean counts(long now) {
        return status == Status.MEMBER || (status == Status.LEAVING && now < endsAtGameSeconds);
    }

    public void join(long now) {
        this.status = Status.MEMBER;
        this.sinceGameSeconds = now;
    }

    public void leave(long endsAt) {
        this.status = Status.LEAVING;
        this.endsAtGameSeconds = endsAt;
    }

    public Long getId() { return id; }
    public Alliance getAlliance() { return alliance; }
    public GamePlayer getPlayer() { return player; }
    public Status getStatus() { return status; }
    public long getSinceGameSeconds() { return sinceGameSeconds; }
    public long getEndsAtGameSeconds() { return endsAtGameSeconds; }
}