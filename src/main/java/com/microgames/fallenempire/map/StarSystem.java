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
 * Sistema estelar: una estrella con sus planetas, dentro de un sector. Las flotas viajan entre sistemas por las rutas
 * ({@link Hyperlane}). Guarda su tipo de estrella y la energía solar de ese tipo, copiada al generar.
 */
@Entity
@Table(name = "fe_star_system")
public class StarSystem {

    public static final int MAX_NAME = 60;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "galaxy_id", nullable = false)
    private Galaxy galaxy;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "sector_id", nullable = false)
    private Sector sector;

    /** Jugador ({@code GamePlayer}) con más poder político en el sistema (paso 9.2); null = nadie. */
    @Column(name = "controller_player_id")
    private Long controllerId;

    @Column(nullable = false, length = MAX_NAME)
    private String name;

    /** Código del tipo de estrella (EST01…). */
    @Column(name = "star_type_code", nullable = false, length = 10)
    private String starTypeCode;

    /** Rendimiento de las plantas eléctricas del sistema (100 = normal). */
    @Column(nullable = false)
    private int solarEnergyPercent = 100;

    /** Posición en unidades de mapa. */
    @Column(nullable = false)
    private int x;

    @Column(nullable = false)
    private int y;

    protected StarSystem() {
    }

    public StarSystem(Galaxy galaxy, Sector sector, String name, String starTypeCode, int x, int y) {
        this.galaxy = galaxy;
        this.sector = sector;
        this.name = name;
        this.starTypeCode = starTypeCode;
        this.x = x;
        this.y = y;
    }

    public Long getId() { return id; }
    public Galaxy getGalaxy() { return galaxy; }
    public Sector getSector() { return sector; }
    public Long getControllerId() { return controllerId; }
    public void setControllerId(Long controllerId) { this.controllerId = controllerId; }
    public String getName() { return name; }
    public String getStarTypeCode() { return starTypeCode; }
    public int getSolarEnergyPercent() { return solarEnergyPercent; }
    public void setSolarEnergyPercent(int solarEnergyPercent) { this.solarEnergyPercent = solarEnergyPercent; }
    public int getX() { return x; }
    public int getY() { return y; }
}