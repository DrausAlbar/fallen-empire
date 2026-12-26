package com.microgames.fallenempire.colony.catalog;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

/**
 * Modificador de zona (docs/diseno-distritos.md 5.2): un edificio construido en un distrito natural con ese clima,
 * esa característica o ese terreno cambia su producción, sus viviendas o la energía que genera en ese porcentaje (p. ej. granja en clima árido, −20 %).
 * Los de un mismo edificio y efecto se suman. En el distrito orbital no hay zonas: no se aplican.
 */
@Entity
@Table(name = "fe_construction_modifier",
        uniqueConstraints = @UniqueConstraint(columnNames = { "construction_code", "zone_code", "effect" }))
public class ConstructionModifier {

    /** Límites del porcentaje (−100 % deja el efecto a cero). */
    public static final int MIN_PERCENT = -100;
    public static final int MAX_PERCENT = 500;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Código de la construcción (CON01…). */
    @Column(name = "construction_code", nullable = false, length = 10)
    private String constructionCode;

    /** Código del clima o la característica (ZON01…) o del terreno (TER01…) del distrito. */
    @Column(name = "zone_code", nullable = false, length = 10)
    private String zoneCode;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16, columnDefinition = "VARCHAR(16) NOT NULL")
    private ModifierEffect effect;

    /** Porcentaje que suma o resta (−20 = −20 %). */
    @Column(nullable = false)
    private int percent;

    protected ConstructionModifier() {
    }

    public ConstructionModifier(String constructionCode, String zoneCode, ModifierEffect effect, int percent) {
        this.constructionCode = constructionCode;
        this.zoneCode = zoneCode;
        this.effect = effect;
        this.percent = percent;
    }

    public Long getId() { return id; }
    public String getConstructionCode() { return constructionCode; }
    public String getZoneCode() { return zoneCode; }
    public ModifierEffect getEffect() { return effect; }
    public int getPercent() { return percent; }
    public void setPercent(int percent) { this.percent = percent; }
}
