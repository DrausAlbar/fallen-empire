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

    /** Moral de la clase (0-100). Aún no se usa: es el valor de partida de la moral de cada grupo. */
    @Column(nullable = false, columnDefinition = "INT NOT NULL DEFAULT 100")
    private int morale = 100;

    /**
     * Prioridad como blanco: multiplica su valor para las computadoras de tiro enemigas cuando conocen su clase
     * (naves de apoyo y capital, 1,5). 0 = sin valor todavía (cuenta como 1).
     */
    @Column(nullable = false, columnDefinition = "DOUBLE NOT NULL DEFAULT 0")
    private double targetPriority = 0;

    /** Firma (0-100). Sirve para detección y para la probabilidad de impacto. */
    @Column(nullable = false)
    private int signature;

    /** Unidades de distancia por turno. */
    @Column(nullable = false)
    private int speed;

    /** Velocidad con los postquemadores encendidos (vuelta de una misión); 0 = sin postquemadores. Sale de la propulsión. */
    @Column(nullable = false, columnDefinition = "INT NOT NULL DEFAULT 0")
    private int afterburnerSpeed = 0;

    /** Multiplicador de la emisión térmica con los postquemadores encendidos. Sale de la propulsión. */
    @Column(nullable = false, columnDefinition = "DOUBLE NOT NULL DEFAULT 1")
    private double afterburnerThermal = 1;

    /** Emisión térmica por nave a crucero (EmissionFormulas.thermalFromThrust). Sale de la propulsión. */
    @Column(nullable = false, columnDefinition = "DOUBLE NOT NULL DEFAULT 0")
    private double thermalEmission = 0;

    /**
     * Suministros que cuesta llenar el depósito de combustible de una nave (de 0 a 100 %): empuje total de su
     * propulsión / 100 (Fuel.tankCost). Sale de la propulsión.
     */
    @Column(nullable = false, columnDefinition = "DOUBLE NOT NULL DEFAULT 0")
    private double fuelTankCost = 0;

    /** Su propulsión permite las maniobras de emergencia (propulsores ligeros y medios). Sale de la propulsión. */
    @Column(nullable = false, columnDefinition = "BOOLEAN NOT NULL DEFAULT FALSE")
    private boolean emergencyManeuvers = false;

    /** Sensores (salen del sensor montado: ShipComponents). Cono del radar: firma de grupo que necesita para ver a distancia 0 con la potencia de referencia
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

    /** Potencia: eficiencia general del sensor (100 = referencia; IntelFormulas.powerFactor). 0 cuenta como 100. */
    @Column(nullable = false, columnDefinition = "DOUBLE NOT NULL DEFAULT 0")
    private double sensorPower = 0;

    /** Número de pistas del pool que sigue a la vez (de su computadora de tiro, ShipComponents). */
    @Column(name = "track_channels", nullable = false, columnDefinition = "INT NOT NULL DEFAULT 3")
    private int trackChannels = 3;

    /**
     * Tipos de pista del pool, de su computadora de tiro (ShipComponents): "PRINCIPAL,PRIORITY,OBJECTIVE". null = solo
     * con el número: las primeras trackChannels de TrackingChannel.legacy.
     */
    @Column(name = "track_types", columnDefinition = "VARCHAR(100) NULL")
    private String trackTypes;

    /** Adquisición de su computadora de tiro: lo que gana cada pista por tick (× TrackingFormulas.TRACK_RATE_SCALE). */
    @Column(name = "track_acquisition", nullable = false, columnDefinition = "DOUBLE NOT NULL DEFAULT 0")
    private double trackAcquisition = 0;

    /** Retención de su computadora de tiro: barra que conserva por tick una pista que ya no se puede seguir. */
    @Column(name = "track_retention", nullable = false, columnDefinition = "DOUBLE NOT NULL DEFAULT 0.75")
    private double trackRetention = 0.75;

    /** Bonificación de oportunidad de su computadora de tiro: multiplica la subida de esa pista. */
    @Column(name = "track_opportunity_bonus", nullable = false, columnDefinition = "DOUBLE NOT NULL DEFAULT 1.5")
    private double trackOpportunityBonus = 1.5;

    /** Zonas alrededor en las que da bufos (Capital). */
    @Column(nullable = false)
    private int commandRadius = 0;


    /** Lo que se ve del grupo con poca información; también decide cuánta información pierde el enemigo si retrocede. */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10, columnDefinition = "VARCHAR(10) NOT NULL DEFAULT 'MEDIUM'")
    private ShipSize size = ShipSize.MEDIUM;

    /**
     * Dureza del escudo (0-100): frente a la penetración del arma decide qué parte del daño atraviesa el escudo. Es
     * independiente de la cantidad de escudo ('shield'), que solo dice cuánto daño absorbe.
     */
    @Column(nullable = false, columnDefinition = "DOUBLE NOT NULL DEFAULT 0")
    private double shieldHardness = 0;

    public double getShieldHardness() { return shieldHardness; }
    public void setShieldHardness(double shieldHardness) { this.shieldHardness = shieldHardness; }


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

    /** Modo colonias (docs/plan-colonias.md 6.1): carga que lleva cada nave (0 = no es de carga). */
    @Column(nullable = false, columnDefinition = "INT NOT NULL DEFAULT 0")
    private int cargoCapacity = 0;

    /** Solo modo colonias: no sale en las partidas tácticas ni en el equilibrio de la herramienta de batalla. */
    @Column(nullable = false, columnDefinition = "BOOLEAN NOT NULL DEFAULT FALSE")
    private boolean coloniesOnly = false;

    public int getCargoCapacity() { return cargoCapacity; }
    public void setCargoCapacity(int cargoCapacity) { this.cargoCapacity = cargoCapacity; }
    public boolean isColoniesOnly() { return coloniesOnly; }
    public void setColoniesOnly(boolean coloniesOnly) { this.coloniesOnly = coloniesOnly; }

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
    public double getTargetPriority() { return targetPriority; }
    public void setTargetPriority(double targetPriority) { this.targetPriority = targetPriority; }
    public double getManeuverability() { return maneuverability; }
    public void setManeuverability(double maneuverability) { this.maneuverability = maneuverability; }
    public int getMorale() { return morale; }
    public void setMorale(int morale) { this.morale = morale; }
    public int getSignature() { return signature; }
    public void setSignature(int signature) { this.signature = signature; }
    public int getSpeed() { return speed; }
    public void setSpeed(int speed) { this.speed = speed; }
    public int getAfterburnerSpeed() { return afterburnerSpeed; }
    public void setAfterburnerSpeed(int afterburnerSpeed) { this.afterburnerSpeed = afterburnerSpeed; }
    public double getThermalEmission() { return thermalEmission; }
    public void setThermalEmission(double thermalEmission) { this.thermalEmission = thermalEmission; }
    public double getAfterburnerThermal() { return afterburnerThermal; }
    public void setAfterburnerThermal(double afterburnerThermal) { this.afterburnerThermal = afterburnerThermal; }
    public double getFuelTankCost() { return fuelTankCost; }
    public void setFuelTankCost(double fuelTankCost) { this.fuelTankCost = fuelTankCost; }
    public boolean isEmergencyManeuvers() { return emergencyManeuvers; }
    public void setEmergencyManeuvers(boolean emergencyManeuvers) { this.emergencyManeuvers = emergencyManeuvers; }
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
    public int getTrackChannels() { return trackChannels; }
    /** Solo el número de pistas (tipos por defecto: TrackingChannel.legacy); borra los tipos. */
    public void setTrackChannels(int trackChannels) {
        this.trackChannels = trackChannels;
        this.trackTypes = null;
    }
    /** Tipos de pista del pool, en el orden de TrackingChannel.POOL. */
    public java.util.List<TrackingChannel> getTrackTypes() {
        return trackTypes == null ? TrackingChannel.legacy(trackChannels) : TrackingChannel.parse(trackTypes);
    }
    /** Fija los tipos de pista (de la computadora de tiro) y, con ellos, el número de pistas. */
    public void setTrackTypes(java.util.Collection<TrackingChannel> types) {
        this.trackTypes = TrackingChannel.format(types);
        this.trackChannels = TrackingChannel.parse(this.trackTypes).size();
    }
    /** Lo guardado de los tipos de pista (para saber si han cambiado). */
    public String getTrackTypesCode() { return trackTypes; }
    public boolean hasTrack(TrackingChannel ch) { return getTrackTypes().contains(ch); }
    public double getTrackAcquisition() { return trackAcquisition; }
    public void setTrackAcquisition(double trackAcquisition) { this.trackAcquisition = trackAcquisition; }
    public double getTrackRetention() { return trackRetention; }
    public void setTrackRetention(double trackRetention) { this.trackRetention = trackRetention; }
    public double getTrackOpportunityBonus() { return trackOpportunityBonus; }
    public void setTrackOpportunityBonus(double trackOpportunityBonus) { this.trackOpportunityBonus = trackOpportunityBonus; }
    public int getCommandRadius() { return commandRadius; }
    public void setCommandRadius(int commandRadius) { this.commandRadius = commandRadius; }
    public ShipSize getSize() { return size; }
    public void setSize(ShipSize size) { this.size = size; }
}
