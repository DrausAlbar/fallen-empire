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
 * Distrito natural de un planeta (docs/diseno-distritos.md): un clima, un terreno (Llanura, Montaña…) que fija sus
 * cupos de edificio, sus características (Costa, Suelo fértil…) y sus yacimientos, cada uno en uno de sus cupos ({@link DistrictSource}).
 * Lo que se construye en él depende de todo ello y de su urbanizabilidad, que no se guarda: la calcula
 * {@link com.microgames.fallenempire.map.catalog.DistrictRules#urbanizability}.
 */
@Entity
@Table(name = "fe_planet_district", uniqueConstraints = @UniqueConstraint(columnNames = { "planet_id", "position" }))
public class PlanetDistrict {

    static final int MAX_ZONES = 100;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "planet_id", nullable = false)
    private Planet planet;

    /** 1, 2, 3… dentro del planeta. */
    @Column(nullable = false)
    private int position;

    /** Código de su terreno (TER01…). */
    @Column(name = "kind_code", nullable = false, columnDefinition = "VARCHAR(10) NOT NULL DEFAULT ''")
    private String kindCode = "";

    /** Cupos de edificio, copiados del terreno (y sus características) al generar. */
    @Column(nullable = false, columnDefinition = "INT NOT NULL DEFAULT 3")
    private int slots = 3;

    /** Códigos de su clima y sus características, separados por comas, el clima primero (ZON01,ZON04). */
    @Column(nullable = false, columnDefinition = "VARCHAR(" + MAX_ZONES + ") NOT NULL DEFAULT ''")
    private String zones = "";

    protected PlanetDistrict() {
    }

    public PlanetDistrict(Planet planet, int position, String kindCode, int slots, String zones) {
        this.planet = planet;
        this.position = position;
        this.kindCode = kindCode;
        this.slots = slots;
        this.zones = zones == null ? "" : zones;
    }

    public Long getId() { return id; }
    public Planet getPlanet() { return planet; }
    public int getPosition() { return position; }
    public String getKindCode() { return kindCode; }
    public int getSlots() { return slots; }
    public String getZones() { return zones; }

    /** Cambia su terreno, su clima y sus características (paso de los mapas del modelo anterior). */
    void redesign(String kindCode, List<String> zones) {
        this.kindCode = kindCode;
        this.zones = String.join(",", zones);
    }

    public List<String> zoneCodes() {
        return DistrictKind.codes(zones);
    }
}
