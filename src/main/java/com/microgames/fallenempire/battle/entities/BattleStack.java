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

    /**
     * Marcha del grupo, en % de lo que dan sus propulsores (la velocidad de la clase es el 100 %): 75 es la de
     * crucero, sin cambiar la firma; más rápido, más agilidad y más firma (StackManeuvers.throttleFactor y
     * throttleSignatureFactor).
     */
    @Column(nullable = false, columnDefinition = "INT NOT NULL DEFAULT 75")
    private int throttle = 75;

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

    /** Marcha elegida para el viaje de la misión en curso (50, 75, 100 o -1: postquemadores). Null = la del grupo. */
    @Column
    private Integer missionThrottle;

    /** Turno en que encendió los postquemadores en la vuelta de un reconocimiento detectado (null: apagados). */
    @Column
    private Integer afterburnerFromTurn;

    /** Último turno en que le disparó alguna arma enemiga (la artillería móvil devuelve el fuego con su arma 1). */
    @Column
    private Integer lastAttackedTurn;

    /** Último blanco de cada arma y turno en que disparó (para mostrar qué hace cada arma). */
    @Column
    private Long slot1TargetId;

    @Column
    private Integer slot1FiredTurn;

    @Column
    private Long slot2TargetId;

    @Column
    private Integer slot2FiredTurn;

    /**
     * Blanco que el jugador ha pedido para cada arma (id del grupo enemigo): al resolver el turno pasa al canal
     * Sostenido de su computadora de tiro y la petición se borra (CombatEngine.trackSlot).
     */
    @Column
    private Long slot1TargetRequest;

    @Column
    private Long slot2TargetRequest;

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

    /** Grupo enemigo de una incursión (STRIKE). Solo el id: si el objetivo muere, la misión sigue sin él. */
    @Column
    private Long missionTargetId;

    /**
     * Orden de artillería (BARRAGE): turno en que el grupo dispara todas sus armas a la vez. Hasta entonces no
     * dispara; null si no tiene ninguna pendiente.
     */
    @Column
    private Integer barrageTurn;

    /**
     * Orden con efecto en curso (atraer el fuego, superioridad aérea, órdenes de la capital): hasta effectUntilTurn
     * (incluido) el grupo la está ejecutando y solo puede mantener posición; no se divide ni refuerza.
     */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "effect_order_id")
    private OrderType effectOrder;

    @Column
    private Integer effectUntilTurn;

    public OrderType getEffectOrder() { return effectOrder; }
    public void setEffectOrder(OrderType effectOrder) { this.effectOrder = effectOrder; }
    public Integer getEffectUntilTurn() { return effectUntilTurn; }
    public void setEffectUntilTurn(Integer effectUntilTurn) { this.effectUntilTurn = effectUntilTurn; }

    public Long getId() { return id; }
    public BattleSide getSide() { return side; }
    public void setSide(BattleSide side) { this.side = side; }
    public ShipClass getShipClass() { return shipClass; }
    public void setShipClass(ShipClass shipClass) { this.shipClass = shipClass; }
    public int getZoneIndex() { return zoneIndex; }
    public void setZoneIndex(int zoneIndex) { this.zoneIndex = zoneIndex; }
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
    public Integer getMissionThrottle() { return missionThrottle; }
    public void setMissionThrottle(Integer missionThrottle) { this.missionThrottle = missionThrottle; }
    public Integer getAfterburnerFromTurn() { return afterburnerFromTurn; }
    public void setAfterburnerFromTurn(Integer afterburnerFromTurn) { this.afterburnerFromTurn = afterburnerFromTurn; }
    public Integer getLastAttackedTurn() { return lastAttackedTurn; }
    public void setLastAttackedTurn(Integer lastAttackedTurn) { this.lastAttackedTurn = lastAttackedTurn; }
    public Integer getSlot1FiredTurn() { return slot1FiredTurn; }
    public void setSlot1FiredTurn(Integer slot1FiredTurn) { this.slot1FiredTurn = slot1FiredTurn; }
    public Long getSlot2TargetId() { return slot2TargetId; }
    public void setSlot2TargetId(Long slot2TargetId) { this.slot2TargetId = slot2TargetId; }
    public Integer getSlot2FiredTurn() { return slot2FiredTurn; }
    public void setSlot2FiredTurn(Integer slot2FiredTurn) { this.slot2FiredTurn = slot2FiredTurn; }

    public Long getSlot1TargetRequest() { return slot1TargetRequest; }
    public void setSlot1TargetRequest(Long slot1TargetRequest) { this.slot1TargetRequest = slot1TargetRequest; }

    public Long getSlot2TargetRequest() { return slot2TargetRequest; }
    public void setSlot2TargetRequest(Long slot2TargetRequest) { this.slot2TargetRequest = slot2TargetRequest; }

    /** Blanco pedido por el jugador para el arma de esa ranura (1 o 2); null si no hay petición. */
    public Long getTargetRequest(int slot) {
        return slot == 1 ? slot1TargetRequest : slot == 2 ? slot2TargetRequest : null;
    }

    public void setTargetRequest(int slot, Long targetId) {
        if (slot == 1) {
            slot1TargetRequest = targetId;
        } else if (slot == 2) {
            slot2TargetRequest = targetId;
        }
    }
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
    public Integer getBarrageTurn() { return barrageTurn; }
    public void setBarrageTurn(Integer barrageTurn) { this.barrageTurn = barrageTurn; }
    public Long getMissionTargetId() { return missionTargetId; }
    public void setMissionTargetId(Long missionTargetId) { this.missionTargetId = missionTargetId; }
}
