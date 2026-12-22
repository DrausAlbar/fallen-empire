package com.microgames.fallenempire.colony;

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
 * encargarla y se devuelve si se cancela.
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

    /** 0 mientras espera en la cola. */
    @Column(nullable = false)
    private long startedAtGameSeconds;

    /** 0 mientras espera en la cola. */
    @Column(nullable = false)
    private long endsAtGameSeconds;

    protected ColonyConstruction() {
    }

    public ColonyConstruction(Colony colony, int position, int slot, String typeCode, int targetLevel,
                              long costCredits) {
        this.colony = colony;
        this.position = position;
        this.slot = slot;
        this.typeCode = typeCode;
        this.targetLevel = targetLevel;
        this.costCredits = costCredits;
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
    public long getCostCredits() { return costCredits; }
    public long getStartedAtGameSeconds() { return startedAtGameSeconds; }
    public long getEndsAtGameSeconds() { return endsAtGameSeconds; }
}