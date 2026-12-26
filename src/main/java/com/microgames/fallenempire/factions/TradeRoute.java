package com.microgames.fallenempire.factions;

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
import com.microgames.fallenempire.factions.rules.TradeKind;
import com.microgames.fallenempire.factions.rules.TradeRouteRules;
import com.microgames.fallenempire.game.entities.Game;
import com.microgames.fallenempire.game.entities.GamePlayer;

/**
 * Una ruta comercial ocupada: una compra o una venta de una colonia al Imperio Caído, en camino
 * ({@link TradeRouteRules}). Al terminar se borra.
 */
@Entity
@Table(name = "fe_trade_route")
public class TradeRoute {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "game_id", nullable = false)
    private Game game;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "owner_id", nullable = false)
    private GamePlayer owner;

    /** La colonia dueña del almacén (la del planeta, no una luna). */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "colony_id", nullable = false)
    private Colony colony;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10, columnDefinition = "VARCHAR(10) NOT NULL")
    private TradeKind kind;

    @Column(name = "resource_code", nullable = false, length = 10)
    private String resourceCode;

    @Column(nullable = false)
    private int amount;

    /** Lo pagado en una compra o lo que se cobrará al terminar una venta. */
    @Column(nullable = false)
    private long credits;

    @Column(nullable = false)
    private long startedAtGameSeconds;

    @Column(nullable = false)
    private long endsAtGameSeconds;

    protected TradeRoute() {
    }

    public TradeRoute(Game game, GamePlayer owner, Colony colony, TradeKind kind, String resourceCode, int amount,
                      long credits, long startedAtGameSeconds) {
        this.game = game;
        this.owner = owner;
        this.colony = colony;
        this.kind = kind;
        this.resourceCode = resourceCode;
        this.amount = amount;
        this.credits = credits;
        this.startedAtGameSeconds = startedAtGameSeconds;
        this.endsAtGameSeconds = startedAtGameSeconds + TradeRouteRules.SECONDS;
    }

    public Long getId() { return id; }
    public Game getGame() { return game; }
    public GamePlayer getOwner() { return owner; }
    public Colony getColony() { return colony; }
    public TradeKind getKind() { return kind; }
    public String getResourceCode() { return resourceCode; }
    public int getAmount() { return amount; }
    public long getCredits() { return credits; }
    public long getStartedAtGameSeconds() { return startedAtGameSeconds; }
    public long getEndsAtGameSeconds() { return endsAtGameSeconds; }
}
