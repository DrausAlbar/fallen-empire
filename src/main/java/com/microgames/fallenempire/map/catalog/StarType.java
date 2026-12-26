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

    /**
     * Franja habitable: primera y última órbita (1 = la más cercana). 0 = sin franja (púlsar): todas sus órbitas
     * cuentan como las más alejadas de la franja.
     */
    @Column(nullable = false, columnDefinition = "INT NOT NULL DEFAULT 0")
    private int habitableFrom;

    @Column(nullable = false, columnDefinition = "INT NOT NULL DEFAULT 0")
    private int habitableTo;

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
    public int getHabitableFrom() { return habitableFrom; }
    public void setHabitableFrom(int habitableFrom) { this.habitableFrom = habitableFrom; }
    public int getHabitableTo() { return habitableTo; }
    public void setHabitableTo(int habitableTo) { this.habitableTo = habitableTo; }

    /** Si tiene franja habitable. */
    public boolean hasHabitableZone() {
        return habitableFrom > 0 && habitableTo >= habitableFrom;
    }
    public String getColor() { return color; }
    public void setColor(String color) { this.color = color; }
}
