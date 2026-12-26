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
 * (Economía → Construcciones). Lo que cuesta y tarda cada nivel, sus mercancías y el mantenimiento salen del coste y el
 * tiempo del nivel 1 (colony.rules.BuildCosts).
 */
@Entity
@Table(name = "fe_construction_type")
public class ConstructionType {

    /** Espacios de trabajo por nivel que admite la herramienta. */
    public static final int MAX_WORK_SPACES = 10;

    public static final int MAX_NAME = 60;
    /** Código del distrito orbital en la lista de distritos. */
    public static final String ORBITAL = "ORB";
    /** Cualquier distrito natural. */
    public static final String ANY_DISTRICT = "*";
    /** Largo de la lista de terrenos. */
    public static final int MAX_DISTRICTS = 80;
    /** Largo de la lista de zonas requeridas. */
    public static final int MAX_ZONES = 120;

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

    /** Categoría elegida en la herramienta; nulo = automática ({@link ConstructionCategory#automatic}). */
    @Enumerated(EnumType.STRING)
    @Column(name = "category", length = 16, columnDefinition = "VARCHAR(16) NULL")
    private ConstructionCategory category;

    /** Edificio de producción del catálogo de economía (solo los de producción). */
    @Column(nullable = false, length = 10)
    private String productionBuilding = "";

    /** Extracción: solo va en la ranura de un yacimiento que saca este edificio, y saca ese yacimiento; con
     * {@link #ambientResource}, al revés. */
    @Column(nullable = false)
    private boolean extraction;

    /** Terrenos donde va, separados por comas: códigos TERnn, "ORB" (distrito orbital) o "*" (cualquiera natural). */
    @Column(nullable = false, length = MAX_DISTRICTS)
    private String districts = "";

    /**
     * Lo que pide en un distrito natural (climas y características ZONnn o terrenos TERnn, separados por comas): basta
     * con que tenga uno. Vacío: cualquiera. No cuenta en el orbital.
     */
    @Column(name = "required_zones", nullable = false, length = MAX_ZONES,
            columnDefinition = "VARCHAR(" + MAX_ZONES + ") NOT NULL DEFAULT ''")
    private String requiredZones = "";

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

    /** Para qué vale ese espacio: general, de un tipo o repartido entre todos. */
    @Enumerated(EnumType.STRING)
    @Column(name = "storage_space", nullable = false, length = 16,
            columnDefinition = "VARCHAR(16) NOT NULL DEFAULT 'GENERAL'")
    private StorageSpace storageSpace = StorageSpace.GENERAL;

    /** Si gasta también las reservas de infraestructura ({@link ReserveKind}) cuando se acaba lo del almacén; los edificios,
     * de partida, no. */
    @Column(name = "uses_reserves", nullable = false, columnDefinition = "BOOLEAN NOT NULL DEFAULT FALSE")
    private boolean usesReserves;

    /** Habitantes que aloja por nivel (paso 4.4). */
    @Column(nullable = false)
    private int housing;

    /** Espacios de trabajo por nivel: en cada uno cabe un grupo de trabajadores (colony.rules.Workforce). */
    @Column(nullable = false, columnDefinition = "INT NOT NULL DEFAULT 0")
    private int jobs;

    /** Defensas (paso 7.4): clase estática del catálogo de naves que pone en combate cada nivel. */
    @Column(name = "defense_class", nullable = false, length = 40, columnDefinition = "VARCHAR(40) NOT NULL DEFAULT ''")
    private String defenseClass = "";

    /** Defensas: unidades de esa clase por nivel. */
    @Column(name = "defense_units", nullable = false, columnDefinition = "INT NOT NULL DEFAULT 0")
    private int defenseUnits;

    /** Créditos que da por nivel en cada pulso económico (el centro de gobierno local). */
    @Column(name = "credits_per_level", nullable = false, columnDefinition = "INT NOT NULL DEFAULT 0")
    private int creditsPerLevel;

    /** Climas, características o terrenos en los que no se construye (en un distrito natural con alguna de ellas), separadas por comas. */
    @Column(name = "excluded_zones", nullable = false, length = MAX_ZONES,
            columnDefinition = "VARCHAR(" + MAX_ZONES + ") NOT NULL DEFAULT ''")
    private String excludedZones = "";

    /**
     * Código de la construcción a la que sustituye (la granja hidropónica, a la granja): en un distrito natural solo va
     * donde esa no se puede construir. No cuenta en el orbital. Vacío: no sustituye a ninguna.
     */
    @Column(name = "instead_of", nullable = false, length = 10, columnDefinition = "VARCHAR(10) NOT NULL DEFAULT ''")
    private String insteadOf = "";

    /** Si la energía que genera depende del sol de la estrella (las plantas eléctricas; no el gobierno ni la geotérmica). */
    @Column(nullable = false, columnDefinition = "BOOLEAN NOT NULL DEFAULT TRUE")
    private boolean solar = true;

    /** Extracción: recurso que sale además de lo extraído, o vacío (hoy, ninguna del borrador). */
    @Column(name = "extraction_coproduct", nullable = false, length = 10,
            columnDefinition = "VARCHAR(10) NOT NULL DEFAULT ''")
    private String extractionCoproduct = "";

    /** Cantidad del coproducto de extracción por cada unidad extraída. */
    @Column(name = "extraction_coproduct_ratio", nullable = false, columnDefinition = "DOUBLE NOT NULL DEFAULT 0")
    private double extractionCoproductRatio;

    /**
     * Extracción sin yacimiento: el recurso que saca del entorno (la desalinizadora, agua del mar), con el rendimiento de
     * un yacimiento normal y solo en una ranura sin yacimiento. Vacío: saca el yacimiento de su ranura.
     */
    @Column(name = "ambient_resource", nullable = false, length = 10,
            columnDefinition = "VARCHAR(10) NOT NULL DEFAULT ''")
    private String ambientResource = "";

    /**
     * Si trabaja al aire libre (la granja): solo en distritos con un clima de planeta habitable
     * (map.catalog.DistrictRules.openAir).
     */
    @Column(name = "open_air", nullable = false, columnDefinition = "BOOLEAN NOT NULL DEFAULT FALSE")
    private boolean openAir;

    /** Lo que suma a la producción (extracción y recetas) de los edificios de su distrito, en %: el gobierno de distrito a nivel
     * máximo (a los demás, menos: colony.rules.DistrictBonus). */
    @Column(name = "district_production_percent", nullable = false, columnDefinition = "INT NOT NULL DEFAULT 0")
    private int districtProductionPercent;

    /** Mantenimiento en créditos por nivel y pulso; nulo = automático (colony.rules.BuildCosts). */
    @Column(name = "upkeep", columnDefinition = "DOUBLE NULL")
    private Double upkeep;

    @Column(nullable = false, length = 500)
    private String notes = "";

    protected ConstructionType() {
    }

    public ConstructionType(String code, String name, ConstructionKind kind) {
        this.code = code;
        this.name = name;
        this.kind = kind;
    }

    /** Los terrenos de la lista. */
    public List<String> districtCodes() {
        return Arrays.stream(districts.split(",")).map(String::trim).filter(s -> !s.isEmpty()).toList();
    }

    public Long getId() { return id; }
    public String getCode() { return code; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public ConstructionKind getKind() { return kind; }
    public void setKind(ConstructionKind kind) { this.kind = kind; }
    /** Su categoría: la elegida o, si no hay, la automática. */
    public ConstructionCategory getCategory() { return category == null ? ConstructionCategory.automatic(this) : category; }
    /** La elegida en la herramienta, o nulo si es la automática. */
    public ConstructionCategory getChosenCategory() { return category; }
    public void setCategory(ConstructionCategory category) { this.category = category; }
    public String getProductionBuilding() { return productionBuilding; }
    public void setProductionBuilding(String productionBuilding) { this.productionBuilding = productionBuilding; }
    public boolean isExtraction() { return extraction; }
    public void setExtraction(boolean extraction) { this.extraction = extraction; }
    /** Las zonas requeridas, en lista (vacía: cualquiera). */
    public List<String> requiredZoneCodes() {
        return Arrays.stream(requiredZones.split(",")).map(String::trim).filter(s -> !s.isEmpty()).toList();
    }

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
    public StorageSpace getStorageSpace() { return storageSpace; }
    public void setStorageSpace(StorageSpace space) { this.storageSpace = space == null ? StorageSpace.GENERAL : space; }
    public boolean isUsesReserves() { return usesReserves; }
    public void setUsesReserves(boolean usesReserves) { this.usesReserves = usesReserves; }
    public int getJobs() { return jobs; }
    public void setJobs(int jobs) { this.jobs = jobs; }
    public int getHousing() { return housing; }
    public void setHousing(int housing) { this.housing = housing; }
    public String getDefenseClass() { return defenseClass; }
    public void setDefenseClass(String defenseClass) { this.defenseClass = defenseClass == null ? "" : defenseClass; }
    public int getDefenseUnits() { return defenseUnits; }
    public void setDefenseUnits(int defenseUnits) { this.defenseUnits = Math.max(0, defenseUnits); }
    public String getRequiredZones() { return requiredZones; }
    public void setRequiredZones(String requiredZones) { this.requiredZones = requiredZones == null ? "" : requiredZones; }
    public int getCreditsPerLevel() { return creditsPerLevel; }
    public void setCreditsPerLevel(int creditsPerLevel) { this.creditsPerLevel = Math.max(0, creditsPerLevel); }
    /** Las zonas excluidas, en lista. */
    public List<String> excludedZoneCodes() {
        return Arrays.stream(excludedZones.split(",")).map(String::trim).filter(s -> !s.isEmpty()).toList();
    }

    public String getExcludedZones() { return excludedZones; }
    public void setExcludedZones(String excludedZones) { this.excludedZones = excludedZones == null ? "" : excludedZones; }
    public String getInsteadOf() { return insteadOf; }
    public void setInsteadOf(String code) { this.insteadOf = code == null ? "" : code; }
    public boolean isSolar() { return solar; }
    public void setSolar(boolean solar) { this.solar = solar; }
    public boolean isOpenAir() { return openAir; }
    public void setOpenAir(boolean openAir) { this.openAir = openAir; }
    public int getDistrictProductionPercent() { return districtProductionPercent; }
    public void setDistrictProductionPercent(int percent) { this.districtProductionPercent = Math.max(0, percent); }
    public String getExtractionCoproduct() { return extractionCoproduct; }
    public void setExtractionCoproduct(String code) { this.extractionCoproduct = code == null ? "" : code; }
    public double getExtractionCoproductRatio() { return extractionCoproductRatio; }
    public void setExtractionCoproductRatio(double ratio) { this.extractionCoproductRatio = Math.max(0, ratio); }
    public String getAmbientResource() { return ambientResource; }
    public void setAmbientResource(String code) { this.ambientResource = code == null ? "" : code; }
    /** Si es un extractor que saca su recurso del entorno y no de un yacimiento. */
    public boolean drawsAmbient() { return extraction && !ambientResource.isEmpty(); }
    public Double getUpkeep() { return upkeep; }
    public void setUpkeep(Double upkeep) { this.upkeep = upkeep; }
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
}