package com.microgames.fallenempire.battle.entities;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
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
 * Progreso de fijación de un grupo sobre otro.
 */
@Entity
@Table(name = "fe_battle_acquisition",
       uniqueConstraints = @UniqueConstraint(columnNames = { "attacker_stack_id", "target_stack_id" }))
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
}
