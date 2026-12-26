package com.microgames.fallenempire.economy.catalog;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/**
 * Recurso del catálogo de economía (docs/plan-colonias.md, P5; diseño original en
 * docs/catalogo_economia_espacial_reparado.ods). Su origen es una receta ({@link Recipe}, si se fabrica), un edificio
 * que lo extrae, lo cultiva o lo genera ({@link #getExtractionBuilding}, materias primas y energía) o ninguno (los de progreso).
 * Se edita en la herramienta de administración (pestaña Recursos).
 */
@Entity
@Table(name = "fe_resource")
public class Resource {

    public static final String CODE_PREFIX = "RES";
    public static final int MAX_NAME = 80;
    public static final int MAX_SUBCATEGORY = 60;
    public static final int MAX_NOTES = 300;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** RES000, RES001…: el código del catálogo original; no cambia. */
    @Column(nullable = false, unique = true, length = 10)
    private String code;

    @Column(nullable = false, unique = true, length = MAX_NAME)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, columnDefinition = "VARCHAR(10) NOT NULL")
    private ResourceTier tier;

    @Enumerated(EnumType.STRING)
    @Column(name = "resource_group", nullable = false, columnDefinition = "VARCHAR(20) NOT NULL")
    private ResourceGroup group;

    /** Subcategoría libre (Mena metálica, Gas, Semiconductor…). */
    @Column(nullable = false, length = MAX_SUBCATEGORY)
    private String subcategory = "";

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, columnDefinition = "VARCHAR(10) NOT NULL")
    private ResourceUnit unit;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, columnDefinition = "VARCHAR(10) NOT NULL")
    private ResourceScope scope;

    /** Solo las mercancías; null en los que no se comercian. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "market_group_id")
    private MarketGroup marketGroup;

    /** Volatilidad sugerida del precio; null en los que no se comercian. */
    @Enumerated(EnumType.STRING)
    @Column(columnDefinition = "VARCHAR(10)")
    private Rating volatility;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, columnDefinition = "VARCHAR(10) NOT NULL")
    private Rating strategicValue;

    /** Edificio que lo extrae o lo genera sin receta (mina, gasífera, planta eléctrica…); null si no. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "extraction_building_id")
    private ProductionBuilding extractionBuilding;

    /** Familia, solo en los extraíbles (salen en las fuentes de los planetas); null en los demás. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "family_id")
    private ResourceFamily family;

    @Column(nullable = false, length = MAX_NOTES)
    private String notes = "";

    protected Resource() {
    }

    public Resource(String code) {
        this.code = code;
    }

    public Long getId() { return id; }
    public String getCode() { return code; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public ResourceTier getTier() { return tier; }
    public void setTier(ResourceTier tier) { this.tier = tier; }
    public ResourceGroup getGroup() { return group; }
    public void setGroup(ResourceGroup group) { this.group = group; }
    public String getSubcategory() { return subcategory; }
    public void setSubcategory(String subcategory) { this.subcategory = subcategory; }
    public ResourceUnit getUnit() { return unit; }
    public void setUnit(ResourceUnit unit) { this.unit = unit; }
    public ResourceScope getScope() { return scope; }
    public void setScope(ResourceScope scope) { this.scope = scope; }
    public MarketGroup getMarketGroup() { return marketGroup; }
    public void setMarketGroup(MarketGroup marketGroup) { this.marketGroup = marketGroup; }
    public Rating getVolatility() { return volatility; }
    public void setVolatility(Rating volatility) { this.volatility = volatility; }
    public Rating getStrategicValue() { return strategicValue; }
    public void setStrategicValue(Rating strategicValue) { this.strategicValue = strategicValue; }
    public ProductionBuilding getExtractionBuilding() { return extractionBuilding; }
    public void setExtractionBuilding(ProductionBuilding extractionBuilding) { this.extractionBuilding = extractionBuilding; }
    /** Precio base de una materia prima (los que no tienen receta); null = por definir (P5c). */
    @Column(name = "base_price", columnDefinition = "DOUBLE NULL")
    private Double basePrice;

    /** Necesidad de la población que cubre; null = ninguna (P5f). */
    @Enumerated(EnumType.STRING)
    @Column(name = "need_tier", length = 10, columnDefinition = "VARCHAR(10) NULL")
    private NeedTier needTier;

    /** Consumo por cada 1000 habitantes y pulso, si cubre una necesidad. */
    @Column(name = "need_per_1000", nullable = false, columnDefinition = "DOUBLE NOT NULL DEFAULT 0")
    private double needPer1000;

    /** Tipo de almacén elegido en la herramienta; nulo = el de su grupo ({@link StorageType#automatic}). */
    @Enumerated(EnumType.STRING)
    @Column(name = "storage_type", length = 16, columnDefinition = "VARCHAR(16) NULL")
    private StorageType storageType;

    /** El almacén en el que se guarda: el elegido o, si no hay, el de su grupo. */
    public StorageType getStorageType() { return storageType == null ? StorageType.automatic(group) : storageType; }
    /** El elegido en la herramienta, o nulo si es el automático. */
    public StorageType getChosenStorageType() { return storageType; }
    public void setStorageType(StorageType storageType) { this.storageType = storageType; }
    public Double getBasePrice() { return basePrice; }
    public void setBasePrice(Double basePrice) { this.basePrice = basePrice; }
    public NeedTier getNeedTier() { return needTier; }
    public void setNeedTier(NeedTier needTier) { this.needTier = needTier; }
    public double getNeedPer1000() { return needPer1000; }
    public void setNeedPer1000(double needPer1000) { this.needPer1000 = needPer1000; }
    /**
     * Si se cultiva o se cría: lo da un edificio sin receta ni yacimiento (la granja). Un extraíble con familia sale de
     * los yacimientos; la energía, que no es mercancía, tampoco cuenta.
     */
    public boolean isCultivated() {
        return extractionBuilding != null && family == null && scope == ResourceScope.GOOD;
    }

    public ResourceFamily getFamily() { return family; }
    public void setFamily(ResourceFamily family) { this.family = family; }
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
}
