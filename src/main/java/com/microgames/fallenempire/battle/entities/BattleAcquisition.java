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
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

/**
 * Rastreo de un grupo sobre un blanco: una pista del pool de su computadora de tiro (ranura 0, canal PRINCIPAL,
 * PRIORITY u OPPORTUNITY) o la fijación propia de un arma (su ranura, canal WEAPON). Al soltarla se borra y la barra
 * se pierde; si su blanco deja de verse, la barra baja poco a poco (TrackingFormulas).
 */
@Entity
@Table(name = "fe_battle_lock",
       uniqueConstraints = @UniqueConstraint(columnNames = { "attacker_stack_id", "slot", "target_stack_id" }))
public class BattleAcquisition {

    /** Ranura de las pistas del pool del grupo. */
    public static final int POOL_SLOT = 0;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    @JoinColumn(name = "attacker_stack_id")
    private BattleStack attackerStack;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    @JoinColumn(name = "target_stack_id")
    private BattleStack targetStack;

    /** Ranura: 0 = pista del pool del grupo (POOL_SLOT); 1 o 2 = fijación propia del arma de esa ranura. */
    @Column(nullable = false, columnDefinition = "INT NOT NULL DEFAULT 1")
    private int slot = 1;

    /** Canal que lo sigue. */
    @Enumerated(EnumType.STRING)
    @Column(length = 20, columnDefinition = "VARCHAR(20) NULL")
    private TrackingChannel channel;

    /** Barra 0-1: la pista, contra el umbral de cada arma; la fijación propia, lista en 1. */
    @Column(nullable = false)
    private double progress = 0.0;

    public Long getId() { return id; }
    public BattleStack getAttackerStack() { return attackerStack; }
    public void setAttackerStack(BattleStack attackerStack) { this.attackerStack = attackerStack; }
    public BattleStack getTargetStack() { return targetStack; }
    public void setTargetStack(BattleStack targetStack) { this.targetStack = targetStack; }
    public double getProgress() { return progress; }
    public void setProgress(double progress) { this.progress = progress; }
    public int getSlot() { return slot; }
    public void setSlot(int slot) { this.slot = slot; }
    public TrackingChannel getChannel() { return channel; }
    public void setChannel(TrackingChannel channel) { this.channel = channel; }
}
