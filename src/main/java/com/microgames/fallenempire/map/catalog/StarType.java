package com.microgames.fallenempire.map.catalog;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

/**
 * Tipo de estrella de un sistema: cuántos planetas tiene, de qué tipos ({@link WeightTable#STAR_PLANETS}) y su factor
 * de energía solar (el rendimiento de las plantas eléctricas del sistema).
 */
@Entity
@Table(name = "fe_star_type")
public class StarType extends PlaceEntry {

    @Column(nullable = false)
    private int minPlanets = 2;

    @Column(nullable = false)
    private int maxPlanets = 6;

    /** 100 = la energía de referencia (estrella amarilla). */
    @Column(nullable = false)
    private int solarEnergyPercent = 100;

    /** Color en el mapa (#RRGGBB). */
    @Column(nullable = false, length = 7)
    private String color = "#FFFFFF";

    protected StarType() {
    }

    public StarType(String code, String name) {
        super(code, name);
    }

    public int getMinPlanets() { return minPlanets; }
    public void setMinPlanets(int minPlanets) { this.minPlanets = minPlanets; }
    public int getMaxPlanets() { return maxPlanets; }
    public void setMaxPlanets(int maxPlanets) { this.maxPlanets = maxPlanets; }
    public int getSolarEnergyPercent() { return solarEnergyPercent; }
    public void setSolarEnergyPercent(int solarEnergyPercent) { this.solarEnergyPercent = solarEnergyPercent; }
    public String getColor() { return color; }
    public void setColor(String color) { this.color = color; }
}
