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

    /** Maniobrabilidad: agilidad = velocidad / 100 × maniobrabilidad (lo que esquiva). 0 = sin valor todavía. */
    @Column(nullable = false, columnDefinition = "DOUBLE NOT NULL DEFAULT 0")
    private double maneuverability = 0;

    /** Firma (0-100). Sirve para detección y para la probabilidad de impacto. */
    @Column(nullable = false)
    private int signature;

    /** Unidades de distancia por turno. */
    @Column(nullable = false)
    private int speed;

    /** Velocidad con los postquemadores encendidos (vuelta de una misión); 0 = sin postquemadores. Sale de la propulsión. */
    @Column(nullable = false, columnDefinition = "INT NOT NULL DEFAULT 0")
    private int afterburnerSpeed = 0;

    /** Multiplicador de la firma con los postquemadores encendidos. Sale de la propulsión. */
    @Column(nullable = false, columnDefinition = "DOUBLE NOT NULL DEFAULT 1")
    private double afterburnerSignature = 1;

    @Column(nullable = false)
    private int sensors;

    /** Zonas alrededor en las que da bufos (Capital). */
    @Column(nullable = false)
    private int commandRadius = 0;

    /** Munición por nave que reparte cada turno a los grupos propios en posición a su alcance (capital, apoyo). */
    @Column(nullable = false, columnDefinition = "INT NOT NULL DEFAULT 0")
    private int resupplyAmmo = 0;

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

    /** Tipo de onda de sus sensores (sale del sensor montado: ShipComponents). */
    @Enumerated(EnumType.STRING)
    @Column(length = 20, columnDefinition = "VARCHAR(20) NULL")
    private WaveType waveType;

    public SensorType getSensorType() { return sensorType; }
    public void setSensorType(SensorType sensorType) { this.sensorType = sensorType; }
    public WaveType getWaveType() { return waveType; }
    public void setWaveType(WaveType waveType) { this.waveType = waveType; }

    /**
     * Valor de la clase para el equilibrio (y, en el futuro, su coste): se sembró como firma^0,8 y se guarda para poder
     * ajustarlo a mano. 0 = sin valor todavía. Su rol lo reparte en ataque, resistencia y utilidad (en %).
     */
    @Column(name = "ship_value", nullable = false, columnDefinition = "DOUBLE NOT NULL DEFAULT 0")
    private double value = 0;

    @Column(length = 80, columnDefinition = "VARCHAR(80) NULL")
    private String role;

    @Column(nullable = false, columnDefinition = "INT NOT NULL DEFAULT 0")
    private int offenseShare = 0;

    @Column(nullable = false, columnDefinition = "INT NOT NULL DEFAULT 0")
    private int defenseShare = 0;

    @Column(nullable = false, columnDefinition = "INT NOT NULL DEFAULT 0")
    private int utilityShare = 0;

    public double getValue() { return value; }
    public void setValue(double value) { this.value = value; }
    public String getRole() { return role; }
    public void setRole(String role) { this.role = role; }
    public int getOffenseShare() { return offenseShare; }
    public void setOffenseShare(int offenseShare) { this.offenseShare = offenseShare; }
    public int getDefenseShare() { return defenseShare; }
    public void setDefenseShare(int defenseShare) { this.defenseShare = defenseShare; }
    public int getUtilityShare() { return utilityShare; }
    public void setUtilityShare(int utilityShare) { this.utilityShare = utilityShare; }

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
    public double getManeuverability() { return maneuverability; }
    public void setManeuverability(double maneuverability) { this.maneuverability = maneuverability; }
    public int getSignature() { return signature; }
    public void setSignature(int signature) { this.signature = signature; }
    public int getSpeed() { return speed; }
    public void setSpeed(int speed) { this.speed = speed; }
    public int getAfterburnerSpeed() { return afterburnerSpeed; }
    public void setAfterburnerSpeed(int afterburnerSpeed) { this.afterburnerSpeed = afterburnerSpeed; }
    public double getAfterburnerSignature() { return afterburnerSignature; }
    public void setAfterburnerSignature(double afterburnerSignature) { this.afterburnerSignature = afterburnerSignature; }
    public int getSensors() { return sensors; }
    public void setSensors(int sensors) { this.sensors = sensors; }
    public int getCommandRadius() { return commandRadius; }
    public void setCommandRadius(int commandRadius) { this.commandRadius = commandRadius; }
    public int getResupplyAmmo() { return resupplyAmmo; }
    public void setResupplyAmmo(int resupplyAmmo) { this.resupplyAmmo = resupplyAmmo; }
    public ShipSize getSize() { return size; }
    public void setSize(ShipSize size) { this.size = size; }
}
