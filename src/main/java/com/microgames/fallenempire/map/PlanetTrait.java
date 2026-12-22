package com.microgames.fallenempire.map;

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

/** Rasgo de un planeta (fértil, radiactivo, ruinas imperiales…), por código del catálogo de lugares. */
@Entity
@Table(name = "fe_planet_trait", uniqueConstraints = @UniqueConstraint(columnNames = { "planet_id", "trait_code" }))
public class PlanetTrait {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "planet_id", nullable = false)
    private Planet planet;

    /** Código del rasgo (RAS01…). */
    @Column(name = "trait_code", nullable = false, length = 10)
    private String traitCode;

    protected PlanetTrait() {
    }

    public PlanetTrait(Planet planet, String traitCode) {
        this.planet = planet;
        this.traitCode = traitCode;
    }

    public Long getId() { return id; }
    public Planet getPlanet() { return planet; }
    public String getTraitCode() { return traitCode; }
}