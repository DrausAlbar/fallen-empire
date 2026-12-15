package com.microgames.fallenempire.battle.entities;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Catálogo de clases de nave.
 */
@Entity
@Table(name = "fe_ship_class")
public class ShipClass {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 30)
    private String code;

    @Column(nullable = false, length = 60)
    private String name;

    /** Casco por nave. Solo se regenera en Retaguardia (mecánica pendiente). */
    @Column(nullable = false)
    private int hull;

    /** Escudo máximo por nave. */
    @Column(nullable = false)
    private int shield;

    /** Escudo regenerado por tic, tras el cálculo de batalla. */
    @Column(nullable = false)
    private int shieldRegen = 0;

    /** Blindaje: se compara con la penetración del arma. */
    @Column(nullable = false)
    private int armor;

    /** Evasión/agilidad (0-100). */
    @Column(nullable = false)
    private int evasion;

    /** Firma (0-100). Sirve para detección y para la probabilidad de impacto. */
    @Column(nullable = false)
    private int signature;

    /** Unidades de distancia por turno. */
    @Column(nullable = false)
    private int speed;

    @Column(nullable = false)
    private int sensors;

    /** Progreso de adquisición de objetivo que gana por turno (0-1). */
    @Column(nullable = false)
    private double acquisition;

    /** Zonas alrededor en las que da bufos (Capital). */
    @Column(nullable = false)
    private int commandRadius = 0;

    /** Suministros que aporta por turno (naves de carga en Reserva). */
    @Column(nullable = false)
    private int supplyPerTurn = 0;

    /** Lo que se ve del grupo con poca información; también decide cuánta información pierde el enemigo si retrocede. */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10, columnDefinition = "VARCHAR(10) NOT NULL DEFAULT 'MEDIUM'")
    private ShipSize size = ShipSize.MEDIUM;

    /**
     * Defensa propia contra misiles: probabilidad máxima (con el misil lanzado desde lejos) de que la nave lo esquive
     * o lo derribe. Solo protege al propio grupo; los destructores protegen la zona con su antiaéreo.
     */
    @Column(nullable = false, columnDefinition = "DOUBLE NOT NULL DEFAULT 0")
    private double missileDefense = 0;

    /**
     * Dureza del escudo (0-100): frente a la penetración del arma decide qué parte del daño atraviesa el escudo. Es
     * independiente de la cantidad de escudo ('shield'), que solo dice cuánto daño absorbe.
     */
    @Column(nullable = false, columnDefinition = "DOUBLE NOT NULL DEFAULT 0")
    private double shieldHardness = 0;

    public double getShieldHardness() { return shieldHardness; }
    public void setShieldHardness(double shieldHardness) { this.shieldHardness = shieldHardness; }

    /** Tipo de sensores: con 'sensors' (la potencia) decide la información que el grupo obtiene según la distancia. */
    @Enumerated(EnumType.STRING)
    @Column(length = 20, columnDefinition = "VARCHAR(20)")
    private SensorType sensorType;

    public SensorType getSensorType() { return sensorType; }
    public void setSensorType(SensorType sensorType) { this.sensorType = sensorType; }

    public double getMissileDefense() { return missileDefense; }
    public void setMissileDefense(double missileDefense) { this.missileDefense = missileDefense; }

    public Long getId() { return id; }
    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public int getHull() { return hull; }
    public void setHull(int hull) { this.hull = hull; }
    public int getShield() { return shield; }
    public void setShield(int shield) { this.shield = shield; }
    public int getShieldRegen() { return shieldRegen; }
    public void setShieldRegen(int shieldRegen) { this.shieldRegen = shieldRegen; }
    public int getArmor() { return armor; }
    public void setArmor(int armor) { this.armor = armor; }
    public int getEvasion() { return evasion; }
    public void setEvasion(int evasion) { this.evasion = evasion; }
    public int getSignature() { return signature; }
    public void setSignature(int signature) { this.signature = signature; }
    public int getSpeed() { return speed; }
    public void setSpeed(int speed) { this.speed = speed; }
    public int getSensors() { return sensors; }
    public void setSensors(int sensors) { this.sensors = sensors; }
    public double getAcquisition() { return acquisition; }
    public void setAcquisition(double acquisition) { this.acquisition = acquisition; }
    public int getCommandRadius() { return commandRadius; }
    public void setCommandRadius(int commandRadius) { this.commandRadius = commandRadius; }
    public int getSupplyPerTurn() { return supplyPerTurn; }
    public void setSupplyPerTurn(int supplyPerTurn) { this.supplyPerTurn = supplyPerTurn; }
    public ShipSize getSize() { return size; }
    public void setSize(ShipSize size) { this.size = size; }
}
