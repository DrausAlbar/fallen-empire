package com.microgames.fallenempire.colony;

import com.microgames.fallenempire.colony.rules.PopulationRules;
import com.microgames.fallenempire.colony.rules.StabilityRules;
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

    /** Escala de su población: 1, la de antes de los grupos de población; las nuevas nacen con la actual. */
    @Column(name = "population_scale", nullable = false, columnDefinition = "INT NOT NULL DEFAULT 1")
    private int populationScale = PopulationRules.GROUPS_SCALE;

    /** Parte cubierta de cada nivel de necesidad en el último pulso (0 a 1). */
    @Column(nullable = false, columnDefinition = "DOUBLE NOT NULL DEFAULT 0")
    private double basicMet;

    @Column(nullable = false, columnDefinition = "DOUBLE NOT NULL DEFAULT 0")
    private double comfortMet;

    @Column(nullable = false, columnDefinition = "DOUBLE NOT NULL DEFAULT 0")
    private double luxuryMet;

    /** Estabilidad, de 0 a 100 (colony.rules.StabilityRules); las colonias de antes empiezan como las nuevas. */
    @Column(nullable = false, columnDefinition = "DOUBLE NOT NULL DEFAULT 50")
    private double stability = StabilityRules.START;

    /** Bloqueada por flotas hostiles que dominan su órbita (paso 7.5): no entra ni sale mercancía. */
    @Column(nullable = false, columnDefinition = "BOOLEAN NOT NULL DEFAULT FALSE")
    private boolean blockaded;

    /** Reserva de energía del almacén (colony.ColonyStore); solo la de la colonia del planeta. */
    @Column(name = "energy_reserve", nullable = false, columnDefinition = "DOUBLE NOT NULL DEFAULT 0")
    private double energyReserve;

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
    /** Pasa su población a la escala de los grupos si aún no lo está; dice si ha cambiado. */
    public boolean ensurePopulationScale() {
        if (populationScale == PopulationRules.GROUPS_SCALE) {
            return false;
        }
        population = population * PopulationRules.GROUPS_SCALE / Math.max(1, populationScale);
        populationScale = PopulationRules.GROUPS_SCALE;
        return true;
    }

    public double getBasicMet() { return basicMet; }
    public double getComfortMet() { return comfortMet; }
    public double getLuxuryMet() { return luxuryMet; }
    public double getStability() { return stability; }
    public void setStability(double stability) { this.stability = Math.clamp(stability, 0, StabilityRules.MAX); }
    public boolean isBlockaded() { return blockaded; }
    public void setBlockaded(boolean blockaded) { this.blockaded = blockaded; }
    public double getEnergyReserve() { return energyReserve; }
    public void setEnergyReserve(double energyReserve) { this.energyReserve = Math.max(0, energyReserve); }
    public void setNeedsMet(double basic, double comfort, double luxury) {
        this.basicMet = basic;
        this.comfortMet = comfort;
        this.luxuryMet = luxury;
    }
}