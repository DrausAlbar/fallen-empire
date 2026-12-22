package com.microgames.fallenempire.economy.catalog;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Familia de recursos extraíbles (menas metálicas, minerales, gases, agua, agrícolas). La riqueza de los sectores va
 * por familia, y cada tipo de distrito dice de qué familias es su fuente. Un recurso con familia es extraíble: sale
 * en las fuentes de los planetas.
 */
@Entity
@Table(name = "fe_resource_family")
public class ResourceFamily {

    public static final String CODE_PREFIX = "FAM";
    public static final int MAX_NAME = 60;
    public static final int MAX_NOTES = 300;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** FAM01, FAM02…: lo asigna la herramienta y no cambia. */
    @Column(nullable = false, unique = true, length = 10)
    private String code;

    @Column(nullable = false, unique = true, length = MAX_NAME)
    private String name;

    @Column(nullable = false, length = MAX_NOTES)
    private String notes = "";

    protected ResourceFamily() {
    }

    public ResourceFamily(String code, String name) {
        this.code = code;
        this.name = name;
    }

    public Long getId() { return id; }
    public String getCode() { return code; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
}
