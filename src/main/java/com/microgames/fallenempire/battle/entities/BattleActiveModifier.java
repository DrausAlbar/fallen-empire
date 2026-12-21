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
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

/**
 * Copia de un modificador activo (así cambiar el catálogo no altera batallas en curso).
 * Las órdenes son por grupo: sus modificadores llevan 'stack'. Las estrategias afectan a todo el bando (stack = null).
 */
@Entity
@Table(name = "fe_battle_modifier",
       indexes = @Index(columnList = "side_id"))
public class BattleActiveModifier {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "side_id")
    private BattleSide side;

    /** Grupo afectado; null = todos los grupos del bando (estrategias). Se borra con el grupo. */
    @ManyToOne(fetch = FetchType.LAZY)
    @OnDelete(action = OnDeleteAction.CASCADE)
    @JoinColumn(name = "stack_id")
    private BattleStack stack;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ModifierSource modifierSource;

    @Column(nullable = false, length = 40)
    private String sourceCode;

    /** Clase afectada; null = todas. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "ship_class_id")
    private ShipClass shipClass;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private ModifierStat stat;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private ModifierOperation operation;

    @Column(nullable = false)
    private double amount;

    /** Último turno en que el modificador sigue activo (inclusive). */
    @Column(nullable = false)
    private int expiresAtTurn;

    /** Primer turno en que el modificador vale (0 = desde que se crea; en las misiones que solo valen en destino, el de la llegada). */
    @Column(nullable = false, columnDefinition = "INT NOT NULL DEFAULT 0")
    private int startsAtTurn = 0;

    public int getStartsAtTurn() { return startsAtTurn; }
    public void setStartsAtTurn(int startsAtTurn) { this.startsAtTurn = startsAtTurn; }

    public Long getId() { return id; }
    public BattleSide getSide() { return side; }
    public void setSide(BattleSide side) { this.side = side; }
    public BattleStack getStack() { return stack; }
    public void setStack(BattleStack stack) { this.stack = stack; }
    public ModifierSource getModifierSource() { return modifierSource; }
    public void setModifierSource(ModifierSource modifierSource) { this.modifierSource = modifierSource; }
    public String getSourceCode() { return sourceCode; }
    public void setSourceCode(String sourceCode) { this.sourceCode = sourceCode; }
    public ShipClass getShipClass() { return shipClass; }
    public void setShipClass(ShipClass shipClass) { this.shipClass = shipClass; }
    public ModifierStat getStat() { return stat; }
    public void setStat(ModifierStat stat) { this.stat = stat; }
    public ModifierOperation getOperation() { return operation; }
    public void setOperation(ModifierOperation operation) { this.operation = operation; }
    public double getAmount() { return amount; }
    public void setAmount(double amount) { this.amount = amount; }
    public int getExpiresAtTurn() { return expiresAtTurn; }
    public void setExpiresAtTurn(int expiresAtTurn) { this.expiresAtTurn = expiresAtTurn; }
}
