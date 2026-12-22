package com.microgames.fallenempire.economy.catalog;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Edificio de producción del catálogo de economía: extrae o genera recursos sin receta ({@link Resource#getExtractionBuilding})
 * o fabrica los productos de sus recetas ({@link Recipe#getBuilding}). Lo que produce no se guarda aquí: sale de esas dos
 * relaciones, así nunca se contradice con las recetas.
 */
@Entity
@Table(name = "fe_production_building")
public class ProductionBuilding {

    public static final String CODE_PREFIX = "BLD";
    public static final int MAX_NAME = 80;
    public static final int MAX_FUNCTION = 40;
    /** Borrador de extracción por nivel y pulso. */
    public static final double DEFAULT_EXTRACTION_PER_PULSE = 10;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** BLD001, BLD002…: el código del catálogo original; no cambia. */
    @Column(nullable = false, unique = true, length = 10)
    private String code;

    @Column(nullable = false, unique = true, length = MAX_NAME)
    private String name;

    /** Para qué sirve (Extracción, Refinado, Tecnología…). */
    @Column(name = "building_function", nullable = false, length = MAX_FUNCTION)
    private String function = "";

    protected ProductionBuilding() {
    }

    public ProductionBuilding(String code, String name, String function) {
        this.code = code;
        this.name = name;
        this.function = function;
    }

    public Long getId() { return id; }
    public String getCode() { return code; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    /** Lo que saca de su fuente por nivel y pulso un edificio de extracción, con riqueza 100 % (P5c). */
    @Column(name = "extraction_per_pulse", nullable = false, columnDefinition = "DOUBLE NOT NULL DEFAULT 10")
    private double extractionPerPulse = DEFAULT_EXTRACTION_PER_PULSE;

    public double getExtractionPerPulse() { return extractionPerPulse; }
    public void setExtractionPerPulse(double extractionPerPulse) { this.extractionPerPulse = extractionPerPulse; }
    public String getFunction() { return function; }
    public void setFunction(String function) { this.function = function; }
}
