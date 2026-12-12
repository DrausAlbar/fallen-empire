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
 * Qué ve un bando de cada grupo enemigo.
 */
@Entity
@Table(name = "fe_battle_visibility",
       uniqueConstraints = @UniqueConstraint(columnNames = { "observer_side_id", "target_stack_id" }))
public class BattleVisibility {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "observer_side_id")
    private BattleSide observerSide;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    @JoinColumn(name = "target_stack_id")
    private BattleStack targetStack;

    /** 0 oculto, 1 posición conocida, 2 identificado. */
    @Column(nullable = false)
    private int visibilityLevel;

    /** Al disparar, el grupo queda revelado hasta este turno. */
    @Column(nullable = false)
    private int revealedUntilTurn = 0;

    public Long getId() { return id; }
    public BattleSide getObserverSide() { return observerSide; }
    public void setObserverSide(BattleSide observerSide) { this.observerSide = observerSide; }
    public BattleStack getTargetStack() { return targetStack; }
    public void setTargetStack(BattleStack targetStack) { this.targetStack = targetStack; }
    public int getVisibilityLevel() { return visibilityLevel; }
    public void setVisibilityLevel(int visibilityLevel) { this.visibilityLevel = visibilityLevel; }
    public int getRevealedUntilTurn() { return revealedUntilTurn; }
    public void setRevealedUntilTurn(int revealedUntilTurn) { this.revealedUntilTurn = revealedUntilTurn; }
}
