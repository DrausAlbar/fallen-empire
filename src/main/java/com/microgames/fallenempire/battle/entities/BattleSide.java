package com.microgames.fallenempire.battle.entities;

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
import jakarta.persistence.UniqueConstraint;

/**
 * Un bando de la batalla y sus estadísticas de flota.
 */
@Entity
@Table(name = "fe_battle_side",
       uniqueConstraints = @UniqueConstraint(columnNames = { "battle_id", "side_role" }))
public class BattleSide {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "battle_id")
    private Battle battle;

    @Enumerated(EnumType.STRING)
    @Column(name = "side_role", nullable = false, length = 20)
    private SideRole sideRole;

    /** userId de la web; null = bot. */
    @Column
    private Long userId;

    @Column(nullable = false)
    private double morale = 100.0;

    @Column(nullable = false)
    private double supplies = 0.0;

    /** Se generan cada 4 turnos y se gastan en estrategias. */
    @Column(nullable = false)
    private int commandPoints = 0;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "current_strategy_id")
    private StrategyType currentStrategy;

    @Column(nullable = false)
    private int strategyEndsAtTurn = 0;

    /** Estrategia elegida para el próximo ciclo (null = seguir con la actual). */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "pending_strategy_id")
    private StrategyType pendingStrategy;

    @Column(nullable = false, columnDefinition = "INT NOT NULL DEFAULT 0")
    private int groupCounter = 0;

    /** Ha pulsado "Empezar" en la pantalla previa: la batalla no corre hasta que lo están los dos (el bot siempre). */
    @Column(nullable = false, columnDefinition = "BIT(1) NOT NULL DEFAULT 1")
    private boolean ready = true;

    public Long getId() { return id; }
    public Battle getBattle() { return battle; }
    public void setBattle(Battle battle) { this.battle = battle; }
    public SideRole getSideRole() { return sideRole; }
    public void setSideRole(SideRole sideRole) { this.sideRole = sideRole; }
    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public double getMorale() { return morale; }
    public void setMorale(double morale) { this.morale = morale; }
    public double getSupplies() { return supplies; }
    public void setSupplies(double supplies) { this.supplies = supplies; }
    public int getCommandPoints() { return commandPoints; }
    public void setCommandPoints(int commandPoints) { this.commandPoints = commandPoints; }
    public StrategyType getCurrentStrategy() { return currentStrategy; }
    public void setCurrentStrategy(StrategyType currentStrategy) { this.currentStrategy = currentStrategy; }
    /** Grupos creados en este bando (para numerar sus nombres). */
    public int getGroupCounter() { return groupCounter; }
    public void setGroupCounter(int groupCounter) { this.groupCounter = groupCounter; }
    public StrategyType getPendingStrategy() { return pendingStrategy; }
    public void setPendingStrategy(StrategyType pendingStrategy) { this.pendingStrategy = pendingStrategy; }
    public int getStrategyEndsAtTurn() { return strategyEndsAtTurn; }
    public void setStrategyEndsAtTurn(int strategyEndsAtTurn) { this.strategyEndsAtTurn = strategyEndsAtTurn; }
    public boolean isReady() { return ready; }
    public void setReady(boolean ready) { this.ready = ready; }
}
