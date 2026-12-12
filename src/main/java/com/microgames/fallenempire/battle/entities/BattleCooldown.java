package com.microgames.fallenempire.battle.entities;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

/**
 * Cooldown de una orden por bando, en número de turno de batalla.
 */
@Entity
@Table(name = "fe_battle_cooldown",
       uniqueConstraints = @UniqueConstraint(columnNames = { "side_id", "order_type_id" }))
public class BattleCooldown {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "side_id")
    private BattleSide side;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_type_id")
    private OrderType orderType;

    @Column(nullable = false)
    private int availableFromTurn;

    public Long getId() { return id; }
    public BattleSide getSide() { return side; }
    public void setSide(BattleSide side) { this.side = side; }
    public OrderType getOrderType() { return orderType; }
    public void setOrderType(OrderType orderType) { this.orderType = orderType; }
    public int getAvailableFromTurn() { return availableFromTurn; }
    public void setAvailableFromTurn(int availableFromTurn) { this.availableFromTurn = availableFromTurn; }
}
