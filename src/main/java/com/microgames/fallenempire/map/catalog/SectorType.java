package com.microgames.fallenempire.map.catalog;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;

/**
 * Tipo de sector: cuántos sistemas tiene; sus estrellas ({@link WeightTable#SECTOR_STARS}) y la riqueza de cada
 * familia de recursos ({@link WeightTable#SECTOR_RICHNESS}), que cada sector concreto varía al azar.
 */
@Entity
@Table(name = "fe_sector_type")
public class SectorType extends PlaceEntry {

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, columnDefinition = "VARCHAR(16) NOT NULL")
    private SectorRole role = SectorRole.NORMAL;

    @Column(nullable = false)
    private int minSystems = 5;

    @Column(nullable = false)
    private int maxSystems = 8;

    /** Variación al azar de la riqueza en cada sector concreto, en % arriba o abajo. */
    @Column(nullable = false)
    private int richnessVariationPercent = 25;

    protected SectorType() {
    }

    public SectorType(String code, String name) {
        super(code, name);
    }

    public SectorRole getRole() { return role; }
    public void setRole(SectorRole role) { this.role = role; }
    public int getMinSystems() { return minSystems; }
    public void setMinSystems(int minSystems) { this.minSystems = minSystems; }
    public int getMaxSystems() { return maxSystems; }
    public void setMaxSystems(int maxSystems) { this.maxSystems = maxSystems; }
    public int getRichnessVariationPercent() { return richnessVariationPercent; }
    public void setRichnessVariationPercent(int v) { this.richnessVariationPercent = v; }
}
