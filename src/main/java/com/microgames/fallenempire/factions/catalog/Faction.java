package com.microgames.fallenempire.factions.catalog;

import java.util.Arrays;
import java.util.List;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import com.microgames.fallenempire.map.catalog.SectorRole;

/**
 * Facción no jugadora (docs/plan-colonias.md 8.1): el Imperio Caído, en el núcleo imperial, y las tres facciones que
 * quieren controlarlo, cada una en su zona de facción. Comercian en su estación de mercado los niveles de recurso de
 * {@link #getTradeTiers()}, vendiendo por encima y comprando por debajo del precio de referencia según
 * {@link #getSpreadPercent()}.
 */
@Entity
@Table(name = "fe_faction")
public class Faction {

    public static final String CODE_PREFIX = "FAC";
    public static final int MAX_NAME = 60;
    public static final int MAX_IDEA = 160;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** FAC01, FAC02…; no cambia. */
    @Column(nullable = false, unique = true, length = 10)
    private String code;

    @Column(nullable = false, unique = true, length = MAX_NAME)
    private String name;

    /** Lo que defiende, en una frase. */
    @Column(nullable = false, length = MAX_IDEA)
    private String idea = "";

    /** Color en el mapa y en la interfaz (#RRGGBB). */
    @Column(nullable = false, length = 9)
    private String color = "#94A3B8";

    /** Dónde está: núcleo imperial o zona de facción. */
    @Column(name = "sector_role", nullable = false, columnDefinition = "VARCHAR(20) NOT NULL DEFAULT 'FACTION_ZONE'")
    private String sectorRole = SectorRole.FACTION_ZONE.name();

    /** Qué zona de facción es la suya (1..3); 0 en el núcleo imperial. */
    @Column(nullable = false)
    private int zone;

    /** Niveles de recurso que compra y vende, separados por comas ("T1,T2"). */
    @Column(name = "trade_tiers", nullable = false, length = 40)
    private String tradeTiers = "";

    /** % sobre el precio de referencia al vender y por debajo al comprar. */
    @Column(name = "spread_percent", nullable = false)
    private double spreadPercent;

    /** Comportamiento en el pulso (FactionBehaviors). */
    @Column(nullable = false, columnDefinition = "VARCHAR(20) NOT NULL DEFAULT 'TRADER'")
    private String behavior = "TRADER";

    protected Faction() {
    }

    public Faction(String code, String name, String idea, String color, SectorRole sectorRole, int zone,
                   String tradeTiers, double spreadPercent, String behavior) {
        this.code = code;
        this.name = name;
        this.idea = idea;
        this.color = color;
        this.sectorRole = sectorRole.name();
        this.zone = zone;
        this.tradeTiers = tradeTiers;
        this.spreadPercent = spreadPercent;
        this.behavior = behavior;
    }

    /** Los niveles que comercia, como lista ("T1", "T2"…). */
    public List<String> tiers() {
        return Arrays.stream(tradeTiers.split(",")).map(String::trim).filter(s -> !s.isEmpty()).toList();
    }

    public SectorRole role() {
        return SectorRole.valueOf(sectorRole);
    }

    public Long getId() { return id; }
    public String getCode() { return code; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getIdea() { return idea; }
    public void setIdea(String idea) { this.idea = idea; }
    public String getColor() { return color; }
    public void setColor(String color) { this.color = color; }
    public String getSectorRole() { return sectorRole; }
    public int getZone() { return zone; }
    public String getTradeTiers() { return tradeTiers; }
    public void setTradeTiers(String tradeTiers) { this.tradeTiers = tradeTiers; }
    public double getSpreadPercent() { return spreadPercent; }
    public void setSpreadPercent(double spreadPercent) { this.spreadPercent = spreadPercent; }
    public String getBehavior() { return behavior; }
}