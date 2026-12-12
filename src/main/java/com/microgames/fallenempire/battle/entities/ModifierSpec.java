package com.microgames.fallenempire.battle.entities;

import jakarta.persistence.Column;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.MappedSuperclass;

/**
 * Base común de los modificadores de órdenes y estrategias.
 */
@MappedSuperclass
public abstract class ModifierSpec {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Clase afectada; null = todas las del grupo. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "ship_class_id")
    private ShipClass shipClass;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private ModifierStat stat;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private ModifierOperation operation;

    @Column(nullable = false)
    private double amount;

    public Long getId() { return id; }
    public ShipClass getShipClass() { return shipClass; }
    public void setShipClass(ShipClass shipClass) { this.shipClass = shipClass; }
    public ModifierStat getStat() { return stat; }
    public void setStat(ModifierStat stat) { this.stat = stat; }
    public ModifierOperation getOperation() { return operation; }
    public void setOperation(ModifierOperation operation) { this.operation = operation; }
    public double getAmount() { return amount; }
    public void setAmount(double amount) { this.amount = amount; }
}
