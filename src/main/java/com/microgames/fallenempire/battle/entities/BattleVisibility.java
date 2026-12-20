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
 * Qué sabe un bando de cada grupo enemigo: su inteligencia (0-100), que cada tick se acerca a su objetivo
 * (IntelFormulas). El nivel (lo que se ve y lo que se puede hacer) se deriva de ella: IntelLevel.of.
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

    /** Inteligencia sobre el grupo (0-100). */
    @Column(nullable = false, columnDefinition = "DOUBLE NOT NULL DEFAULT 0")
    private double intel = 0.0;

    /** Al disparar, el grupo queda revelado hasta este turno. */
    @Column(nullable = false)
    private int revealedUntilTurn = 0;

    /**
     * Grupo del bando observador que recolectó la inteligencia en el último tick: el mejor observador, si su
     * objetivo era mayor que 0 (CombatEngine.updateIntel). Null si nadie la recolectaba (solo se conserva o se pierde).
     * Solo informa (la tarjeta grande separa "Recolectando" y "Compartiendo"); id suelto, sin relación.
     */
    @Column(name = "best_observer_id")
    private Long bestObserverId;

    public Long getId() { return id; }
    public BattleSide getObserverSide() { return observerSide; }
    public void setObserverSide(BattleSide observerSide) { this.observerSide = observerSide; }
    public BattleStack getTargetStack() { return targetStack; }
    public void setTargetStack(BattleStack targetStack) { this.targetStack = targetStack; }
    public double getIntel() { return intel; }
    public void setIntel(double intel) { this.intel = intel; }
    public int getRevealedUntilTurn() { return revealedUntilTurn; }
    public void setRevealedUntilTurn(int revealedUntilTurn) { this.revealedUntilTurn = revealedUntilTurn; }
    public Long getBestObserverId() { return bestObserverId; }
    public void setBestObserverId(Long bestObserverId) { this.bestObserverId = bestObserverId; }
}
