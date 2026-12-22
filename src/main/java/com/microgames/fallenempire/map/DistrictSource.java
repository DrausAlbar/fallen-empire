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
 * Fuente de un distrito: el recurso que da y su nivel de riqueza. Hay una por cada tipo del distrito que trae fuente
 * (un distrito Fértil y Yacimiento tiene dos). Un edificio de extracción saca solo la fuente de su distrito. El
 * rendimiento del nivel se copia al generar.
 */
@Entity
@Table(name = "fe_district_source",
        uniqueConstraints = @UniqueConstraint(columnNames = { "district_id", "kind_code" }))
public class DistrictSource {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "district_id", nullable = false)
    private PlanetDistrict district;

    /** Tipo de distrito que trae esta fuente (DIS02, DIS03…). */
    @Column(name = "kind_code", nullable = false, length = 10)
    private String kindCode;

    /** Recurso extraíble (RES002…). */
    @Column(name = "resource_code", nullable = false, length = 10)
    private String resourceCode;

    /** Nivel de riqueza (RIQ1…): lo que ve el jugador. */
    @Column(name = "richness_code", nullable = false, length = 10)
    private String richnessCode;

    /** Rendimiento del nivel en % (nunca 0). */
    @Column(nullable = false)
    private int yieldPercent;

    protected DistrictSource() {
    }

    public DistrictSource(PlanetDistrict district, String kindCode, String resourceCode, String richnessCode,
                          int yieldPercent) {
        this.district = district;
        this.kindCode = kindCode;
        this.resourceCode = resourceCode;
        this.richnessCode = richnessCode;
        this.yieldPercent = yieldPercent;
    }

    public Long getId() { return id; }
    public PlanetDistrict getDistrict() { return district; }
    public String getKindCode() { return kindCode; }
    public String getResourceCode() { return resourceCode; }
    public String getRichnessCode() { return richnessCode; }
    public int getYieldPercent() { return yieldPercent; }
}