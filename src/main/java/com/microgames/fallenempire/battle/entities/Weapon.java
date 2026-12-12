package com.microgames.fallenempire.battle.entities;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Catálogo de armas.
 */
@Entity
@Table(name = "fe_weapon")
public class Weapon {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 40)
    private String code;

    @Column(nullable = false, length = 80)
    private String name;

    /** Daño por montaje y turno de disparo. */
    @Column(nullable = false)
    private double damage;

    /** Se compara con el blindaje del objetivo (factor con suelo). */
    @Column(nullable = false)
    private double penetration;

    /** Seguimiento 0-1: cuánto se ignora la evasión del objetivo. */
    @Column(nullable = false)
    private double tracking;

    /** Precisión base 0-1. */
    @Column(nullable = false)
    private double accuracy;

    /** Alcance en zonas: 0 misma, 1 vecina, 2 ..., 4 línea a línea. */
    @Column(nullable = false)
    private int rangeZones;

    /** 0 = cada turno, 1 = cada 2 turnos, 2 = cada 3... */
    @Column(nullable = false)
    private int cooldownTurns = 0;

    /** Misiles y cazas: las defensas activas pueden anularlos. */
    @Column(nullable = false)
    private boolean interceptable = false;

    /** Visibilidad mínima del objetivo: 1 = solo posición, 2 = identificado. */
    @Column(nullable = false)
    private int minVisibility = 2;

    /** Disparos interceptables por montaje y turno (antiaéreo). */
    @Column(nullable = false)
    private int interceptCapacity = 0;

    @Column(nullable = false)
    private double supplyPerShot = 0.0;

    public Long getId() { return id; }
    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public double getDamage() { return damage; }
    public void setDamage(double damage) { this.damage = damage; }
    public double getPenetration() { return penetration; }
    public void setPenetration(double penetration) { this.penetration = penetration; }
    public double getTracking() { return tracking; }
    public void setTracking(double tracking) { this.tracking = tracking; }
    public double getAccuracy() { return accuracy; }
    public void setAccuracy(double accuracy) { this.accuracy = accuracy; }
    public int getRangeZones() { return rangeZones; }
    public void setRangeZones(int rangeZones) { this.rangeZones = rangeZones; }
    public int getCooldownTurns() { return cooldownTurns; }
    public void setCooldownTurns(int cooldownTurns) { this.cooldownTurns = cooldownTurns; }
    public boolean isInterceptable() { return interceptable; }
    public void setInterceptable(boolean interceptable) { this.interceptable = interceptable; }
    public int getMinVisibility() { return minVisibility; }
    public void setMinVisibility(int minVisibility) { this.minVisibility = minVisibility; }
    public int getInterceptCapacity() { return interceptCapacity; }
    public void setInterceptCapacity(int interceptCapacity) { this.interceptCapacity = interceptCapacity; }
    public double getSupplyPerShot() { return supplyPerShot; }
    public void setSupplyPerShot(double supplyPerShot) { this.supplyPerShot = supplyPerShot; }
}
