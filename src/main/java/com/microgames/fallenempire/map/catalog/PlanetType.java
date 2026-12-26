package com.microgames.fallenempire.map.catalog;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

/**
 * Tipo de planeta: con qué probabilidad es habitable (sí o no: {@link DistrictRules#habitableChance}), con cuál tiene
 * lunas y cuántas, y por sus tablas de pesos, sus tamaños, los climas de sus distritos (unos si es habitable y otros si
 * no), los recursos de sus yacimientos y sus rasgos. Un tipo de luna ({@code moon}) solo sale como satélite de un planeta.
 */
@Entity
@Table(name = "fe_planet_type")
public class PlanetType extends PlaceEntry {

    /** Probabilidad (%) de que un planeta de este tipo sea habitable en la órbita templada (0 = nunca). */
    @Column(nullable = false, columnDefinition = "INT NOT NULL DEFAULT 0")
    private int habitableChancePercent;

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

    /** % de los distritos de su tamaño que genera (oceánico 80: mucho mar; cinturón 120). */
    @Column(nullable = false, columnDefinition = "INT NOT NULL DEFAULT 100")
    private int districtFactorPercent = 100;


    protected PlanetType() {
    }

    public PlanetType(String code, String name) {
        super(code, name);
    }

    public int getHabitableChancePercent() { return habitableChancePercent; }
    public void setHabitableChancePercent(int percent) { this.habitableChancePercent = percent; }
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
    public int getDistrictFactorPercent() { return districtFactorPercent; }
    public void setDistrictFactorPercent(int districtFactorPercent) { this.districtFactorPercent = districtFactorPercent; }
}
