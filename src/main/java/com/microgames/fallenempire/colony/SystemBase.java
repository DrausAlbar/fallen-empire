package com.microgames.fallenempire.colony;

import com.microgames.fallenempire.game.entities.GamePlayer;
import com.microgames.fallenempire.map.StarSystem;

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
 * Base estelar de sistema: una por sistema, cerca de la estrella, mayor que el distrito orbital de una colonia. La
 * construye un jugador con colonia en el sistema; da poder político y el control del sistema, que suma para dominar el
 * sector (docs/plan-colonias.md, P10b). No es parte del mapa estático: existe desde que se construye. Cómo se defiende y
 * se disputa, en las fases 7 y 9.
 */
@Entity
@Table(name = "fe_system_base")
public class SystemBase {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "system_id", nullable = false, unique = true)
    private StarSystem system;

    /** Dueño; null si queda sin dueño. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "owner_id")
    private GamePlayer owner;

    @Column(nullable = false)
    private int level = 1;

    /** Instante de juego (segundos) en que se terminó. */
    @Column(nullable = false)
    private long builtAtGameSeconds;

    protected SystemBase() {
    }

    public SystemBase(StarSystem system, GamePlayer owner, long builtAtGameSeconds) {
        this.system = system;
        this.owner = owner;
        this.builtAtGameSeconds = builtAtGameSeconds;
    }

    public Long getId() { return id; }
    public StarSystem getSystem() { return system; }
    public GamePlayer getOwner() { return owner; }
    public void setOwner(GamePlayer owner) { this.owner = owner; }
    public int getLevel() { return level; }
    public void setLevel(int level) { this.level = level; }
    public long getBuiltAtGameSeconds() { return builtAtGameSeconds; }
}