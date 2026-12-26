package com.microgames.fallenempire.colony;

import java.util.Optional;

import com.microgames.fallenempire.colony.catalog.DistrictSpecialization;
import com.microgames.fallenempire.colony.rules.BuildRules;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/**
 * Una obra en la cola de una colonia (paso 4.3): qué se construye o mejora, dónde y a qué nivel. La primera de la cola
 * está en marcha ({@code endsAtGameSeconds} > 0) y su fin es un evento; las demás esperan. El coste se paga al
 * encargarla y se devuelve si se cancela. También una demolición ({@link #demolition}): baja un nivel, sin coste; o
 * un cambio de la especialización de un distrito ({@link #specialization}): no cambia el nivel.
 */
@Entity
@Table(name = "fe_colony_construction")
public class ColonyConstruction {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "colony_id", nullable = false)
    private Colony colony;

    @Column(nullable = false)
    private int position;

    @Column(nullable = false)
    private int slot;

    @Column(name = "type_code", nullable = false, length = 10)
    private String typeCode;

    @Column(nullable = false)
    private int targetLevel;

    @Column(nullable = false)
    private long costCredits;

    /** Mercancías pagadas: "RES016=15" (se devuelven al cancelar). */
    @Column(name = "cost_goods", nullable = false, length = 200, columnDefinition = "VARCHAR(200) NOT NULL DEFAULT ''")
    private String costGoods = "";

    /** Si derriba el último nivel del edificio en vez de construir; {@code targetLevel} es el nivel en el que queda (0 = ninguno). */
    @Column(nullable = false, columnDefinition = "BOOLEAN NOT NULL DEFAULT FALSE")
    private boolean demolition;

    /** Si cambia la especialización del distrito, la nueva (colony.catalog.DistrictSpecialization); vacío en las demás obras. */
    @Column(nullable = false, length = 10, columnDefinition = "VARCHAR(10) NOT NULL DEFAULT ''")
    private String specialization = "";

    /** 0 mientras espera en la cola. */
    @Column(nullable = false)
    private long startedAtGameSeconds;

    /** 0 mientras espera en la cola. */
    @Column(nullable = false)
    private long endsAtGameSeconds;

    protected ColonyConstruction() {
    }

    public ColonyConstruction(Colony colony, int position, int slot, String typeCode, int targetLevel,
                              long costCredits, String costGoods) {
        this.colony = colony;
        this.position = position;
        this.slot = slot;
        this.typeCode = typeCode;
        this.targetLevel = targetLevel;
        this.costCredits = costCredits;
        this.costGoods = costGoods;
    }

    /** La demolición del último nivel de ese edificio: ni cuesta ni devuelve nada. */
    public static ColonyConstruction demolition(ColonyBuilding b) {
        ColonyConstruction c = new ColonyConstruction(b.getColony(), b.getPosition(), b.getSlot(), b.getTypeCode(),
                BuildRules.demolishedLevel(b.getLevel()), 0, "");
        c.demolition = true;
        return c;
    }

    /** El cambio de especialización del distrito de ese gobierno de distrito, ya pagado. */
    public static ColonyConstruction specialization(ColonyBuilding office, DistrictSpecialization to, long credits) {
        ColonyConstruction c = new ColonyConstruction(office.getColony(), office.getPosition(), office.getSlot(),
                office.getTypeCode(), office.getLevel(), credits, "");
        c.specialization = to.name();
        return c;
    }

    public boolean running() {
        return endsAtGameSeconds > 0;
    }

    public void start(long at, long seconds) {
        this.startedAtGameSeconds = at;
        this.endsAtGameSeconds = at + Math.max(1, seconds);
    }

    public Long getId() { return id; }
    public Colony getColony() { return colony; }
    public int getPosition() { return position; }
    public int getSlot() { return slot; }
    public String getTypeCode() { return typeCode; }
    public int getTargetLevel() { return targetLevel; }
    public boolean isDemolition() { return demolition; }
    public Optional<DistrictSpecialization> getSpecialization() { return DistrictSpecialization.parse(specialization); }
    public long getCostCredits() { return costCredits; }
    public String getCostGoods() { return costGoods; }
    public long getStartedAtGameSeconds() { return startedAtGameSeconds; }
    public long getEndsAtGameSeconds() { return endsAtGameSeconds; }
}