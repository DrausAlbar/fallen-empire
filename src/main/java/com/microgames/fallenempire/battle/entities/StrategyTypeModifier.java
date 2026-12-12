package com.microgames.fallenempire.battle.entities;

import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/**
 * Bufo/desbufo de una estrategia mientras dura.
 */
@Entity
@Table(name = "fe_strategy_type_modifier")
public class StrategyTypeModifier extends ModifierSpec {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "strategy_type_id")
    private StrategyType strategyType;

    public StrategyType getStrategyType() { return strategyType; }
    public void setStrategyType(StrategyType strategyType) { this.strategyType = strategyType; }
}
