package com.microgames.fallenempire.battle.entities;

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
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

/**
 * Orden dada a un grupo para un turno.
 */
@Entity
@Table(name = "fe_battle_order",
       uniqueConstraints = @UniqueConstraint(columnNames = { "stack_id", "turn_number" }))
public class BattleOrder {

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

    @Column(name = "turn_number", nullable = false)
    private int turnNumber;

    @Column(nullable = false)
    private int commitmentPercent;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private OrderSource orderSource = OrderSource.PLAYER;

    public Long getId() { return id; }
    public BattleStack getStack() { return stack; }
    public void setStack(BattleStack stack) { this.stack = stack; }
    public OrderType getOrderType() { return orderType; }
    public void setOrderType(OrderType orderType) { this.orderType = orderType; }
    public int getTurnNumber() { return turnNumber; }
    public void setTurnNumber(int turnNumber) { this.turnNumber = turnNumber; }
    public int getCommitmentPercent() { return commitmentPercent; }
    public void setCommitmentPercent(int commitmentPercent) { this.commitmentPercent = commitmentPercent; }
    public OrderSource getOrderSource() { return orderSource; }
    public void setOrderSource(OrderSource orderSource) { this.orderSource = orderSource; }
}
