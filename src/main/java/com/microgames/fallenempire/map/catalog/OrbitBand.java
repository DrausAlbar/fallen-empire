package com.microgames.fallenempire.map.catalog;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

/**
 * Zona orbital de un planeta (docs/diseno-distritos.md 7.2): dónde cae su órbita respecto a la franja habitable
 * de su estrella. {@code offset} es la distancia a la franja (0 dentro; −1, −2… hacia la estrella, más caliente; +1,
 * +2… hacia fuera, más fría); las órbitas más lejanas que la última zona usan la última. Multiplica la
 * probabilidad de que un planeta sea habitable, los pesos de los tipos de planeta ({@link WeightTable#ORBIT_PLANETS}) y de las zonas de sus distritos
 * ({@link WeightTable#ORBIT_ZONES}).
 */
@Entity
@Table(name = "fe_orbit_band")
public class OrbitBand extends PlaceEntry {

    @Column(name = "band_offset", nullable = false, columnDefinition = "INT NOT NULL DEFAULT 0")
    private int offset;

    /** Por cuánto se multiplica (%) la probabilidad de que un planeta de esta zona sea habitable (100 = no cambia). */
    @Column(nullable = false, columnDefinition = "INT NOT NULL DEFAULT 100")
    private int habitableFactorPercent = 100;

    protected OrbitBand() {
    }

    public OrbitBand(String code, String name) {
        super(code, name);
    }

    public int getOffset() { return offset; }
    public void setOffset(int offset) { this.offset = offset; }
    public int getHabitableFactorPercent() { return habitableFactorPercent; }
    public void setHabitableFactorPercent(int percent) { this.habitableFactorPercent = percent; }
}
