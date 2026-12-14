package com.microgames.fallenempire.battle.entities;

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
 * Tabla de alcances: eficacia de un arma a cada distancia efectiva (0 = misma zona, 1 = vecina...).
 * Multiplica la probabilidad de impacto; una distancia sin fila (o con 0) está fuera de alcance.
 * Así cada arma tiene su distancia preferida: los autocañones rinden en su zona y muy poco en la vecina,
 * los misiles rinden mal a quemarropa y mejor algo más lejos.
 */
@Entity
@Table(name = "fe_weapon_range",
       uniqueConstraints = @UniqueConstraint(columnNames = { "weapon_id", "distance" }))
public class WeaponRange {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "weapon_id")
    private Weapon weapon;

    @Column(nullable = false)
    private int distance;

    /** 0-1: fracción de la precisión que conserva a esa distancia. */
    @Column(nullable = false)
    private double efficiency;

    public Long getId() { return id; }
    public Weapon getWeapon() { return weapon; }
    public void setWeapon(Weapon weapon) { this.weapon = weapon; }
    public int getDistance() { return distance; }
    public void setDistance(int distance) { this.distance = distance; }
    public double getEfficiency() { return efficiency; }
    public void setEfficiency(double efficiency) { this.efficiency = efficiency; }
}
