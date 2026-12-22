package com.microgames.fallenempire.fleet;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

import com.microgames.fallenempire.fleet.rules.FleetStance;
import com.microgames.fallenempire.game.entities.Game;
import com.microgames.fallenempire.game.entities.GamePlayer;
import com.microgames.fallenempire.map.StarSystem;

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

/**
 * Flota del mapa estratégico (docs/plan-colonias.md 6.4, paso 5.3): sus naves van en {@link MapFleetShip}. Está en
 * {@code system}; si viaja, ese es el último sistema que dejó, {@code nextSystem} el siguiente y {@code route} los que
 * faltan después (ids separados por comas). Cada tramo termina con un evento de llegada.
 */
@Entity
@Table(name = "fe_map_fleet")
public class MapFleet {

    public static final int MAX_NAME = 40;
    public static final int MAX_ROUTE = 1000;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "game_id", nullable = false)
    private Game game;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "owner_id", nullable = false)
    private GamePlayer owner;

    @Column(nullable = false, length = MAX_NAME)
    private String name;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "system_id", nullable = false)
    private StarSystem system;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "next_system_id")
    private StarSystem nextSystem;

    @Column(nullable = false, length = MAX_ROUTE, columnDefinition = "VARCHAR(1000) NOT NULL DEFAULT ''")
    private String route = "";

    @Column(nullable = false)
    private long legStartAtGameSeconds;

    @Column(nullable = false)
    private long legEndAtGameSeconds;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20, columnDefinition = "VARCHAR(20) NOT NULL DEFAULT 'PRUDENT'")
    private FleetStance stance = FleetStance.DEFAULT;

    /** Tarea que la tiene ocupada (p. ej. una orden logística): el jugador no la mueve, divide ni une. Null = libre. */
    @Column(length = 20, columnDefinition = "VARCHAR(20) NULL")
    private String task;

    /** Mercancía que lleva a bordo (paso 6.2) y cuánta. */
    @Column(name = "cargo_resource", length = 10, columnDefinition = "VARCHAR(10) NULL")
    private String cargoResource;

    @Column(name = "cargo_amount", nullable = false, columnDefinition = "DOUBLE NOT NULL DEFAULT 0")
    private double cargoAmount;

    /** Valor de sus naves al entrar en el combate en curso (paso 7.2); 0 = no combate. */
    @Column(name = "combat_start_value", nullable = false, columnDefinition = "DOUBLE NOT NULL DEFAULT 0")
    private double combatStartValue;

    /**
     * Trabada en combate (paso 7.3): parada frente a flotas hostiles o interceptada. No se divide ni se une, la
     * logística no la mueve y solo puede retirarse a un sistema vecino ({@link #retreatSystemId}).
     */
    @Column(nullable = false, columnDefinition = "BOOLEAN NOT NULL DEFAULT FALSE")
    private boolean engaged;

    /** Sistema vecino al que se retirará por orden del jugador tras la próxima ronda de combate; null = ninguno. */
    @Column(name = "retreat_system_id")
    private Long retreatSystemId;

    /**
     * Intención de asedio (paso 7.5): código del objetivo (warfare.rules.SiegeObjectives) contra la colonia
     * {@link #siegeColonyId} de su sistema; vacío = ninguna. Se borra al ponerse en marcha.
     */
    @Column(name = "siege_objective", nullable = false, length = 20, columnDefinition = "VARCHAR(20) NOT NULL DEFAULT ''")
    private String siegeObjective = "";

    @Column(name = "siege_colony_id")
    private Long siegeColonyId;

    protected MapFleet() {
    }

    public MapFleet(Game game, GamePlayer owner, StarSystem system, String name) {
        this.game = game;
        this.owner = owner;
        this.system = system;
        setName(name);
    }

    public boolean busy() {
        return task != null;
    }

    public boolean loaded() {
        return cargoResource != null && cargoAmount > 0;
    }

    public void load(String resourceCode, double amount) {
        this.cargoResource = resourceCode;
        this.cargoAmount = amount;
    }

    /** Lo que queda a bordo tras descargar; sin nada, vacía la bodega. */
    public void keepCargo(double amount) {
        this.cargoAmount = Math.max(0, amount);
        if (cargoAmount <= 0) {
            cargoResource = null;
        }
    }

    /** Si tiene una intención de asedio declarada. */
    public boolean besieging() {
        return siegeColonyId != null && !siegeObjective.isBlank();
    }

    public void setSiege(String objective, Long colonyId) {
        this.siegeObjective = objective == null ? "" : objective;
        this.siegeColonyId = colonyId;
    }

    public void clearSiege() {
        setSiege("", null);
    }

    public String getSiegeObjective() { return siegeObjective; }
    public Long getSiegeColonyId() { return siegeColonyId; }
    public boolean isEngaged() { return engaged; }
    public void setEngaged(boolean engaged) { this.engaged = engaged; }
    public Long getRetreatSystemId() { return retreatSystemId; }
    public void setRetreatSystemId(Long retreatSystemId) { this.retreatSystemId = retreatSystemId; }
    public double getCombatStartValue() { return combatStartValue; }
    public void setCombatStartValue(double value) { this.combatStartValue = Math.max(0, value); }
    public String getTask() { return task; }
    public void setTask(String task) { this.task = task; }
    public String getCargoResource() { return cargoResource; }
    public double getCargoAmount() { return cargoAmount; }

    public boolean moving() {
        return nextSystem != null;
    }

    /** Los sistemas que faltan después del siguiente. */
    public List<Long> routeIds() {
        if (route.isBlank()) {
            return List.of();
        }
        return Arrays.stream(route.split(",")).map(Long::valueOf).toList();
    }

    public void setRouteIds(List<Long> ids) {
        this.route = ids.stream().map(String::valueOf).collect(Collectors.joining(","));
    }

    /** Empieza un tramo hacia {@code next}. */
    public void startLeg(StarSystem next, long startAt, long endAt) {
        this.nextSystem = next;
        clearSiege();
        this.legStartAtGameSeconds = startAt;
        this.legEndAtGameSeconds = endAt;
    }

    /** Llega al siguiente sistema y queda parada en él. */
    public void arrive() {
        this.system = nextSystem;
        this.nextSystem = null;
    }

    public Long getId() { return id; }
    public Game getGame() { return game; }
    public GamePlayer getOwner() { return owner; }
    public String getName() { return name; }
    public void setName(String name) {
        String n = name == null || name.isBlank() ? "Flota" : name.strip();
        this.name = n.length() > MAX_NAME ? n.substring(0, MAX_NAME) : n;
    }
    public StarSystem getSystem() { return system; }
    public StarSystem getNextSystem() { return nextSystem; }
    public String getRoute() { return route; }
    public long getLegStartAtGameSeconds() { return legStartAtGameSeconds; }
    public long getLegEndAtGameSeconds() { return legEndAtGameSeconds; }
    public FleetStance getStance() { return stance; }
    public void setStance(FleetStance stance) { this.stance = stance; }
}