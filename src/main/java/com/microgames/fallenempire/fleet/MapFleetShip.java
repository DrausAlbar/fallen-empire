package com.microgames.fallenempire.fleet;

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

/** Naves de una clase (código de `fe_ship_class`) en una flota del mapa. */
@Entity
@Table(name = "fe_map_fleet_ship", uniqueConstraints = @UniqueConstraint(columnNames = {"fleet_id", "class_code"}))
public class MapFleetShip {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "fleet_id", nullable = false)
    private MapFleet fleet;

    @Column(name = "class_code", nullable = false, length = 40)
    private String classCode;

    @Column(nullable = false)
    private int count;

    /** Daño al casco de combate que aún no ha destruido otra nave (paso 7.2). */
    @Column(name = "hull_damage", nullable = false, columnDefinition = "DOUBLE NOT NULL DEFAULT 0")
    private double hullDamage;

    protected MapFleetShip() {
    }

    public MapFleetShip(MapFleet fleet, String classCode, int count) {
        this.fleet = fleet;
        this.classCode = classCode;
        this.count = count;
    }

    public Long getId() { return id; }
    public MapFleet getFleet() { return fleet; }
    public void setFleet(MapFleet fleet) { this.fleet = fleet; }
    public String getClassCode() { return classCode; }
    public int getCount() { return count; }
    public void setCount(int count) { this.count = count; }
    public double getHullDamage() { return hullDamage; }
    public void setHullDamage(double hullDamage) { this.hullDamage = Math.max(0, hullDamage); }
}