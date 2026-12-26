package com.microgames.fallenempire.map.catalog;

import java.util.List;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;

/**
 * Clima o característica de un distrito natural (docs/diseno-distritos.md 3). Los <b>climas</b> (Templado, Árido,
 * Glacial…) son excluyentes entre sí: cada distrito tiene uno, por los pesos de {@link WeightTable#PLANET_CLIMATES}. Unos
 * son de planetas habitables y los demás, de los que no lo son. El clima decide qué terrenos salen
 * ({@link WeightTable#CLIMATE_TERRAINS}) y su urbanizabilidad es la base de la del distrito. Las <b>características</b> (Costa, Suelo fértil, Alta insolación…)
 * salen cada una con su % de {@link WeightTable#PLANET_ZONES}, como mucho {@link DistrictRules#MAX_FEATURES} por
 * distrito. La estrella y la zona orbital multiplican sus probabilidades ({@link WeightTable#STAR_ZONES},
 * {@link WeightTable#ORBIT_ZONES}). Qué hacen con los edificios lo deciden las construcciones (por su código); aquí solo
 * están su generación y lo que cambian del propio distrito.
 */
@Entity
@Table(name = "fe_district_zone")
public class DistrictZone extends PlaceEntry {

    public static final int MAX_CODES = 100;

    /** Es un clima: cada distrito tiene uno solo. */
    @Column(nullable = false, columnDefinition = "BIT(1) NOT NULL DEFAULT 0")
    private boolean climate;

    /**
     * Solo los climas: es de los planetas habitables (Templado, Tropical…): en ellos se vive y se cultiva al aire libre.
     * Los demás solo salen en planetas no habitables.
     */
    @Column(nullable = false, columnDefinition = "BIT(1) NOT NULL DEFAULT 0")
    private boolean habitable;

    /** Solo los climas: la urbanizabilidad de partida del distrito. */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10, columnDefinition = "VARCHAR(10) NOT NULL DEFAULT 'MEDIUM'")
    private Urbanizability urbanizability = Urbanizability.MEDIUM;

    /** Es un clima de los polos: los planetas grandes donde puede salir tienen al menos un distrito con él. */
    @Column(nullable = false, columnDefinition = "BIT(1) NOT NULL DEFAULT 0")
    private boolean polar;

    /** Solo las características: niveles de urbanizabilidad que suman o restan (Irradiado: −1). */
    @Column(nullable = false, columnDefinition = "INT NOT NULL DEFAULT 0")
    private int urbanSteps;

    /** Recurso del que un distrito con esta característica tiene al menos un yacimiento (Costa: agua), o vacío. */
    @Column(nullable = false, length = 10, columnDefinition = "VARCHAR(10) NOT NULL DEFAULT ''")
    private String depositResource = "";

    /** Familia de recursos de la que no hay yacimientos con este clima o característica (Abrasador: agua), o vacío. */
    @Column(nullable = false, length = 10, columnDefinition = "VARCHAR(10) NOT NULL DEFAULT ''")
    private String blockedFamily = "";

    /** Códigos de las zonas con las que no puede coincidir, separados por comas (gana la que salió antes). */
    @Column(nullable = false, length = MAX_CODES, columnDefinition = "VARCHAR(100) NOT NULL DEFAULT ''")
    private String excludes = "";

    /** Cupos de edificio que suma o resta al distrito (Inestable: −2). */
    @Column(nullable = false, columnDefinition = "INT NOT NULL DEFAULT 0")
    private int slotsDelta;

    protected DistrictZone() {
    }

    public DistrictZone(String code, String name) {
        super(code, name);
    }

    public boolean isClimate() { return climate; }
    public void setClimate(boolean climate) { this.climate = climate; }
    public boolean isHabitable() { return habitable; }
    public void setHabitable(boolean habitable) { this.habitable = habitable; }
    public String getExcludes() { return excludes; }
    public void setExcludes(String excludes) { this.excludes = excludes == null ? "" : excludes; }
    public Urbanizability getUrbanizability() { return urbanizability; }
    public void setUrbanizability(Urbanizability urbanizability) { this.urbanizability = urbanizability; }
    public boolean isPolar() { return polar; }
    public void setPolar(boolean polar) { this.polar = polar; }
    public int getUrbanSteps() { return urbanSteps; }
    public void setUrbanSteps(int urbanSteps) { this.urbanSteps = urbanSteps; }
    public String getDepositResource() { return depositResource; }
    public void setDepositResource(String r) { this.depositResource = r == null ? "" : r; }
    public String getBlockedFamily() { return blockedFamily; }
    public void setBlockedFamily(String family) { this.blockedFamily = family == null ? "" : family; }
    public int getSlotsDelta() { return slotsDelta; }
    public void setSlotsDelta(int slotsDelta) { this.slotsDelta = slotsDelta; }

    public List<String> excludedCodes() {
        return DistrictKind.codes(excludes);
    }

    /** Si dos zonas no pueden ir juntas (lo diga cualquiera de las dos). */
    public static boolean clash(DistrictZone a, DistrictZone b) {
        return a.excludedCodes().contains(b.getCode()) || b.excludedCodes().contains(a.getCode());
    }
}
