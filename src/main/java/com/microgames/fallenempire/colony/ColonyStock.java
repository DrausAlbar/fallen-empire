package com.microgames.fallenempire.colony;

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
 * Existencias de una mercancía en el almacén de una colonia (paso 4.2). Las subcolonias de las lunas usan el almacén
 * de la colonia de su planeta. La energía no se guarda.
 */
@Entity
@Table(name = "fe_colony_stock",
        uniqueConstraints = @UniqueConstraint(columnNames = { "colony_id", "resource_code" }))
public class ColonyStock {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "colony_id", nullable = false)
    private Colony colony;

    @Column(name = "resource_code", nullable = false, length = 10)
    private String resourceCode;

    @Column(nullable = false)
    private double amount;

    protected ColonyStock() {
    }

    public ColonyStock(Colony colony, String resourceCode) {
        this.colony = colony;
        this.resourceCode = resourceCode;
    }

    public Long getId() { return id; }
    public Colony getColony() { return colony; }
    public String getResourceCode() { return resourceCode; }
    public double getAmount() { return amount; }
    public void setAmount(double amount) { this.amount = amount; }
}