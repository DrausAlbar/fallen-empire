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
 * Pieza de equipamiento del catálogo (fe_equipment). Un sensor tiene su foco, su amplitud modulada, su
 * frecuencia de onda, su emisión y su potencia; un propulsor, su empuje. Los valores de la nave salen de lo que lleva montado (ShipComponents). Los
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

    /** Solo sensores. Cono del radar: firma de grupo que necesita para ver a distancia 0 con la potencia de referencia
     * (IntelFormulas.requiredSignature). Ancho (alto): barre más rápido, pero solo ve lo grande. */
    @Column(nullable = false, columnDefinition = "DOUBLE NOT NULL DEFAULT 0")
    private double sensorAmplitude = 0;

    /** Frecuencia del radar: techo de detalle (IntelFormulas.ceiling: 3 → 65, 5 → 85) y alcance (más, de más cerca). */
    @Column(nullable = false, columnDefinition = "DOUBLE NOT NULL DEFAULT 0")
    private double sensorFrequency = 0;

    /**
     * Emisión electrónica por nave con el radar encendido a potencia Media (EmissionFormulas.groupElectronic): lo que
     * oye el sensor pasivo del enemigo. La misma en una nave grande o pequeña.
     */
    @Column(nullable = false, columnDefinition = "DOUBLE NOT NULL DEFAULT 0")
    private double sensorEmission = 0;

    /** Sensor pasivo: emisión electrónica mínima que oye a distancia 0 (bajo = oído fino; 0 = no oye). */
    @Column(nullable = false, columnDefinition = "DOUBLE NOT NULL DEFAULT 0")
    private double sensorElectronicSensitivity = 0;

    /** Sensor pasivo: emisión térmica mínima que oye a distancia 0 (bajo = oído fino; 0 = no oye). */
    @Column(nullable = false, columnDefinition = "DOUBLE NOT NULL DEFAULT 0")
    private double sensorThermalSensitivity = 0;

    /**
     * Potencia: eficiencia general del sensor (100 = referencia; IntelFormulas.powerFactor). Sube la frecuencia, baja la
     * firma que necesita y sube la emisión. 0 = aún sin fijar por el seeder (cuenta como 100).
     */
    @Column(nullable = false, columnDefinition = "DOUBLE NOT NULL DEFAULT 0")
    private double sensorPower = 0;

    /** Solo computadoras de tiro: número de pistas (blancos que sigue a la vez); con trackTypes, su número. */
    @Column(nullable = false, columnDefinition = "INT NOT NULL DEFAULT 0")
    private int channels = 0;

    /**
     * Solo computadoras de tiro: tipos de pista que tiene ("PRINCIPAL,PRIORITY,OBJECTIVE", TrackingChannel.POOL).
     * null = guardada antes de los tipos: las primeras 'channels' de TrackingChannel.legacy.
     */
    @Column(name = "track_types", columnDefinition = "VARCHAR(100) NULL")
    private String trackTypes;

    /** Solo computadoras de tiro: lo que gana cada pista por tick (× TrackingFormulas.TRACK_RATE_SCALE). */
    @Column(nullable = false, columnDefinition = "DOUBLE NOT NULL DEFAULT 0")
    private double acquisition = 0;

    /** Solo computadoras de tiro: parte de la barra que conserva por tick una pista cuyo blanco ya no se puede seguir (0-1). */
    @Column(nullable = false, columnDefinition = "DOUBLE NOT NULL DEFAULT 0.75")
    private double retention = 0.75;

    /** Solo computadoras de tiro: multiplica la subida de la pista de oportunidad. */
    @Column(name = "opportunity_bonus", nullable = false, columnDefinition = "DOUBLE NOT NULL DEFAULT 1.5")
    private double opportunityBonus = 1.5;

    /** Solo propulsión: empuje por propulsor. Velocidad = 100 × √(empuje total / firma). */
    @Column(nullable = false, columnDefinition = "DOUBLE NOT NULL DEFAULT 0")
    private double thrust = 0;

    /** Solo propulsión: multiplicador del empuje con los postquemadores encendidos (1 = sin postquemadores). */
    @Column(nullable = false, columnDefinition = "DOUBLE NOT NULL DEFAULT 1")
    private double afterburnerThrust = 1;

    /** Solo propulsión: multiplicador de la emisión térmica con los postquemadores encendidos (en vez de la marcha). */
    @Column(nullable = false, columnDefinition = "DOUBLE NOT NULL DEFAULT 1")
    private double afterburnerThermal = 1;

    /**
     * Solo propulsión: permite las maniobras de emergencia (Fuel.EMERGENCY_MANEUVERABILITY). null = aún sin fijar por el
     * seeder (cuenta como no), así el seeder no pisa lo que se cambie en la herramienta.
     */
    @Column(name = "emergency_maneuvers", columnDefinition = "BOOLEAN NULL")
    private Boolean emergencyManeuvers;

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
    public double getSensorAmplitude() { return sensorAmplitude; }
    public void setSensorAmplitude(double sensorAmplitude) { this.sensorAmplitude = sensorAmplitude; }
    public double getSensorFrequency() { return sensorFrequency; }
    public void setSensorFrequency(double sensorFrequency) { this.sensorFrequency = sensorFrequency; }
    public double getSensorEmission() { return sensorEmission; }
    public void setSensorEmission(double sensorEmission) { this.sensorEmission = sensorEmission; }
    public double getSensorElectronicSensitivity() { return sensorElectronicSensitivity; }
    public void setSensorElectronicSensitivity(double v) { this.sensorElectronicSensitivity = v; }
    public double getSensorThermalSensitivity() { return sensorThermalSensitivity; }
    public void setSensorThermalSensitivity(double v) { this.sensorThermalSensitivity = v; }
    public double getSensorPower() { return sensorPower; }
    public void setSensorPower(double sensorPower) { this.sensorPower = sensorPower; }
    public int getChannels() { return channels; }
    /** Solo el número de pistas (tipos por defecto: TrackingChannel.legacy); borra los tipos elegidos. */
    public void setChannels(int channels) {
        this.channels = channels;
        this.trackTypes = null;
    }
    /** Tipos de pista de la computadora, en el orden de TrackingChannel.POOL. */
    public java.util.List<TrackingChannel> getTrackTypes() {
        return trackTypes == null ? TrackingChannel.legacy(channels) : TrackingChannel.parse(trackTypes);
    }
    /** Fija los tipos de pista y, con ellos, el número de pistas. */
    public void setTrackTypes(java.util.Collection<TrackingChannel> types) {
        this.trackTypes = TrackingChannel.format(types);
        this.channels = TrackingChannel.parse(this.trackTypes).size();
    }
    /** Los tipos de pista ya están guardados (no se deducen del número de pistas). */
    public boolean hasExplicitTrackTypes() { return trackTypes != null; }
    public boolean hasTrack(TrackingChannel ch) { return getTrackTypes().contains(ch); }
    /** Pone o quita un tipo de pista (herramienta). */
    public void setTrack(TrackingChannel ch, boolean on) {
        java.util.List<TrackingChannel> types = new java.util.ArrayList<>(getTrackTypes());
        types.remove(ch);
        if (on) {
            types.add(ch);
        }
        setTrackTypes(types);
    }
    public double getAcquisition() { return acquisition; }
    public void setAcquisition(double acquisition) { this.acquisition = acquisition; }
    public double getRetention() { return retention; }
    public void setRetention(double retention) { this.retention = retention; }
    public double getOpportunityBonus() { return opportunityBonus; }
    public void setOpportunityBonus(double opportunityBonus) { this.opportunityBonus = opportunityBonus; }
    public double getThrust() { return thrust; }
    public void setThrust(double thrust) { this.thrust = thrust; }
    public double getAfterburnerThrust() { return afterburnerThrust; }
    public void setAfterburnerThrust(double afterburnerThrust) { this.afterburnerThrust = afterburnerThrust; }
    public double getAfterburnerThermal() { return afterburnerThermal; }
    public void setAfterburnerThermal(double afterburnerThermal) { this.afterburnerThermal = afterburnerThermal; }
    public boolean isEmergencyManeuvers() { return Boolean.TRUE.equals(emergencyManeuvers); }
    public void setEmergencyManeuvers(boolean emergencyManeuvers) { this.emergencyManeuvers = emergencyManeuvers; }
    /** null si el seeder aún no lo ha fijado. */
    public Boolean getEmergencyManeuversSetting() { return emergencyManeuvers; }
    public double getValue() { return value; }
    public void setValue(double value) { this.value = value; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
}
