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
 * Pieza de equipamiento del catálogo (fe_equipment). Un sensor tiene su tipo (cuánto conserva por zona de distancia)
 * y su potencia; un propulsor, su empuje. Los valores de la nave salen de lo que lleva montado (ShipComponents). Los
 * demás tipos (maniobras, generador de escudo) usarán sus propios valores cuando existan.
 */
@Entity
@Table(name = "fe_equipment")
public class Equipment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 40)
    private String code;

    @Column(nullable = false, length = 80)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30, columnDefinition = "VARCHAR(30) NOT NULL")
    private EquipmentType type;

    /** Potencia: en los sensores, el tope de información a distancia 0 contra un blanco de firma 100. */
    @Column(nullable = false, columnDefinition = "DOUBLE NOT NULL DEFAULT 0")
    private double power = 0;

    /** Solo computadoras de tiro: canales de seguimiento (blancos que sigue a la vez). */
    @Column(nullable = false, columnDefinition = "INT NOT NULL DEFAULT 0")
    private int channels = 0;

    /** Solo computadoras de tiro: fijación que gana por turno sobre cada blanco seguido (0-1). */
    @Column(nullable = false, columnDefinition = "DOUBLE NOT NULL DEFAULT 0")
    private double acquisition = 0;

    /** Solo sensores: proximidad, largo alcance o red de mando. */
    @Enumerated(EnumType.STRING)
    @Column(length = 20, columnDefinition = "VARCHAR(20) NULL")
    private SensorType sensorType;

    /** Solo sensores: tipo de onda (qué firmas ven bien). */
    @Enumerated(EnumType.STRING)
    @Column(length = 20, columnDefinition = "VARCHAR(20) NULL")
    private WaveType waveType;

    /** Solo propulsión: empuje por propulsor. Velocidad = 100 × √(empuje total / firma). */
    @Column(nullable = false, columnDefinition = "DOUBLE NOT NULL DEFAULT 0")
    private double thrust = 0;

    /** Solo propulsión: multiplicador del empuje con los postquemadores encendidos (1 = sin postquemadores). */
    @Column(nullable = false, columnDefinition = "DOUBLE NOT NULL DEFAULT 1")
    private double afterburnerThrust = 1;

    /** Solo propulsión: multiplicador de la firma con los postquemadores encendidos. */
    @Column(nullable = false, columnDefinition = "DOUBLE NOT NULL DEFAULT 1")
    private double afterburnerSignature = 1;

    /** Valor de la pieza (coste futuro), para el equilibrio. */
    @Column(name = "equipment_value", nullable = false, columnDefinition = "DOUBLE NOT NULL DEFAULT 0")
    private double value = 0;

    @Column(length = 255)
    private String description;

    public Long getId() { return id; }
    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public EquipmentType getType() { return type; }
    public void setType(EquipmentType type) { this.type = type; }
    public double getPower() { return power; }
    public void setPower(double power) { this.power = power; }
    public int getChannels() { return channels; }
    public void setChannels(int channels) { this.channels = channels; }
    public double getAcquisition() { return acquisition; }
    public void setAcquisition(double acquisition) { this.acquisition = acquisition; }
    public SensorType getSensorType() { return sensorType; }
    public void setSensorType(SensorType sensorType) { this.sensorType = sensorType; }
    public WaveType getWaveType() { return waveType; }
    public void setWaveType(WaveType waveType) { this.waveType = waveType; }
    public double getThrust() { return thrust; }
    public void setThrust(double thrust) { this.thrust = thrust; }
    public double getAfterburnerThrust() { return afterburnerThrust; }
    public void setAfterburnerThrust(double afterburnerThrust) { this.afterburnerThrust = afterburnerThrust; }
    public double getAfterburnerSignature() { return afterburnerSignature; }
    public void setAfterburnerSignature(double afterburnerSignature) { this.afterburnerSignature = afterburnerSignature; }
    public double getValue() { return value; }
    public void setValue(double value) { this.value = value; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
}
