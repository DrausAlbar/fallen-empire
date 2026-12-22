package com.microgames.fallenempire.fleet;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import com.microgames.fallenempire.colony.Colony;
import com.microgames.fallenempire.game.entities.Game;

/**
 * Pedido de naves en el astillero de una colonia (docs/plan-colonias.md 5.2). El primero de la cola está en marcha
 * ({@code endsAtGameSeconds} > 0) con la nave en curso; el fin de cada nave es un evento. El coste por nave se guarda
 * al encargar (lo pagado y lo que se devuelve al cancelar no cambia si luego se edita el catálogo).
 */
@Entity
@Table(name = "fe_ship_order")
public class ShipOrder {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "game_id", nullable = false)
    private Game game;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "colony_id", nullable = false)
    private Colony colony;

    @Column(name = "class_code", nullable = false, length = 30)
    private String classCode;

    /** Naves que faltan, contando la que está en marcha. */
    @Column(nullable = false)
    private int remaining;

    @Column(nullable = false)
    private long unitCredits;

    /** Mercancías por nave: "RES031=25;RES054=15". */
    @Column(nullable = false, length = 500)
    private String unitInputs = "";

    /** Segundos de una nave con astillero de nivel 1. */
    @Column(nullable = false)
    private int unitSeconds;

    @Column(nullable = false)
    private long startedAtGameSeconds;

    @Column(nullable = false)
    private long endsAtGameSeconds;

    protected ShipOrder() {
    }

    public ShipOrder(Game game, Colony colony, String classCode, int quantity, long unitCredits, String unitInputs,
                     int unitSeconds) {
        this.game = game;
        this.colony = colony;
        this.classCode = classCode;
        this.remaining = quantity;
        this.unitCredits = unitCredits;
        this.unitInputs = unitInputs == null ? "" : unitInputs;
        this.unitSeconds = unitSeconds;
    }

    public boolean running() {
        return endsAtGameSeconds > 0;
    }

    public void start(long at, long seconds) {
        this.startedAtGameSeconds = at;
        this.endsAtGameSeconds = at + Math.max(1, seconds);
    }

    /** Una nave terminada: queda parado hasta empezar la siguiente. */
    public void shipDone() {
        remaining--;
        startedAtGameSeconds = 0;
        endsAtGameSeconds = 0;
    }

    public Long getId() { return id; }
    public Game getGame() { return game; }
    public Colony getColony() { return colony; }
    public String getClassCode() { return classCode; }
    public int getRemaining() { return remaining; }
    public long getUnitCredits() { return unitCredits; }
    public String getUnitInputs() { return unitInputs; }
    public int getUnitSeconds() { return unitSeconds; }
    public long getStartedAtGameSeconds() { return startedAtGameSeconds; }
    public long getEndsAtGameSeconds() { return endsAtGameSeconds; }
}