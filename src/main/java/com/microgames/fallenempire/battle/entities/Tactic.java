package com.microgames.fallenempire.battle.entities;

import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;

/**
 * Táctica de una clase de nave: bonificaciones constantes del grupo mientras está activa. Se mantiene hasta que el
 * jugador elige otra; al elegirla se cancela la anterior y la nueva se activa tras activationTicks ticks.
 */
@Entity
@Table(name = "fe_tactic")
public class Tactic {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 40)
    private String code;

    @Column(nullable = false, length = 60)
    private String name;

    @Column(length = 500)
    private String description;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "ship_class_id")
    private ShipClass shipClass;

    /** Ticks desde que se elige hasta que se activa. */
    @Column(nullable = false, columnDefinition = "INT NOT NULL DEFAULT 12")
    private int activationTicks = 12;

    /** La que tiene cada grupo de la clase al empezar la batalla (activa desde el principio). */
    @Column(nullable = false, columnDefinition = "BIT NOT NULL DEFAULT 0")
    private boolean defaultTactic;

    /** Solo naves con bahías: qué hacen primero, reparar o reabastecer (null = reparar). */
    @Enumerated(EnumType.STRING)
    @Column(name = "service_priority", columnDefinition = "VARCHAR(10)")
    private ServicePriority servicePriority;

    @OneToMany(mappedBy = "tactic", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<TacticModifier> modifiers = new ArrayList<>();

    public Long getId() { return id; }
    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public ShipClass getShipClass() { return shipClass; }
    public void setShipClass(ShipClass shipClass) { this.shipClass = shipClass; }
    public int getActivationTicks() { return activationTicks; }
    public void setActivationTicks(int activationTicks) { this.activationTicks = activationTicks; }
    public boolean isDefaultTactic() { return defaultTactic; }
    public void setDefaultTactic(boolean defaultTactic) { this.defaultTactic = defaultTactic; }
    public ServicePriority getServicePriority() { return servicePriority; }
    public void setServicePriority(ServicePriority servicePriority) { this.servicePriority = servicePriority; }
    public List<TacticModifier> getModifiers() { return modifiers; }
}
