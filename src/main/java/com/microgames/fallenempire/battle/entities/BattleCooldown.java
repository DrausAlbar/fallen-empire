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
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

/**
 * Cooldown de una orden POR GRUPO, en número de turno de batalla.
 * Se anota cuando la misión termina. Al dividir un grupo, el hijo hereda copias de los CD del padre;
 * al reforzar, el grupo resultante conserva el mayor availableFromTurn de cada orden.
 */
@Entity
@Table(name = "fe_battle_cooldown",
       uniqueConstraints = @UniqueConstraint(columnNames = { "stack_id", "order_type_id" }))
public class BattleCooldown {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    @JoinColumn(name = "stack_id")
    private BattleStack stack;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_type_id")
    private OrderType orderType;

    @Column(nullable = false)
    private int availableFromTurn;

    public Long getId() { return id; }
    public BattleStack getStack() { return stack; }
    public void setStack(BattleStack stack) { this.stack = stack; }
    public OrderType getOrderType() { return orderType; }
    public void setOrderType(OrderType orderType) { this.orderType = orderType; }
    public int getAvailableFromTurn() { return availableFromTurn; }
    public void setAvailableFromTurn(int availableFromTurn) { this.availableFromTurn = availableFromTurn; }
}
