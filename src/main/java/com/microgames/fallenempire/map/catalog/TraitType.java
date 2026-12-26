package com.microgames.fallenempire.map.catalog;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;

/**
 * Rasgo de planeta: modifica la probabilidad de ser habitable (puntos), la riqueza de una familia, la probabilidad de
 * una característica de sus distritos, el número de distritos o la energía; su
 * descripción va en las notas. La probabilidad de cada rasgo en cada tipo de planeta, en
 * {@link WeightTable#PLANET_TRAITS}. Los negativos nunca salen en el planeta natal.
 */
@Entity
@Table(name = "fe_trait_type")
public class TraitType extends PlaceEntry {

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, columnDefinition = "VARCHAR(20) NOT NULL")
    private TraitTarget target = TraitTarget.NONE;

    /** Familia de recursos, si modifica la riqueza de una (código; vacío si no). */
    @Column(nullable = false, length = 10)
    private String family = "";

    /** Característica de distrito, si cambia su probabilidad (código; vacío si no). */
    @Column(nullable = false, length = 10, columnDefinition = "VARCHAR(10) NOT NULL DEFAULT ''")
    private String zone = "";

    /** Cuánto modifica, en % (+50, -30…). */
    @Column(nullable = false)
    private int modifierPercent;

    @Column(nullable = false)
    private boolean negative;

    protected TraitType() {
    }

    public TraitType(String code, String name) {
        super(code, name);
    }

    public TraitTarget getTarget() { return target; }
    public void setTarget(TraitTarget target) { this.target = target; }
    public String getFamily() { return family; }
    public void setFamily(String family) { this.family = family; }
    public String getZone() { return zone; }
    public void setZone(String zone) { this.zone = zone == null ? "" : zone; }
    public int getModifierPercent() { return modifierPercent; }
    public void setModifierPercent(int modifierPercent) { this.modifierPercent = modifierPercent; }
    public boolean isNegative() { return negative; }
    public void setNegative(boolean negative) { this.negative = negative; }
}
