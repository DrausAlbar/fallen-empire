package com.microgames.fallenempire.diplomacy;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import com.microgames.fallenempire.diplomacy.rules.DiplomacyRules;
import com.microgames.fallenempire.game.entities.Game;
import com.microgames.fallenempire.game.entities.GamePlayer;

/**
 * Alianza de jugadores dentro de una partida (docs/plan-colonias.md P14b): sus miembros no se combaten, comparten
 * visión, tienen paso libre, se defienden y ganan juntos. Con {@code freeTreaties} cada miembro firma sus tratados;
 * sin ellos los firma el líder por todos.
 */
@Entity
@Table(name = "fe_alliance")
public class Alliance {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "game_id", nullable = false)
    private Game game;

    @Column(nullable = false, length = DiplomacyRules.MAX_ALLIANCE_NAME)
    private String name;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "leader_id", nullable = false)
    private GamePlayer leader;

    @Column(name = "free_treaties", nullable = false)
    private boolean freeTreaties = true;

    @Column(name = "created_at_game_seconds", nullable = false)
    private long createdAtGameSeconds;

    protected Alliance() {
    }

    public Alliance(Game game, String name, GamePlayer leader, boolean freeTreaties, long now) {
        this.game = game;
        this.name = name;
        this.leader = leader;
        this.freeTreaties = freeTreaties;
        this.createdAtGameSeconds = now;
    }

    public Long getId() { return id; }
    public Game getGame() { return game; }
    public String getName() { return name; }
    public GamePlayer getLeader() { return leader; }
    public void setLeader(GamePlayer leader) { this.leader = leader; }
    public boolean isFreeTreaties() { return freeTreaties; }
    public void setFreeTreaties(boolean freeTreaties) { this.freeTreaties = freeTreaties; }
    public long getCreatedAtGameSeconds() { return createdAtGameSeconds; }
}