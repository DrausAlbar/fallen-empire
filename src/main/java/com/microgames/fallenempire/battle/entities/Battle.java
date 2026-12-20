package com.microgames.fallenempire.battle.entities;

import com.microgames.fallenempire.battle.objective.ObjectiveSettings;
import com.microgames.fallenempire.game.entities.Game;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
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

/**
 * Una batalla dentro de una partida.
 */
@Entity
@Table(name = "fe_battle")
public class Battle {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "game_id")
    private Game game;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private BattleGoal goal = BattleGoal.OPEN_BATTLE;

    /** Reglas del objetivo, copiadas de la partida al crear la batalla (battle/objective). */
    @Embedded
    private ObjectiveSettings objective = ObjectiveSettings.standard();

    /** Nombre del lugar de la batalla ("Sector Ardent"); null en las batallas anteriores. */
    @Column(length = 60)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private BattleStatus status = BattleStatus.ACTIVE;

    /** Semilla del azar: misma semilla + mismas órdenes = misma batalla. */
    @Column(nullable = false)
    private long seed;

    @Column(nullable = false)
    private int turnNumber = 0;

    /** 15 min de juego. */
    @Column(nullable = false)
    private int turnDurationSeconds = 900;

    @Column(nullable = false)
    private int strategyEveryTurns = 4;

    @Column(nullable = false)
    private long startedAtGameSeconds;

    /** En segundos de juego, igual que el reloj de la partida. */
    @Column(nullable = false)
    private long nextTurnAtGameSeconds;

    @Enumerated(EnumType.STRING)
    @Column(length = 30)
    private BattleEndReason endReason;

    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private SideRole winnerRole;

    /** La victoria ya se sumó al marcador de la partida (pruebas de batalla). */
    @Column(nullable = false, columnDefinition = "BOOLEAN NOT NULL DEFAULT FALSE")
    private boolean scored = false;

    public Long getId() { return id; }
    public Game getGame() { return game; }
    public void setGame(Game game) { this.game = game; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public BattleGoal getGoal() { return goal; }
    public void setGoal(BattleGoal goal) { this.goal = goal; }
    public ObjectiveSettings getObjective() { return objective; }
    public void setObjective(ObjectiveSettings objective) { this.objective = objective; }
    public BattleStatus getStatus() { return status; }
    public void setStatus(BattleStatus status) { this.status = status; }
    public long getSeed() { return seed; }
    public void setSeed(long seed) { this.seed = seed; }
    public int getTurnNumber() { return turnNumber; }
    public void setTurnNumber(int turnNumber) { this.turnNumber = turnNumber; }
    public int getTurnDurationSeconds() { return turnDurationSeconds; }
    public void setTurnDurationSeconds(int turnDurationSeconds) { this.turnDurationSeconds = turnDurationSeconds; }
    public int getStrategyEveryTurns() { return strategyEveryTurns; }
    public void setStrategyEveryTurns(int strategyEveryTurns) { this.strategyEveryTurns = strategyEveryTurns; }
    public long getStartedAtGameSeconds() { return startedAtGameSeconds; }
    public void setStartedAtGameSeconds(long startedAtGameSeconds) { this.startedAtGameSeconds = startedAtGameSeconds; }
    public long getNextTurnAtGameSeconds() { return nextTurnAtGameSeconds; }
    public void setNextTurnAtGameSeconds(long nextTurnAtGameSeconds) { this.nextTurnAtGameSeconds = nextTurnAtGameSeconds; }
    public BattleEndReason getEndReason() { return endReason; }
    public void setEndReason(BattleEndReason endReason) { this.endReason = endReason; }
    public SideRole getWinnerRole() { return winnerRole; }
    public void setWinnerRole(SideRole winnerRole) { this.winnerRole = winnerRole; }
    public boolean isScored() { return scored; }
    public void setScored(boolean scored) { this.scored = scored; }
}
