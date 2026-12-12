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

/**
 * Matriz de eficacia entre clases. Si no hay fila para una pareja, el multiplicador es 1.0.
 */
@Entity
@Table(name = "fe_damage_multiplier",
       uniqueConstraints = @UniqueConstraint(columnNames = { "attacker_class_id", "target_class_id" }))
public class DamageMultiplier {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "attacker_class_id")
    private ShipClass attackerClass;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "target_class_id")
    private ShipClass targetClass;

    @Column(nullable = false)
    private double multiplier = 1.0;

    public Long getId() { return id; }
    public ShipClass getAttackerClass() { return attackerClass; }
    public void setAttackerClass(ShipClass attackerClass) { this.attackerClass = attackerClass; }
    public ShipClass getTargetClass() { return targetClass; }
    public void setTargetClass(ShipClass targetClass) { this.targetClass = targetClass; }
    public double getMultiplier() { return multiplier; }
    public void setMultiplier(double multiplier) { this.multiplier = multiplier; }
}
