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

/**
 * Ruta entre dos sistemas, en los dos sentidos. Las que unen sectores distintos son pocas: los cuellos de botella que
 * se pueden bloquear. Se guarda con el sistema de id menor primero, una sola vez por par.
 */
@Entity
@Table(name = "fe_hyperlane", uniqueConstraints = @UniqueConstraint(columnNames = { "system_a_id", "system_b_id" }))
public class Hyperlane {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "galaxy_id", nullable = false)
    private Galaxy galaxy;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "system_a_id", nullable = false)
    private StarSystem systemA;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "system_b_id", nullable = false)
    private StarSystem systemB;

    /** Une dos sectores distintos. */
    @Column(nullable = false)
    private boolean interSector;

    protected Hyperlane() {
    }

    public Hyperlane(Galaxy galaxy, StarSystem systemA, StarSystem systemB, boolean interSector) {
        this.galaxy = galaxy;
        this.systemA = systemA;
        this.systemB = systemB;
        this.interSector = interSector;
    }

    public Long getId() { return id; }
    public Galaxy getGalaxy() { return galaxy; }
    public StarSystem getSystemA() { return systemA; }
    public StarSystem getSystemB() { return systemB; }
    public boolean isInterSector() { return interSector; }
}