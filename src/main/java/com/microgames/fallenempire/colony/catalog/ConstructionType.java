package com.microgames.fallenempire.colony.catalog;

import java.util.Arrays;
import java.util.List;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Lo que se puede construir en una colonia (docs/plan-colonias.md 6.2, paso 4.3): en qué distritos va, hasta qué
 * nivel sube y lo que cuesta, tarda y aporta cada nivel. Los números son un borrador editable en la herramienta
 * (Economía → Construcciones). Coste y tiempo de subir al nivel n = n × los del nivel 1. De momento el coste es solo en
 * créditos; el coste en mercancías llega con el equilibrio de precios (P5c).
 */
@Entity
@Table(name = "fe_construction_type")
public class ConstructionType {

    public static final int MAX_NAME = 60;
    /** Código del distrito orbital en la lista de distritos. */
    public static final String ORBITAL = "ORB";
    /** Cualquier distrito natural. */
    public static final String ANY_DISTRICT = "*";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 10)
    private String code;

    @Column(nullable = false, length = MAX_NAME)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16, columnDefinition = "VARCHAR(16) NOT NULL DEFAULT 'PRODUCTION'")
    private ConstructionKind kind = ConstructionKind.PRODUCTION;

    /** Edificio de producción del catálogo de economía (solo los de producción). */
    @Column(nullable = false, length = 10)
    private String productionBuilding = "";

    /** Extracción: solo va en un distrito cuya fuente saca este edificio, y saca esa fuente. */
    @Column(nullable = false)
    private boolean extraction;

    /** Tipos de distrito donde va, separados por comas: códigos, "ORB" (distrito orbital) o "*" (cualquiera). */
    @Column(nullable = false, length = 80)
    private String districts = "";

    @Column(nullable = false)
    private int maxLevel = 1;

    /** Segundos de juego del nivel 1. */
    @Column(nullable = false)
    private int buildSeconds;

    /** Créditos del nivel 1. */
    @Column(nullable = false)
    private int costCredits;

    /** Energía por nivel: positiva la genera (por el factor solar de la estrella), negativa la consume. */
    @Column(nullable = false)
    private int energy;

    /** Capacidad de almacén por nivel. */
    @Column(nullable = false)
    private int storage;

    /** Población que admite por nivel (paso 4.4). */
    @Column(nullable = false)
    private int housing;

    /** Puestos de trabajo por nivel: sin trabajadores suficientes produce en proporción (paso 4.4). */
    @Column(nullable = false, columnDefinition = "INT NOT NULL DEFAULT 0")
    private int jobs;

    /** Defensas (paso 7.4): clase estática del catálogo de naves que pone en combate cada nivel. */
    @Column(name = "defense_class", nullable = false, length = 40, columnDefinition = "VARCHAR(40) NOT NULL DEFAULT ''")
    private String defenseClass = "";

    /** Defensas: unidades de esa clase por nivel. */
    @Column(name = "defense_units", nullable = false, columnDefinition = "INT NOT NULL DEFAULT 0")
    private int defenseUnits;

    @Column(nullable = false, length = 500)
    private String notes = "";

    protected ConstructionType() {
    }

    public ConstructionType(String code, String name, ConstructionKind kind) {
        this.code = code;
        this.name = name;
        this.kind = kind;
    }

    /** Los tipos de distrito de la lista. */
    public List<String> districtCodes() {
        return Arrays.stream(districts.split(",")).map(String::trim).filter(s -> !s.isEmpty()).toList();
    }

    public Long getId() { return id; }
    public String getCode() { return code; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public ConstructionKind getKind() { return kind; }
    public void setKind(ConstructionKind kind) { this.kind = kind; }
    public String getProductionBuilding() { return productionBuilding; }
    public void setProductionBuilding(String productionBuilding) { this.productionBuilding = productionBuilding; }
    public boolean isExtraction() { return extraction; }
    public void setExtraction(boolean extraction) { this.extraction = extraction; }
    public String getDistricts() { return districts; }
    public void setDistricts(String districts) { this.districts = districts; }
    public int getMaxLevel() { return maxLevel; }
    public void setMaxLevel(int maxLevel) { this.maxLevel = maxLevel; }
    public int getBuildSeconds() { return buildSeconds; }
    public void setBuildSeconds(int buildSeconds) { this.buildSeconds = buildSeconds; }
    public int getCostCredits() { return costCredits; }
    public void setCostCredits(int costCredits) { this.costCredits = costCredits; }
    public int getEnergy() { return energy; }
    public void setEnergy(int energy) { this.energy = energy; }
    public int getStorage() { return storage; }
    public void setStorage(int storage) { this.storage = storage; }
    public int getJobs() { return jobs; }
    public void setJobs(int jobs) { this.jobs = jobs; }
    public int getHousing() { return housing; }
    public void setHousing(int housing) { this.housing = housing; }
    public String getDefenseClass() { return defenseClass; }
    public void setDefenseClass(String defenseClass) { this.defenseClass = defenseClass == null ? "" : defenseClass; }
    public int getDefenseUnits() { return defenseUnits; }
    public void setDefenseUnits(int defenseUnits) { this.defenseUnits = Math.max(0, defenseUnits); }
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
}