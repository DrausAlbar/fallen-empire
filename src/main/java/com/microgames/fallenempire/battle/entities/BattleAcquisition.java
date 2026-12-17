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
 * Fijación de la computadora de tiro de un arma (ranura) de un grupo sobre un blanco que sigue uno de sus canales.
 * Solo existe mientras algún canal lo sigue: al soltarlo se borra y la barra se pierde.
 */
@Entity
@Table(name = "fe_battle_lock",
       uniqueConstraints = @UniqueConstraint(columnNames = { "attacker_stack_id", "slot", "target_stack_id" }))
public class BattleAcquisition {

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

    /** Ranura del arma cuya computadora sigue el blanco. */
    @Column(nullable = false, columnDefinition = "INT NOT NULL DEFAULT 1")
    private int slot = 1;

    /** Canal que lo sigue. */
    @Enumerated(EnumType.STRING)
    @Column(length = 20, columnDefinition = "VARCHAR(20) NULL")
    private TrackingChannel channel;

    /** 0-1; dispara cuando llega a 1. */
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
