package com.microgames.fallenempire.map.catalog;

import jakarta.persistence.Column;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.MappedSuperclass;

/**
 * Ficha del catálogo de lugares (plantilla de galaxia, tipo de sector, de estrella, de planeta…): código fijo, nombre
 * y notas. Las relaciones entre fichas van por código (los porcentajes, en {@link PlaceWeight}).
 */
@MappedSuperclass
public abstract class PlaceEntry {

    public static final int MAX_NAME = 60;
    public static final int MAX_NOTES = 300;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** EST01, PLA03…: lo asigna la herramienta y no cambia. */
    @Column(nullable = false, unique = true, length = 10)
    private String code;

    @Column(nullable = false, unique = true, length = MAX_NAME)
    private String name;

    /** Descripción o efecto, para el personal. */
    @Column(nullable = false, length = MAX_NOTES)
    private String notes = "";

    protected PlaceEntry() {
    }

    protected PlaceEntry(String code, String name) {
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
