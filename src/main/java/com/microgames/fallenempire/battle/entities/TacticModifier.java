package com.microgames.fallenempire.battle.entities;

import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/** Bonificación de una táctica mientras está activa en el grupo. */
@Entity
@Table(name = "fe_tactic_modifier")
public class TacticModifier extends ModifierSpec {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "tactic_id")
    private Tactic tactic;

    public Tactic getTactic() { return tactic; }
    public void setTactic(Tactic tactic) { this.tactic = tactic; }
}
