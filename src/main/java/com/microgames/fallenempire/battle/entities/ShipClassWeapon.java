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
 * Armas de cada clase: dos ranuras, cada una con un tipo de arma y su número de montajes.
 */
@Entity
@Table(name = "fe_ship_class_weapon",
       uniqueConstraints = @UniqueConstraint(columnNames = { "ship_class_id", "slot" }))
public class ShipClassWeapon {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "ship_class_id")
    private ShipClass shipClass;

    /** 1 o 2. */
    @Column(nullable = false)
    private int slot;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "weapon_id")
    private Weapon weapon;

    /** Número de montajes: el daño depende de la cantidad de armas. */
    @Column(nullable = false)
    private int mounts;

    public Long getId() { return id; }
    public ShipClass getShipClass() { return shipClass; }
    public void setShipClass(ShipClass shipClass) { this.shipClass = shipClass; }
    public int getSlot() { return slot; }
    public void setSlot(int slot) { this.slot = slot; }
    public Weapon getWeapon() { return weapon; }
    public void setWeapon(Weapon weapon) { this.weapon = weapon; }
    public int getMounts() { return mounts; }
    public void setMounts(int mounts) { this.mounts = mounts; }
}
