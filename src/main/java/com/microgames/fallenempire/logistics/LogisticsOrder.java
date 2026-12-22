package com.microgames.fallenempire.logistics;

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

import com.microgames.fallenempire.colony.Colony;
import com.microgames.fallenempire.fleet.MapFleet;
import com.microgames.fallenempire.game.entities.Game;
import com.microgames.fallenempire.game.entities.GamePlayer;
import com.microgames.fallenempire.logistics.rules.LogisticsProblem;

/**
 * Orden logística (docs/plan-colonias.md 6.5, paso 6.2): llevar una mercancía de una colonia propia a otra, hasta una
 * cantidad por ciclo imperial, dejando un mínimo en el origen, con una flota de carga asignada que va y viene. Lo que
 * lleva cada viaje va a bordo de la flota ({@link MapFleet}).
 */
@Entity
@Table(name = "fe_logistics_order")
public class LogisticsOrder {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "game_id", nullable = false)
    private Game game;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "owner_id", nullable = false)
    private GamePlayer owner;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "origin_id", nullable = false)
    private Colony origin;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "destination_id", nullable = false)
    private Colony destination;

    @Column(name = "resource_code", nullable = false, length = 10)
    private String resourceCode;

    @Column(nullable = false)
    private double perCycle;

    /** Mínimo que dejar en el almacén de origen. */
    @Column(nullable = false)
    private double keepAtOrigin;

    /** 1..5: con poca mercancía en un origen, carga antes la de más prioridad. */
    @Column(nullable = false)
    private int priority;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "fleet_id")
    private MapFleet fleet;

    @Column(nullable = false)
    private boolean paused;

    /** Primer segundo del ciclo al que se refiere {@code delivered}. */
    @Column(nullable = false)
    private long cycleStartAtGameSeconds;

    @Column(nullable = false)
    private double delivered;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20, columnDefinition = "VARCHAR(20) NOT NULL DEFAULT 'OK'")
    private LogisticsProblem status = LogisticsProblem.OK;

    protected LogisticsOrder() {
    }

    public LogisticsOrder(Game game, GamePlayer owner, Colony origin, Colony destination, String resourceCode,
                          double perCycle, double keepAtOrigin, int priority, MapFleet fleet) {
        this.game = game;
        this.owner = owner;
        this.origin = origin;
        this.destination = destination;
        this.resourceCode = resourceCode;
        this.perCycle = perCycle;
        this.keepAtOrigin = keepAtOrigin;
        this.priority = priority;
        this.fleet = fleet;
    }

    /** Empieza un ciclo nuevo si ha cambiado: lo entregado vuelve a 0. */
    public void rollCycle(long cycleStart) {
        if (cycleStart != cycleStartAtGameSeconds) {
            cycleStartAtGameSeconds = cycleStart;
            delivered = 0;
        }
    }

    public void setNumbers(double perCycle, double keepAtOrigin, int priority) {
        this.perCycle = perCycle;
        this.keepAtOrigin = keepAtOrigin;
        this.priority = priority;
    }

    public void addDelivered(double amount) {
        delivered += amount;
    }

    public Long getId() { return id; }
    public Game getGame() { return game; }
    public GamePlayer getOwner() { return owner; }
    public Colony getOrigin() { return origin; }
    public Colony getDestination() { return destination; }
    public String getResourceCode() { return resourceCode; }
    public double getPerCycle() { return perCycle; }
    public double getKeepAtOrigin() { return keepAtOrigin; }
    public int getPriority() { return priority; }
    public MapFleet getFleet() { return fleet; }
    public void setFleet(MapFleet fleet) { this.fleet = fleet; }
    public boolean isPaused() { return paused; }
    public void setPaused(boolean paused) { this.paused = paused; }
    public long getCycleStartAtGameSeconds() { return cycleStartAtGameSeconds; }
    public double getDelivered() { return delivered; }
    public LogisticsProblem getStatus() { return status; }
    public void setStatus(LogisticsProblem status) { this.status = status; }
}