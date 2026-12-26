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

/**
 * Planeta o luna de un sistema. Una luna apunta a su planeta ({@link #getParent()}) y es una subcolonia del mismo dueño
 * (docs/plan-colonias.md 2.3). Guarda su tipo y tamaño (catálogo de lugares) y, copiados al generar, su zona orbital,
 * si es habitable y su número de distritos. Sus distritos, fuentes y rasgos van en
 * {@link PlanetDistrict}, {@link DistrictSource} y {@link PlanetTrait}.
 */
@Entity
@Table(name = "fe_planet")
public class Planet {

    public static final int MAX_NAME = 60;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "galaxy_id", nullable = false)
    private Galaxy galaxy;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "system_id", nullable = false)
    private StarSystem system;

    /** Planeta del que es luna; null si es un planeta. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "parent_id")
    private Planet parent;

    /** Órbita: 1, 2, 3… desde la estrella (o desde su planeta, si es una luna). */
    @Column(nullable = false)
    private int orbit;

    @Column(nullable = false, length = MAX_NAME)
    private String name;

    /** Código del tipo de planeta (PLA01…). */
    @Column(name = "type_code", nullable = false, length = 10)
    private String typeCode;

    /** Código del tamaño (TAM1…). */
    @Column(name = "size_code", nullable = false, length = 10)
    private String sizeCode;

    /** Código de su zona orbital (ZOR1…; la de su planeta si es luna; vacío en mapas sin zonas orbitales). */
    @Column(name = "orbit_band", nullable = false, columnDefinition = "VARCHAR(10) NOT NULL DEFAULT ''")
    private String orbitBand = "";

    /** Es habitable (sí o no): lo decide el generador con su tipo, su órbita y sus rasgos. */
    @Column(nullable = false, columnDefinition = "BIT(1) NOT NULL DEFAULT 0")
    private boolean habitable;

    @Column(nullable = false)
    private int districtCount;

    /** Planeta natal de un jugador (plantilla fija: una fuente de cada recurso). */
    @Column(nullable = false)
    private boolean home;

    protected Planet() {
    }

    public Planet(Galaxy galaxy, StarSystem system, Planet parent, int orbit, String name, String typeCode,
                  String sizeCode) {
        this.galaxy = galaxy;
        this.system = system;
        this.parent = parent;
        this.orbit = orbit;
        this.name = name;
        this.typeCode = typeCode;
        this.sizeCode = sizeCode;
    }

    public Long getId() { return id; }
    public Galaxy getGalaxy() { return galaxy; }
    public StarSystem getSystem() { return system; }
    public Planet getParent() { return parent; }
    public boolean isMoon() { return parent != null; }
    public int getOrbit() { return orbit; }
    public String getName() { return name; }
    public String getTypeCode() { return typeCode; }
    public String getSizeCode() { return sizeCode; }
    public boolean isHabitable() { return habitable; }
    public void setHabitable(boolean habitable) { this.habitable = habitable; }
    public String getOrbitBand() { return orbitBand; }
    public void setOrbitBand(String orbitBand) { this.orbitBand = orbitBand == null ? "" : orbitBand; }
    public int getDistrictCount() { return districtCount; }
    public void setDistrictCount(int districtCount) { this.districtCount = districtCount; }
    public boolean isHome() { return home; }
    public void setHome(boolean home) { this.home = home; }
}