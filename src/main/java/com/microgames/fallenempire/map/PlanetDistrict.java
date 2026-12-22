package com.microgames.fallenempire.map;

import java.util.List;

import com.microgames.fallenempire.map.catalog.DistrictKind;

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
 * Distrito natural de un planeta: una zona con uno o varios tipos (Habitable, Fértil, Yacimiento, Yermo…). Lo que se
 * construye en él depende de sus tipos; los que traen fuente (Fértil, Yacimiento) tienen una cada uno en
 * {@link DistrictSource}.
 */
@Entity
@Table(name = "fe_planet_district", uniqueConstraints = @UniqueConstraint(columnNames = { "planet_id", "position" }))
public class PlanetDistrict {

    static final int MAX_KINDS = 100;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "planet_id", nullable = false)
    private Planet planet;

    /** 1, 2, 3… dentro del planeta. */
    @Column(nullable = false)
    private int position;

    /** Códigos de sus tipos de distrito, separados por comas (DIS01,DIS02). */
    @Column(nullable = false, length = MAX_KINDS)
    private String kinds = "";

    protected PlanetDistrict() {
    }

    public PlanetDistrict(Planet planet, int position, String kinds) {
        this.planet = planet;
        this.position = position;
        this.kinds = kinds;
    }

    public Long getId() { return id; }
    public Planet getPlanet() { return planet; }
    public int getPosition() { return position; }
    public String getKinds() { return kinds; }

    public List<String> kindCodes() {
        return DistrictKind.codes(kinds);
    }
}