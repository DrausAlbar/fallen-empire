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
 * Yacimiento de un distrito: el recurso que da, su nivel de riqueza y el cupo donde está (como mucho uno por cupo). Un
 * edificio de extracción solo va en el cupo de un yacimiento que pueda sacar; cualquier otro edificio puede ir encima y
 * lo tapa, sin borrarlo. El rendimiento del nivel se copia al generar.
 */
@Entity
@Table(name = "fe_district_source",
        uniqueConstraints = @UniqueConstraint(columnNames = { "district_id", "slot" }))
public class DistrictSource {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "district_id", nullable = false)
    private PlanetDistrict district;

    /** Cupo del distrito (1..n); 0 en los mapas de antes de los yacimientos por cupo, que no se pueden extraer. */
    @Column(nullable = false, columnDefinition = "INT NOT NULL DEFAULT 0")
    private int slot;

    /** Terreno del distrito que lo trae (TER02, TER03…). */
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

    public DistrictSource(PlanetDistrict district, int slot, String kindCode, String resourceCode,
                          String richnessCode, int yieldPercent) {
        this.district = district;
        this.slot = slot;
        this.kindCode = kindCode;
        this.resourceCode = resourceCode;
        this.richnessCode = richnessCode;
        this.yieldPercent = yieldPercent;
    }

    public Long getId() { return id; }
    public PlanetDistrict getDistrict() { return district; }
    public int getSlot() { return slot; }
    public String getKindCode() { return kindCode; }
    void setKindCode(String kindCode) { this.kindCode = kindCode; }
    public String getResourceCode() { return resourceCode; }
    public String getRichnessCode() { return richnessCode; }
    public int getYieldPercent() { return yieldPercent; }
}