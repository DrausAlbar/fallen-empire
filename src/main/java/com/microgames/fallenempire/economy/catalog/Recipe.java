package com.microgames.fallenempire.economy.catalog;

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
 * Receta de un recurso: qué edificio lo fabrica, con qué ingredientes ({@link RecipeInput}) y qué coproductos da además
 * ({@link RecipeOutput}). Cada recurso tiene como mucho una; puede salir además como coproducto de otras. Las
 * cantidades por lote se equilibrarán más adelante (P5c).
 */
@Entity
@Table(name = "fe_recipe")
public class Recipe {

    public static final String CODE_PREFIX = "REC";
    public static final int MAX_NOTES = 300;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** REC001, REC002…: el código del catálogo original; no cambia. */
    @Column(nullable = false, unique = true, length = 10)
    private String code;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id", nullable = false, unique = true)
    private Resource product;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "building_id", nullable = false)
    private ProductionBuilding building;

    /** Notas de diseño. */
    @Column(nullable = false, length = MAX_NOTES)
    private String notes = "";

    protected Recipe() {
    }

    public Recipe(String code, Resource product) {
        this.code = code;
        this.product = product;
    }

    public Long getId() { return id; }
    public String getCode() { return code; }
    public Resource getProduct() { return product; }
    public ProductionBuilding getBuilding() { return building; }
    public void setBuilding(ProductionBuilding building) { this.building = building; }
    /** Cantidad del producto que sale en cada lote (P5c). */
    @Column(name = "output_quantity", nullable = false, columnDefinition = "DOUBLE NOT NULL DEFAULT 1")
    private double outputQuantity = 1;

    /** Pulsos que tarda un lote con el edificio a nivel 1 y toda su producción en esta receta (P5c). */
    @Column(name = "pulses_per_batch", nullable = false, columnDefinition = "INT NOT NULL DEFAULT 1")
    private int pulsesPerBatch = 1;

    public double getOutputQuantity() { return outputQuantity; }
    public void setOutputQuantity(double outputQuantity) { this.outputQuantity = outputQuantity; }
    public int getPulsesPerBatch() { return pulsesPerBatch; }
    public void setPulsesPerBatch(int pulsesPerBatch) { this.pulsesPerBatch = pulsesPerBatch; }
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
}
