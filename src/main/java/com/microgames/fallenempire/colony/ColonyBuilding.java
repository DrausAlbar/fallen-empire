package com.microgames.fallenempire.colony;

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
 * Un edificio en una ranura de una colonia: posición del distrito (0 = orbital), ranura, tipo de construcción y nivel
 * (docs/plan-colonias.md 6.2, paso 4.3).
 */
@Entity
@Table(name = "fe_colony_building",
        uniqueConstraints = @UniqueConstraint(columnNames = { "colony_id", "position", "slot" }))
public class ColonyBuilding {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "colony_id", nullable = false)
    private Colony colony;

    @Column(nullable = false)
    private int position;

    @Column(nullable = false)
    private int slot;

    @Column(name = "type_code", nullable = false, length = 10)
    private String typeCode;

    @Column(nullable = false)
    private int level;

    /** Grupos de trabajadores que el jugador ha puesto en cada receta: "REC001=3;REC002=1" (vacío = se reparten solos,
     * colony.rules.RecipeCrews). Vale como proporción: las partidas antiguas guardan porcentajes. */
    @Column(nullable = false, length = 500, columnDefinition = "VARCHAR(500) NOT NULL DEFAULT ''")
    private String allocation = "";

    /** Lo que lleva hecho del lote en curso de cada receta: "REC001=0.4;REC002=0.1". */
    @Column(nullable = false, length = 500, columnDefinition = "VARCHAR(500) NOT NULL DEFAULT ''")
    private String progress = "";

    /** Receta en la que está especializado (colony.rules.SpecializationRules) o, en un gobierno de distrito, el nombre de
     * la especialización de su distrito (colony.catalog.DistrictSpecialization); o vacío. */
    @Column(nullable = false, length = 10, columnDefinition = "VARCHAR(10) NOT NULL DEFAULT ''")
    private String specialization = "";

    /** Grupos de trabajadores que ha fijado el jugador, o null si se asignan solos (colony.rules.Workforce). */
    @Column(name = "wanted_workers", columnDefinition = "INT NULL")
    private Integer wantedWorkers;

    /** Defensas (paso 7.4): unidades destruidas en combate que aún no se han reparado. */
    @Column(name = "defense_lost", nullable = false, columnDefinition = "INT NOT NULL DEFAULT 0")
    private int defenseLost;

    /** Defensas: daño al casco de combate que aún no ha destruido otra unidad. */
    @Column(name = "defense_damage", nullable = false, columnDefinition = "DOUBLE NOT NULL DEFAULT 0")
    private double defenseDamage;

    protected ColonyBuilding() {
    }

    public ColonyBuilding(Colony colony, int position, int slot, String typeCode, int level) {
        this.colony = colony;
        this.position = position;
        this.slot = slot;
        this.typeCode = typeCode;
        this.level = level;
    }

    public Long getId() { return id; }
    public Colony getColony() { return colony; }
    public int getPosition() { return position; }
    public int getSlot() { return slot; }
    public String getTypeCode() { return typeCode; }
    public int getLevel() { return level; }
    public String getAllocation() { return allocation; }
    public void setAllocation(String allocation) { this.allocation = allocation; }
    public String getProgress() { return progress; }
    public void setProgress(String progress) { this.progress = progress; }
    public String getSpecialization() { return specialization; }
    public void setSpecialization(String code) { this.specialization = code == null ? "" : code; }
    public void setLevel(int level) { this.level = level; }
    public Integer getWantedWorkers() { return wantedWorkers; }
    public void setWantedWorkers(Integer groups) { this.wantedWorkers = groups; }
    public int getDefenseLost() { return defenseLost; }
    public void setDefenseLost(int defenseLost) { this.defenseLost = Math.max(0, defenseLost); }
    public double getDefenseDamage() { return defenseDamage; }
    public void setDefenseDamage(double defenseDamage) { this.defenseDamage = Math.max(0, defenseDamage); }
}