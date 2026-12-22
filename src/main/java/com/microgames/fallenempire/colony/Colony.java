package com.microgames.fallenempire.colony;

import com.microgames.fallenempire.game.entities.Game;
import com.microgames.fallenempire.game.entities.GamePlayer;
import com.microgames.fallenempire.map.Planet;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;

/**
 * Colonia: un planeta con dueño (docs/plan-colonias.md 6.4). Un dueño por planeta. Las subcolonias de las lunas
 * apuntan a la colonia de su planeta ({@code parent}) y comparten su almacén (paso 4.2). Los edificios, la población y
 * el distrito orbital llegan en la fase 4.
 */
@Entity
@Table(name = "fe_colony")
public class Colony {

    public static final int MAX_NAME = 40;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "game_id", nullable = false)
    private Game game;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "owner_id", nullable = false)
    private GamePlayer owner;

    /** El planeta o la luna: una colonia por cuerpo. */
    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "planet_id", nullable = false, unique = true)
    private Planet planet;

    /** La colonia del planeta, si esta es la subcolonia de una de sus lunas. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "parent_id")
    private Colony parent;

    @Column(nullable = false, length = MAX_NAME)
    private String name;

    @Column(nullable = false)
    private long foundedAtGameSeconds;

    /** Habitantes (paso 4.4). */
    @Column(nullable = false, columnDefinition = "DOUBLE NOT NULL DEFAULT 0")
    private double population;

    /** Parte cubierta de cada nivel de necesidad en el último pulso (0 a 1). */
    @Column(nullable = false, columnDefinition = "DOUBLE NOT NULL DEFAULT 0")
    private double basicMet;

    @Column(nullable = false, columnDefinition = "DOUBLE NOT NULL DEFAULT 0")
    private double comfortMet;

    @Column(nullable = false, columnDefinition = "DOUBLE NOT NULL DEFAULT 0")
    private double luxuryMet;

    /** Bloqueada por flotas hostiles que dominan su órbita (paso 7.5): no entra ni sale mercancía. */
    @Column(nullable = false, columnDefinition = "BOOLEAN NOT NULL DEFAULT FALSE")
    private boolean blockaded;

    protected Colony() {
    }

    public Colony(Game game, GamePlayer owner, Planet planet, Colony parent, String name, long foundedAtGameSeconds) {
        this.game = game;
        this.owner = owner;
        this.planet = planet;
        this.parent = parent;
        this.name = name.length() > MAX_NAME ? name.substring(0, MAX_NAME) : name;
        this.foundedAtGameSeconds = foundedAtGameSeconds;
    }

    public Long getId() { return id; }
    public Game getGame() { return game; }
    public GamePlayer getOwner() { return owner; }
    public Planet getPlanet() { return planet; }
    public Colony getParent() { return parent; }
    public String getName() { return name; }
    public long getFoundedAtGameSeconds() { return foundedAtGameSeconds; }
    public double getPopulation() { return population; }
    public void setPopulation(double population) { this.population = population; }
    public double getBasicMet() { return basicMet; }
    public double getComfortMet() { return comfortMet; }
    public double getLuxuryMet() { return luxuryMet; }
    public boolean isBlockaded() { return blockaded; }
    public void setBlockaded(boolean blockaded) { this.blockaded = blockaded; }
    public void setNeedsMet(double basic, double comfort, double luxury) {
        this.basicMet = basic;
        this.comfortMet = comfort;
        this.luxuryMet = luxury;
    }
}