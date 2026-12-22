package com.microgames.fallenempire.colony;

import com.microgames.fallenempire.game.entities.Game;
import com.microgames.fallenempire.game.entities.GamePlayer;
import com.microgames.fallenempire.map.Planet;
import com.microgames.fallenempire.map.Sector;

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
 * Imperio: el estado de un jugador en una partida de colonias (docs/plan-colonias.md 2.1). Nace al elegir su sector
 * inicial (o al empezar la partida, si no lo eligió): su planeta natal pasa a ser su primera colonia. Créditos y
 * puntos de sector; más adelante, reputación y tecnología. Las colonias y bases siguen apuntando al jugador.
 */
@Entity
@Table(name = "fe_empire")
public class Empire {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "game_id", nullable = false)
    private Game game;

    /** El jugador: un imperio por jugador. */
    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "player_id", nullable = false, unique = true)
    private GamePlayer player;

    /** Su sector inicial: uno por imperio (la restricción única impide que dos lo elijan a la vez). */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "home_sector_id", nullable = false, unique = true)
    private Sector homeSector;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "home_planet_id", nullable = false)
    private Planet homePlanet;

    /** Créditos: la moneda global del imperio (las mercancías van en el almacén de cada colonia). */
    @Column(nullable = false)
    private long credits;

    /** Fracción de crédito aún sin sumar (impuestos y mantenimiento por pulso no son números enteros). */
    @Column(nullable = false, columnDefinition = "DOUBLE NOT NULL DEFAULT 0")
    private double creditFraction;

    /** Puntos de sector acumulados (los suma el pulso, paso 9.3). */
    @Column(nullable = false)
    private long points;

    /** Segundo de juego en que nació (0 si fue antes de empezar la partida). */
    @Column(nullable = false)
    private long foundedAtGameSeconds;

    /**
     * Hasta qué segundo de juego dura su protección de novato (0 = ninguna): la tiene quien nace con la partida
     * empezada; la protección de la partida decide si vale (warfare.rules.ProtectionPolicy). Se pierde al asediar.
     */
    @Column(nullable = false, columnDefinition = "BIGINT NOT NULL DEFAULT 0")
    private long protectedUntilGameSeconds;

    /** Inactivo (paso 9.4): su dueño lleva tiempo sin entrar y sus flotas están en postura defensiva. */
    @Column(nullable = false, columnDefinition = "BOOLEAN NOT NULL DEFAULT FALSE")
    private boolean inactive;

    protected Empire() {
    }

    public Empire(Game game, GamePlayer player, Sector homeSector, Planet homePlanet, long credits,
                  long foundedAtGameSeconds) {
        this.game = game;
        this.player = player;
        this.homeSector = homeSector;
        this.homePlanet = homePlanet;
        this.credits = credits;
        this.foundedAtGameSeconds = foundedAtGameSeconds;
    }

    public boolean isInactive() { return inactive; }
    public void setInactive(boolean inactive) { this.inactive = inactive; }
    public long getProtectedUntilGameSeconds() { return protectedUntilGameSeconds; }
    public void setProtectedUntilGameSeconds(long at) { this.protectedUntilGameSeconds = Math.max(0, at); }
    public Long getId() { return id; }
    public Game getGame() { return game; }
    public GamePlayer getPlayer() { return player; }
    public Sector getHomeSector() { return homeSector; }
    public Planet getHomePlanet() { return homePlanet; }
    public long getCredits() { return credits; }
    public void setCredits(long credits) { this.credits = credits; }
    public double getCreditFraction() { return creditFraction; }

    /** Suma (o resta) créditos con decimales: lo entero va a los créditos y la fracción espera al siguiente pulso. */
    public void addCredits(double amount) {
        double total = creditFraction + amount;
        long whole = (long) Math.floor(total);
        credits += whole;
        creditFraction = total - whole;
    }
    public long getPoints() { return points; }
    public void setPoints(long points) { this.points = points; }
    public long getFoundedAtGameSeconds() { return foundedAtGameSeconds; }
}