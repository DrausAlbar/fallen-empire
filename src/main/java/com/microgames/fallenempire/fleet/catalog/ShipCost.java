package com.microgames.fallenempire.fleet.catalog;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Coste estratégico de una clase de nave en el modo colonias (docs/plan-colonias.md 5.1): mercancías, créditos y
 * tiempo de construcción con un astillero de nivel 1, y mantenimiento por pulso. Va aparte del catálogo de batalla
 * (fe_ship_class) para no tocarlo; la clase se nombra por su código. Borrador en {@code ShipCostDraft}, editable en la
 * herramienta (Flotas → Coste de naves).
 */
@Entity
@Table(name = "fe_ship_cost")
public class ShipCost {

    public static final int MAX_INPUTS = 500;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "class_code", nullable = false, unique = true, length = 30)
    private String classCode;

    /** Segundos de juego con un astillero de nivel 1. */
    @Column(nullable = false)
    private int buildSeconds;

    @Column(nullable = false)
    private int credits;

    /** Créditos por pulso. */
    @Column(nullable = false, columnDefinition = "DOUBLE NOT NULL DEFAULT 0")
    private double upkeep;

    /** Mercancías por nave: "RES031=25;RES054=15". */
    @Column(nullable = false, length = MAX_INPUTS, columnDefinition = "VARCHAR(500) NOT NULL DEFAULT ''")
    private String inputs = "";

    protected ShipCost() {
    }

    public ShipCost(String classCode, int buildSeconds, int credits, double upkeep, String inputs) {
        this.classCode = classCode;
        this.buildSeconds = buildSeconds;
        this.credits = credits;
        this.upkeep = upkeep;
        this.inputs = inputs == null ? "" : inputs;
    }

    public Long getId() { return id; }
    public String getClassCode() { return classCode; }
    public int getBuildSeconds() { return buildSeconds; }
    public void setBuildSeconds(int buildSeconds) { this.buildSeconds = buildSeconds; }
    public int getCredits() { return credits; }
    public void setCredits(int credits) { this.credits = credits; }
    public double getUpkeep() { return upkeep; }
    public void setUpkeep(double upkeep) { this.upkeep = upkeep; }
    public String getInputs() { return inputs; }
    public void setInputs(String inputs) { this.inputs = inputs == null ? "" : inputs; }
}