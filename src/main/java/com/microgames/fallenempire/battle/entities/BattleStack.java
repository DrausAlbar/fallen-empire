package com.microgames.fallenempire.battle.entities;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/**
 * N naves de la clase X en la zona Y, en un estado concreto.
 * Es la unidad de las órdenes y de los cooldowns. Los grupos solo se unen con la orden REINFORCE.
 */
@Entity
@Table(name = "fe_battle_stack",
       indexes = @Index(columnList = "side_id"))
public class BattleStack {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "side_id")
    private BattleSide side;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "ship_class_id")
    private ShipClass shipClass;

    @Column(nullable = false)
    private int zoneIndex;

    /**
     * Posición en el eje del campo (0-3000, maneuvers/ZoneGeometry). En viaje, la de donde salió en este tramo (la
     * actual se calcula con StackManeuvers.positionAt). null = el centro de su zona; setZoneIndex la vuelve a null.
     */
    @Column
    private Integer position;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private StackStatus status = StackStatus.IN_POSITION;

    @Column(nullable = false)
    private int shipCount;

    /** Casco total acumulado del grupo (las bajas salen de aquí). */
    @Column(nullable = false)
    private double hullPool;

    @Column(nullable = false)
    private double shieldPool;

    @Column(nullable = false)
    private int slot1ReadyAtTurn = 0;

    @Column(nullable = false)
    private int slot2ReadyAtTurn = 0;

    @Column(nullable = false, columnDefinition = "INT NOT NULL DEFAULT 0")
    private int slot3ReadyAtTurn = 0;

    /**
     * Marcha del grupo, en % de lo que dan sus propulsores (la velocidad de la clase es el 100 %): 75 es la de
     * crucero, sin cambiar la emisión térmica; más rápido, más agilidad y más calor (StackManeuvers.throttleFactor y
     * EmissionFormulas.throttleFactor).
     */
    @Column(nullable = false, columnDefinition = "INT NOT NULL DEFAULT 75")
    private int throttle = 75;

    /** Moral del grupo (0-100), la de su clase al crearlo. Aún no se usa. */
    @Column(nullable = false, columnDefinition = "DOUBLE NOT NULL DEFAULT 100")
    private double morale = 100;

    /**
     * Combustible de los postquemadores, en % por nave (0-100). Se gasta con ellos encendidos y, a 0, no se pueden
     * encender; lo recargan las bahías de servicio (Fuel).
     */
    @Column(nullable = false, columnDefinition = "DOUBLE NOT NULL DEFAULT 100")
    private double fuel = 100;

    /**
     * Maniobras de emergencia encendidas por el jugador (solo si su propulsión las permite): más maniobrabilidad a
     * cambio de combustible. Se apagan solas al quedarse sin combustible (Fuel).
     */
    @Column(name = "emergency_maneuvers", nullable = false, columnDefinition = "BOOLEAN NOT NULL DEFAULT FALSE")
    private boolean emergencyManeuvers = false;

    /**
     * Postquemadores encendidos a mano por el jugador (botón PQ): van a la velocidad de los postquemadores, en posición
     * (más evasión y la firma de los postquemadores) o en viaje (el resto del trayecto, más rápido). Gastan
     * Fuel.BURN_PER_TICK y se apagan solos al quedarse sin combustible. Las órdenes también los encienden por su cuenta
     * (StackManeuvers.afterburnersWanted).
     */
    @Column(name = "afterburners", nullable = false, columnDefinition = "BOOLEAN NOT NULL DEFAULT FALSE")
    private boolean afterburners = false;

    /**
     * Modo de los sensores que elige el jugador (SensorMode): activos (emiten) o pasivos (el radar se apaga: no emiten y solo oye el sensor pasivo). Los
     * grupos empiezan en pasivo (SensorMode.INITIAL).
     */
    @Enumerated(EnumType.STRING)
    @Column(name = "sensor_mode", nullable = false, columnDefinition = "VARCHAR(10) NOT NULL DEFAULT 'PASSIVE'")
    private SensorMode sensorMode = SensorMode.INITIAL;

    /** Ajuste de potencia de los sensores que elige el jugador (SensorPower); solo cuenta en Activo. */
    @Enumerated(EnumType.STRING)
    @Column(name = "sensor_power", nullable = false, columnDefinition = "VARCHAR(10) NOT NULL DEFAULT 'NORMAL'")
    private SensorPower sensorPower = SensorPower.INITIAL;

    /** Barrido del radar que elige el jugador (SensorSweep): Amplio o Enfocado. */
    @Enumerated(EnumType.STRING)
    @Column(name = "sensor_sweep", nullable = false, columnDefinition = "VARCHAR(10) NOT NULL DEFAULT 'WIDE'")
    private SensorSweep sensorSweep = SensorSweep.INITIAL;

    /**
     * Modo de los sensores del reconocimiento en la zona objetivo, que el jugador elige al dar la orden: Pasivo (por
     * defecto: solo escucha, no se delata) o Activo (radar a potencia Baja y Enfocado: ve más, pero emite).
     */
    @Enumerated(EnumType.STRING)
    @Column(name = "recon_sensor_mode", nullable = false, columnDefinition = "VARCHAR(10) NOT NULL DEFAULT 'PASSIVE'")
    private SensorMode reconSensorMode = SensorMode.PASSIVE;

    /**
     * Munición de cada arma, por nave (media del grupo): lo que queda en el cargador y en la reserva. -1 = aún sin
     * contar (se llena al empezar el primer turno: combat.Ammo.init).
     */
    @Column(nullable = false, columnDefinition = "DOUBLE NOT NULL DEFAULT -1")
    private double slot1Magazine = -1;
    @Column(nullable = false, columnDefinition = "DOUBLE NOT NULL DEFAULT -1")
    private double slot1Ammo = -1;
    @Column(nullable = false, columnDefinition = "DOUBLE NOT NULL DEFAULT -1")
    private double slot2Magazine = -1;
    @Column(nullable = false, columnDefinition = "DOUBLE NOT NULL DEFAULT -1")
    private double slot2Ammo = -1;
    @Column(nullable = false, columnDefinition = "DOUBLE NOT NULL DEFAULT -1")
    private double slot3Magazine = -1;
    @Column(nullable = false, columnDefinition = "DOUBLE NOT NULL DEFAULT -1")
    private double slot3Ammo = -1;

    /** Marcha elegida para el viaje de la misión en curso (50, 75, 100 o -1: postquemadores). Null = la del grupo. */
    @Column
    private Integer missionThrottle;

    /** Turno en que encendió los postquemadores en la vuelta de un reconocimiento detectado (null: apagados). */
    @Column
    private Integer afterburnerFromTurn;

    /** Último tick en que le disparó alguna arma enemiga (el reconocimiento fracasa si le disparan). */
    @Column
    private Integer lastAttackedTurn;

    /**
     * Último tick en que disparó o le dispararon (también misiles derribados): el combate activo dura
     * CombatRules.ACTIVE_COMBAT_TICKS desde entonces y, mientras dura, no recibe munición ni reparaciones.
     */
    @Column(name = "last_combat_turn")
    private Integer lastCombatTurn;

    /** Último blanco de cada arma y turno en que disparó (para mostrar qué hace cada arma). */
    @Column
    private Long slot1TargetId;

    @Column
    private Integer slot1FiredTurn;

    @Column
    private Long slot2TargetId;

    @Column
    private Integer slot2FiredTurn;

    @Column
    private Long slot3TargetId;

    @Column
    private Integer slot3FiredTurn;

    /**
     * Blanco prioritario que ha elegido el jugador (id del grupo enemigo): su computadora de tiro lo lleva en la pista
     * prioritaria hasta que el jugador lo cambie o el blanco desaparezca (CombatEngine.updateTracks). null = elige ella.
     */
    @Column(name = "priority_target_id")
    private Long priorityTargetId;

    /**
     * Blanco objetivo de su misión (id del grupo enemigo): lo sigue la pista Objetivo de su computadora de tiro
     * (TrackingChannel.OBJECTIVE), si la tiene. null = sin objetivo. Lo fijará la misión de bombardeo (pendiente).
     */
    @Column(name = "mission_target_id")
    private Long missionTargetId;

    /** Tick en que el enemigo detectó la misión en la ida (bombardeo: maneuvers.Bombing). null = sin detectar. */
    @Column(name = "mission_detected_at_turn")
    private Integer missionDetectedAtTurn;

    /** Nombre corto del grupo (p. ej. "CL-3"): se asigna al crearlo o al separarse; al unirse se queda el del receptor. */
    @Column(length = 20)
    private String name;

    /** Orden preseleccionada. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "default_order_id")
    private OrderType defaultOrder;

    // ---------- Misión en curso (todo null / NONE cuando el grupo está libre) ----------

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "mission_order_id")
    private OrderType missionOrder;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20, columnDefinition = "VARCHAR(20) NOT NULL DEFAULT 'NONE'")
    private MissionPhase missionPhase = MissionPhase.NONE;

    /** Turnos que dura el viaje de ida (0 = la orden no mueve al grupo). */
    @Column(nullable = false, columnDefinition = "INT NOT NULL DEFAULT 0")
    private int missionTravelTurns = 0;

    @Column
    private Integer originZone;

    @Column
    private Integer destinationZone;

    /** Fin de la fase de viaje en curso: llegada al destino (OUTBOUND) o al origen (RETURNING). */
    @Column
    private Integer arrivesAtTurn;

    /** Fin de la estancia en destino (ON_STATION): turno en que termina la misión o emprende la vuelta. */
    @Column
    private Integer returnAtTurn;

    // ---------- Táctica (BattleTacticService) ----------

    /** Táctica activa: sus bonificaciones valen mientras siga activa. null = aún sin asignar (la de por defecto). */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "active_tactic_id")
    private Tactic activeTactic;

    /** Táctica elegida que aún se está activando (sin la anterior, que se canceló al elegirla). */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "pending_tactic_id")
    private Tactic pendingTactic;

    /** Tick en que se activa la táctica pendiente. */
    @Column
    private Integer tacticReadyAtTurn;

    public Tactic getActiveTactic() { return activeTactic; }
    public void setActiveTactic(Tactic activeTactic) { this.activeTactic = activeTactic; }
    public Tactic getPendingTactic() { return pendingTactic; }
    public void setPendingTactic(Tactic pendingTactic) { this.pendingTactic = pendingTactic; }
    public Integer getTacticReadyAtTurn() { return tacticReadyAtTurn; }
    public void setTacticReadyAtTurn(Integer tacticReadyAtTurn) { this.tacticReadyAtTurn = tacticReadyAtTurn; }

    public Long getId() { return id; }
    public BattleSide getSide() { return side; }
    public void setSide(BattleSide side) { this.side = side; }
    public ShipClass getShipClass() { return shipClass; }
    public void setShipClass(ShipClass shipClass) { this.shipClass = shipClass; }
    public int getZoneIndex() { return zoneIndex; }
    public void setZoneIndex(int zoneIndex) { this.zoneIndex = zoneIndex; this.position = null; }
    public Integer getPosition() { return position; }
    public void setPosition(Integer position) { this.position = position; }
    public StackStatus getStatus() { return status; }
    public void setStatus(StackStatus status) { this.status = status; }
    public int getShipCount() { return shipCount; }
    public void setShipCount(int shipCount) { this.shipCount = shipCount; }
    public double getHullPool() { return hullPool; }
    public void setHullPool(double hullPool) { this.hullPool = hullPool; }
    public double getShieldPool() { return shieldPool; }
    public void setShieldPool(double shieldPool) { this.shieldPool = shieldPool; }
    /**
     * Multiplicador de velocidad de sus modificadores activos (estrategias): no se guarda, lo fijan el turno y la vista
     * antes de calcular viajes (StackManeuvers.speed).
     */
    @jakarta.persistence.Transient
    private double speedFactor = 1.0;

    public double getSpeedFactor() { return speedFactor; }
    public void setSpeedFactor(double speedFactor) { this.speedFactor = speedFactor; }

    public int getSlot1ReadyAtTurn() { return slot1ReadyAtTurn; }
    public void setSlot1ReadyAtTurn(int slot1ReadyAtTurn) { this.slot1ReadyAtTurn = slot1ReadyAtTurn; }
    public int getSlot2ReadyAtTurn() { return slot2ReadyAtTurn; }
    public Long getSlot1TargetId() { return slot1TargetId; }
    public void setSlot1TargetId(Long slot1TargetId) { this.slot1TargetId = slot1TargetId; }
    public double getSlot1Magazine() { return slot1Magazine; }
    public void setSlot1Magazine(double slot1Magazine) { this.slot1Magazine = slot1Magazine; }
    public double getSlot1Ammo() { return slot1Ammo; }
    public void setSlot1Ammo(double slot1Ammo) { this.slot1Ammo = slot1Ammo; }
    public double getSlot2Magazine() { return slot2Magazine; }
    public void setSlot2Magazine(double slot2Magazine) { this.slot2Magazine = slot2Magazine; }
    public double getSlot2Ammo() { return slot2Ammo; }
    public void setSlot2Ammo(double slot2Ammo) { this.slot2Ammo = slot2Ammo; }
    public int getThrottle() { return throttle; }
    public void setThrottle(int throttle) { this.throttle = throttle; }
    public double getMorale() { return morale; }
    public void setMorale(double morale) { this.morale = morale; }
    public double getFuel() { return fuel; }
    public void setFuel(double fuel) { this.fuel = fuel; }
    public boolean isEmergencyManeuvers() { return emergencyManeuvers; }
    public void setEmergencyManeuvers(boolean emergencyManeuvers) { this.emergencyManeuvers = emergencyManeuvers; }
    public boolean isAfterburners() { return afterburners; }
    public void setAfterburners(boolean afterburners) { this.afterburners = afterburners; }
    public SensorMode getSensorMode() { return SensorMode.orDefault(sensorMode); }
    public void setSensorMode(SensorMode sensorMode) { this.sensorMode = SensorMode.orDefault(sensorMode); }
    public SensorPower getSensorPower() { return SensorPower.orDefault(sensorPower); }
    public void setSensorPower(SensorPower sensorPower) { this.sensorPower = SensorPower.orDefault(sensorPower); }
    public SensorSweep getSensorSweep() { return SensorSweep.orDefault(sensorSweep); }
    public void setSensorSweep(SensorSweep sensorSweep) { this.sensorSweep = SensorSweep.orDefault(sensorSweep); }
    public SensorMode getReconSensorMode() { return reconSensorMode == null ? SensorMode.PASSIVE : reconSensorMode; }
    public void setReconSensorMode(SensorMode reconSensorMode) {
        this.reconSensorMode = reconSensorMode == null ? SensorMode.PASSIVE : reconSensorMode;
    }
    public Integer getMissionThrottle() { return missionThrottle; }
    public void setMissionThrottle(Integer missionThrottle) { this.missionThrottle = missionThrottle; }
    public Integer getAfterburnerFromTurn() { return afterburnerFromTurn; }
    public void setAfterburnerFromTurn(Integer afterburnerFromTurn) { this.afterburnerFromTurn = afterburnerFromTurn; }
    public Integer getLastAttackedTurn() { return lastAttackedTurn; }
    public void setLastAttackedTurn(Integer lastAttackedTurn) { this.lastAttackedTurn = lastAttackedTurn; }
    public Integer getLastCombatTurn() { return lastCombatTurn; }
    public void setLastCombatTurn(Integer lastCombatTurn) { this.lastCombatTurn = lastCombatTurn; }
    public Integer getSlot1FiredTurn() { return slot1FiredTurn; }
    public void setSlot1FiredTurn(Integer slot1FiredTurn) { this.slot1FiredTurn = slot1FiredTurn; }
    public Long getSlot2TargetId() { return slot2TargetId; }
    public void setSlot2TargetId(Long slot2TargetId) { this.slot2TargetId = slot2TargetId; }
    public Integer getSlot2FiredTurn() { return slot2FiredTurn; }
    public void setSlot2FiredTurn(Integer slot2FiredTurn) { this.slot2FiredTurn = slot2FiredTurn; }

    /** Número de ranuras de arma que puede tener un grupo (1 a SLOTS). */
    public static final int SLOTS = 3;

    // ---------- Estado de cada ranura por su número (1 a SLOTS): todo el código lo usa a través de estos ----------

    public int readyAt(int slot) {
        return switch (slot) { case 1 -> slot1ReadyAtTurn; case 2 -> slot2ReadyAtTurn; default -> slot3ReadyAtTurn; };
    }

    public void setReadyAt(int slot, int turn) {
        switch (slot) { case 1 -> slot1ReadyAtTurn = turn; case 2 -> slot2ReadyAtTurn = turn; default -> slot3ReadyAtTurn = turn; }
    }

    public double magazine(int slot) {
        return switch (slot) { case 1 -> slot1Magazine; case 2 -> slot2Magazine; default -> slot3Magazine; };
    }

    public void setMagazine(int slot, double v) {
        switch (slot) { case 1 -> slot1Magazine = v; case 2 -> slot2Magazine = v; default -> slot3Magazine = v; }
    }

    public double ammo(int slot) {
        return switch (slot) { case 1 -> slot1Ammo; case 2 -> slot2Ammo; default -> slot3Ammo; };
    }

    public void setAmmo(int slot, double v) {
        switch (slot) { case 1 -> slot1Ammo = v; case 2 -> slot2Ammo = v; default -> slot3Ammo = v; }
    }

    public Long targetId(int slot) {
        return switch (slot) { case 1 -> slot1TargetId; case 2 -> slot2TargetId; default -> slot3TargetId; };
    }

    public void setTargetId(int slot, Long id) {
        switch (slot) { case 1 -> slot1TargetId = id; case 2 -> slot2TargetId = id; default -> slot3TargetId = id; }
    }

    public Integer firedTurn(int slot) {
        return switch (slot) { case 1 -> slot1FiredTurn; case 2 -> slot2FiredTurn; default -> slot3FiredTurn; };
    }

    public void setFiredTurn(int slot, Integer turn) {
        switch (slot) { case 1 -> slot1FiredTurn = turn; case 2 -> slot2FiredTurn = turn; default -> slot3FiredTurn = turn; }
    }

    public Long getPriorityTargetId() { return priorityTargetId; }
    public void setPriorityTargetId(Long priorityTargetId) { this.priorityTargetId = priorityTargetId; }
    public Long getMissionTargetId() { return missionTargetId; }
    public void setMissionTargetId(Long missionTargetId) { this.missionTargetId = missionTargetId; }
    public Integer getMissionDetectedAtTurn() { return missionDetectedAtTurn; }
    public void setMissionDetectedAtTurn(Integer missionDetectedAtTurn) { this.missionDetectedAtTurn = missionDetectedAtTurn; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public void setSlot2ReadyAtTurn(int slot2ReadyAtTurn) { this.slot2ReadyAtTurn = slot2ReadyAtTurn; }
    public OrderType getDefaultOrder() { return defaultOrder; }
    public void setDefaultOrder(OrderType defaultOrder) { this.defaultOrder = defaultOrder; }
    public OrderType getMissionOrder() { return missionOrder; }
    public void setMissionOrder(OrderType missionOrder) { this.missionOrder = missionOrder; }
    public MissionPhase getMissionPhase() { return missionPhase; }
    public void setMissionPhase(MissionPhase missionPhase) { this.missionPhase = missionPhase; }
    public int getMissionTravelTurns() { return missionTravelTurns; }
    public void setMissionTravelTurns(int missionTravelTurns) { this.missionTravelTurns = missionTravelTurns; }
    public Integer getOriginZone() { return originZone; }
    public void setOriginZone(Integer originZone) { this.originZone = originZone; }
    public Integer getDestinationZone() { return destinationZone; }
    public void setDestinationZone(Integer destinationZone) { this.destinationZone = destinationZone; }
    public Integer getArrivesAtTurn() { return arrivesAtTurn; }
    public void setArrivesAtTurn(Integer arrivesAtTurn) { this.arrivesAtTurn = arrivesAtTurn; }
    public Integer getReturnAtTurn() { return returnAtTurn; }
    public void setReturnAtTurn(Integer returnAtTurn) { this.returnAtTurn = returnAtTurn; }
}
