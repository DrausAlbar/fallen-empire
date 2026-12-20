package com.microgames.fallenempire.battle.entities;

import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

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
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

/**
 * Herencia de información: lo que un bando llegó a saber de un grupo enemigo, que no se pierde del todo al bajar su
 * información (ContactMemory). Va por id del grupo y sin clave ajena: sobrevive a que el grupo se una a otro, y su
 * último contacto sigue en el mapa (el enemigo no sabe qué pasó). Se borra cuando el grupo es destruido. Si el grupo
 * reaparece tras haber sido furtivo, su último contacto pasa a BattleGhost y este empieza de cero con otro indicativo
 * (alias).
 */
@Entity
@Table(name = "fe_battle_contact",
       uniqueConstraints = @UniqueConstraint(columnNames = { "observer_side_id", "target_stack_id" }))
public class BattleContact {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    @JoinColumn(name = "observer_side_id")
    private BattleSide observerSide;

    @Column(name = "target_stack_id", nullable = false)
    private Long targetStackId;

    /**
     * Indicativo con el que lo ve el observador (GroupNames.enemy): sube cada vez que el grupo reaparece tras dejar un
     * último contacto, para que el enemigo no sepa que es el mismo.
     */
    @Column(nullable = false, columnDefinition = "INT NOT NULL DEFAULT 0")
    private int alias = 0;

    /** Se mantiene: el tamaño, desde Posicionando. */
    @Enumerated(EnumType.STRING)
    @Column(length = 10, columnDefinition = "VARCHAR(10) NULL")
    private ShipSize size;

    /** Se mantiene: la clase, desde Escaneando. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "known_class_id")
    private ShipClass knownClass;

    /** Último turno en que dejó de ser furtivo y la zona en la que estaba. */
    @Column(nullable = false)
    private int lastSeenTurn;

    @Column(nullable = false)
    private int lastSeenZone;

    /**
     * Se conserva como último dato: el número de naves visto (desde Analizando) y la información con la que se vio.
     * Caduca a los ContactMemory.STALE_TURNS, igual que casco y escudo.
     */
    @Column
    private Integer countSeen;

    @Column(columnDefinition = "DOUBLE NULL")
    private Double countInfo;

    @Column
    private Integer countTurn;

    /** Se conserva como último dato: casco y escudo (estado). */
    @Column
    private Integer hullPercent;

    @Column
    private Integer shieldPercent;

    @Column
    private Integer statusTurn;

    public Long getId() { return id; }
    public BattleSide getObserverSide() { return observerSide; }
    public void setObserverSide(BattleSide observerSide) { this.observerSide = observerSide; }
    public Long getTargetStackId() { return targetStackId; }
    public void setTargetStackId(Long targetStackId) { this.targetStackId = targetStackId; }
    public int getAlias() { return alias; }
    public void setAlias(int alias) { this.alias = alias; }
    public ShipSize getSize() { return size; }
    public void setSize(ShipSize size) { this.size = size; }
    public ShipClass getKnownClass() { return knownClass; }
    public void setKnownClass(ShipClass knownClass) { this.knownClass = knownClass; }
    public int getLastSeenTurn() { return lastSeenTurn; }
    public void setLastSeenTurn(int lastSeenTurn) { this.lastSeenTurn = lastSeenTurn; }
    public int getLastSeenZone() { return lastSeenZone; }
    public void setLastSeenZone(int lastSeenZone) { this.lastSeenZone = lastSeenZone; }
    public Integer getCountSeen() { return countSeen; }
    public void setCountSeen(Integer countSeen) { this.countSeen = countSeen; }
    public Double getCountInfo() { return countInfo; }
    public void setCountInfo(Double countInfo) { this.countInfo = countInfo; }
    public Integer getCountTurn() { return countTurn; }
    public void setCountTurn(Integer countTurn) { this.countTurn = countTurn; }
    public Integer getHullPercent() { return hullPercent; }
    public void setHullPercent(Integer hullPercent) { this.hullPercent = hullPercent; }
    public Integer getShieldPercent() { return shieldPercent; }
    public void setShieldPercent(Integer shieldPercent) { this.shieldPercent = shieldPercent; }
    public Integer getStatusTurn() { return statusTurn; }
    public void setStatusTurn(Integer statusTurn) { this.statusTurn = statusTurn; }
}
