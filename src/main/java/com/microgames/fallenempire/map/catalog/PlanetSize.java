package com.microgames.fallenempire.map.catalog;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

/** Tamaño de planeta: cuántos distritos naturales genera. */
@Entity
@Table(name = "fe_planet_size")
public class PlanetSize extends PlaceEntry {

    @Column(nullable = false)
    private int districts;


    protected PlanetSize() {
    }

    public PlanetSize(String code, String name) {
        super(code, name);
    }

    public int getDistricts() { return districts; }
    public void setDistricts(int districts) { this.districts = districts; }
}
