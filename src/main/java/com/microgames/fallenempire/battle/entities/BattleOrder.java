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
 * Orden dada a un grupo para un turno (una sola por grupo y turno).
 * Solo se aceptan órdenes para el turno que está por resolverse.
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

    /** 25, 50, 75 o 100; no puede superar OrderType.commitmentPercent. */
    @Column(nullable = false)
    private int commitmentPercent;

    /** Marcha elegida para el viaje (órdenes con speedChoice): 50, 75, 100 o -1 (postquemadores). Null = la del grupo. */
    @Column
    private Integer throttle;

    /** Zona de destino elegida (órdenes con movimiento). Null = la que dicta la orden. */
    @Column
    private Integer targetZone;

    /** Grupo receptor (REINFORCE). Si ese grupo desaparece, esta orden se borra con él. */
    @ManyToOne(fetch = FetchType.LAZY)
    @OnDelete(action = OnDeleteAction.CASCADE)
    @JoinColumn(name = "target_stack_id")
    private BattleStack targetStack;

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
    public Integer getThrottle() { return throttle; }
    public void setThrottle(Integer throttle) { this.throttle = throttle; }
    public Integer getTargetZone() { return targetZone; }
    public void setTargetZone(Integer targetZone) { this.targetZone = targetZone; }
    public BattleStack getTargetStack() { return targetStack; }
    public void setTargetStack(BattleStack targetStack) { this.targetStack = targetStack; }
    public OrderSource getOrderSource() { return orderSource; }
    public void setOrderSource(OrderSource orderSource) { this.orderSource = orderSource; }
}
