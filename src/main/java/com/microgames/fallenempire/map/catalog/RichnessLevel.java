package com.microgames.fallenempire.map.catalog;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

/**
 * Nivel de riqueza de una fuente: lo que ve el jugador (nombre y estrellas) y su rendimiento en % (nunca 0). La riqueza
 * de una fuente se redondea al nivel de rendimiento más cercano.
 */
@Entity
@Table(name = "fe_richness_level")
public class RichnessLevel extends PlaceEntry {

    @Column(nullable = false)
    private int stars;

    @Column(nullable = false)
    private int yieldPercent;

    protected RichnessLevel() {
    }

    public RichnessLevel(String code, String name) {
        super(code, name);
    }

    public int getStars() { return stars; }
    public void setStars(int stars) { this.stars = stars; }
    public int getYieldPercent() { return yieldPercent; }
    public void setYieldPercent(int yieldPercent) { this.yieldPercent = yieldPercent; }
}
