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

/**
 * Último contacto que dejó un grupo enemigo al volverse furtivo y que sigue en el mapa aunque el grupo haya reaparecido
 * (con otro indicativo: el observador no sabe que es el mismo). Lo crea ContactMemory.toGhost a partir del BattleContact
 * del grupo; se borra a los ContactMemory.GHOST_TURNS de su último avistamiento o cuando el grupo es destruido. Va por
 * id del grupo, sin clave ajena, como BattleContact.
 */
@Entity
@Table(name = "fe_battle_ghost")
public class BattleGhost {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    @JoinColumn(name = "observer_side_id")
    private BattleSide observerSide;

    @Column(name = "target_stack_id", nullable = false)
    private Long targetStackId;

    /** Indicativo que tenía el grupo cuando dejó este contacto (BattleContact.alias). */
    @Column(nullable = false, columnDefinition = "INT NOT NULL DEFAULT 0")
    private int alias = 0;

    @Enumerated(EnumType.STRING)
    @Column(length = 10, columnDefinition = "VARCHAR(10) NULL")
    private ShipSize size;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "known_class_id")
    private ShipClass knownClass;

    @Column(nullable = false)
    private int lastSeenTurn;

    @Column(nullable = false)
    private int lastSeenZone;

    @Column
    private Integer countSeen;

    @Column(columnDefinition = "DOUBLE NULL")
    private Double countInfo;

    @Column
    private Integer countTurn;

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
}
