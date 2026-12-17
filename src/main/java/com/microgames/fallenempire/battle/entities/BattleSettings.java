package com.microgames.fallenempire.battle.entities;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Ajustes generales de las batallas, editables en la herramienta de administración. Hay una sola fila (la crea el
 * seeder).
 */
@Entity
@Table(name = "fe_battle_settings")
public class BattleSettings {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Suministros con los que empieza cada bando (pagan la munición que se repone). */
    @Column(nullable = false, columnDefinition = "DOUBLE NOT NULL DEFAULT 1000")
    private double initialSupplies = 1000;

    public Long getId() { return id; }
    public double getInitialSupplies() { return initialSupplies; }
    public void setInitialSupplies(double initialSupplies) { this.initialSupplies = initialSupplies; }
}
