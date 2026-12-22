package com.microgames.fallenempire.map.catalog;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

/**
 * Tipo de planeta: habitabilidad, probabilidad de tener lunas y cuántas, y por sus tablas de pesos, sus tamaños, los tipos de sus distritos,
 * los recursos de sus fuentes y sus rasgos. Un tipo de luna ({@code moon}) solo sale como satélite de un planeta.
 */
@Entity
@Table(name = "fe_planet_type")
public class PlanetType extends PlaceEntry {

    /** 0 = sin habitabilidad (la población vive en el distrito orbital y en los hábitats). */
    @Column(nullable = false)
    private int habitabilityPercent;

    /** % de que un planeta de este tipo tenga lunas; si las tiene, entre mín. (al menos 1) y máx. */
    @Column(nullable = false, columnDefinition = "INT NOT NULL DEFAULT 0")
    private int moonChancePercent;

    @Column(nullable = false)
    private int minMoons;

    @Column(nullable = false)
    private int maxMoons;

    /** Solo sale como luna de otro planeta. */
    @Column(nullable = false)
    private boolean moon;

    /** Color en el mapa (#RRGGBB). */
    @Column(nullable = false, length = 7)
    private String color = "#FFFFFF";

    protected PlanetType() {
    }

    public PlanetType(String code, String name) {
        super(code, name);
    }

    public int getHabitabilityPercent() { return habitabilityPercent; }
    public void setHabitabilityPercent(int habitabilityPercent) { this.habitabilityPercent = habitabilityPercent; }
    public int getMoonChancePercent() { return moonChancePercent; }
    public void setMoonChancePercent(int moonChancePercent) { this.moonChancePercent = moonChancePercent; }
    public int getMinMoons() { return minMoons; }
    public void setMinMoons(int minMoons) { this.minMoons = minMoons; }
    public int getMaxMoons() { return maxMoons; }
    public void setMaxMoons(int maxMoons) { this.maxMoons = maxMoons; }
    public boolean isMoon() { return moon; }
    public void setMoon(boolean moon) { this.moon = moon; }
    public String getColor() { return color; }
    public void setColor(String color) { this.color = color; }
}
