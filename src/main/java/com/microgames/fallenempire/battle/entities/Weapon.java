package com.microgames.fallenempire.battle.entities;

import jakarta.persistence.Column;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Catálogo de armas.
 */
@Entity
@Table(name = "fe_weapon")
public class Weapon {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 40)
    private String code;

    @Column(nullable = false, length = 80)
    private String name;

    /** Daño por montaje y turno de disparo. */
    @Column(nullable = false)
    private double damage;

    /** Se compara con el blindaje del objetivo (factor con suelo). */
    @Column(nullable = false)
    private double penetration;


    /**
     * Alcance máximo en zonas (distancia efectiva): 0 misma, 1 vecina, 2 ..., 4 línea a línea. Dentro del alcance la
     * distancia solo cuenta en el esquive (tiempo de vuelo y giro).
     */
    @Column(nullable = false)
    private int rangeZones;

    /** Resolución: firma del blanco contra la que el arma acierta el 75 % (más firma, más fácil; menos, más difícil). */
    @Column(nullable = false, columnDefinition = "DOUBLE NOT NULL DEFAULT 0")
    private double resolution = 0.0;

    /** Seguimiento: corrige la trayectoria contra lo que el blanco esquiva mientras el proyectil vuela. */
    @Column(nullable = false, columnDefinition = "DOUBLE NOT NULL DEFAULT 0")
    private double trackingSpeed = 0.0;

    /** Velocidad del proyectil: cuanto más rápido, menos tiempo tiene el blanco para esquivar a distancia. */
    @Column(nullable = false, columnDefinition = "DOUBLE NOT NULL DEFAULT 0")
    private double projectileSpeed = 0.0;

    /** Giro de la montura: cuanto más gira, mejor sigue a un blanco ágil de cerca. 0 = sin perfil (no apunta). */
    @Column(nullable = false, columnDefinition = "DOUBLE NOT NULL DEFAULT 0")
    private double traverse = 0.0;

    /** Progreso de adquisición (0-1) que necesita para disparar: las armas ligeras disparan antes. */
    @Column(nullable = false, columnDefinition = "DOUBLE NOT NULL DEFAULT 1")
    private double lockThreshold = 1.0;

    /** Tamaño de blanco preferido (prioridad de objetivo); null = sin preferencia. */
    @Enumerated(EnumType.STRING)
    @Column(length = 10, columnDefinition = "VARCHAR(10) NULL")
    private ShipSize preferredSize;

    /** 0 = cada turno, 1 = cada 2 turnos, 2 = cada 3... */
    @Column(nullable = false)
    private int cooldownTurns = 0;

    /** Misiles y cazas: las defensas activas pueden anularlos. */
    @Column(nullable = false)
    private boolean interceptable = false;

    /** Visibilidad mínima del objetivo: 1 = solo posición, 2 = identificado. */
    @Column(nullable = false)
    private int minVisibility = 2;

    /** Disparos interceptables por montaje y turno (antiaéreo). */
    @Column(nullable = false)
    private int interceptCapacity = 0;

    /** Munición en reserva por nave (sin contar el cargador). Cada disparo del arma gasta 1 por nave. */
    @Column(nullable = false, columnDefinition = "INT NOT NULL DEFAULT 100")
    private int ammoCapacity = 100;

    /** Disparos seguidos antes de recargar; al vaciarse, recarga durante cooldownTurns turnos desde la reserva. */
    @Column(nullable = false, columnDefinition = "INT NOT NULL DEFAULT 1")
    private int magazineSize = 1;

    /** Turnos entre disparos mientras queda cargador: 0,5 = 2 por turno, 1 = uno por turno, 2 = uno cada 2 turnos. */
    @Column(nullable = false, columnDefinition = "DOUBLE NOT NULL DEFAULT 1")
    private double cadence = 1.0;

    /** Suministros que cuesta reponer 1 munición de la reserva. */
    @Column(nullable = false, columnDefinition = "DOUBLE NOT NULL DEFAULT 1")
    private double ammoCost = 1.0;

    /** Valor del arma (coste futuro), para el equilibrio. */
    @Column(name = "weapon_value", nullable = false, columnDefinition = "DOUBLE NOT NULL DEFAULT 0")
    private double value = 0;

    public Long getId() { return id; }
    public double getValue() { return value; }
    public void setValue(double value) { this.value = value; }
    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public double getDamage() { return damage; }
    public void setDamage(double damage) { this.damage = damage; }
    public double getPenetration() { return penetration; }
    public void setPenetration(double penetration) { this.penetration = penetration; }
    public ShipSize getPreferredSize() { return preferredSize; }
    public void setPreferredSize(ShipSize preferredSize) { this.preferredSize = preferredSize; }
    public double getResolution() { return resolution; }
    public void setResolution(double resolution) { this.resolution = resolution; }
    public double getTrackingSpeed() { return trackingSpeed; }
    public void setTrackingSpeed(double trackingSpeed) { this.trackingSpeed = trackingSpeed; }
    /**
     * Delación: información que gana el bando enemigo sobre el grupo cada vez que dispara esta arma, sin pasar de
     * revealCap. Calculada con la recarga: un arma lenta delata más por disparo para delatar parecido por turno.
     */
    @Column(nullable = false, columnDefinition = "DOUBLE NOT NULL DEFAULT 0")
    private double revealGain = 0;

    /** Tope de la delación: disparar nunca sube la información del enemigo por encima de este valor. */
    @Column(nullable = false, columnDefinition = "DOUBLE NOT NULL DEFAULT 0")
    private double revealCap = 0;

    /**
     * Bahía de servicio: casco y escudo que repara cada montura por turno, tras el combate, al grupo propio más
     * dañado de su zona (ver CombatEngine.repair). Un arma que repara no dispara.
     */
    @Column(nullable = false, columnDefinition = "DOUBLE NOT NULL DEFAULT 0")
    private double repairHull = 0;

    @Column(nullable = false, columnDefinition = "DOUBLE NOT NULL DEFAULT 0")
    private double repairShield = 0;

    public double getRepairHull() { return repairHull; }
    public void setRepairHull(double repairHull) { this.repairHull = repairHull; }
    public double getRepairShield() { return repairShield; }
    public void setRepairShield(double repairShield) { this.repairShield = repairShield; }
    /** Un arma de servicio (repara) nunca dispara. */
    public boolean isService() { return repairHull > 0 || repairShield > 0; }

    public double getRevealGain() { return revealGain; }
    public void setRevealGain(double revealGain) { this.revealGain = revealGain; }
    public double getRevealCap() { return revealCap; }
    public void setRevealCap(double revealCap) { this.revealCap = revealCap; }

    public double getLockThreshold() { return lockThreshold; }
    public void setLockThreshold(double lockThreshold) { this.lockThreshold = lockThreshold; }
    public double getProjectileSpeed() { return projectileSpeed; }
    public void setProjectileSpeed(double projectileSpeed) { this.projectileSpeed = projectileSpeed; }
    public double getTraverse() { return traverse; }
    public void setTraverse(double traverse) { this.traverse = traverse; }
    public int getRangeZones() { return rangeZones; }
    public void setRangeZones(int rangeZones) { this.rangeZones = rangeZones; }
    public int getCooldownTurns() { return cooldownTurns; }
    public void setCooldownTurns(int cooldownTurns) { this.cooldownTurns = cooldownTurns; }
    public boolean isInterceptable() { return interceptable; }
    public void setInterceptable(boolean interceptable) { this.interceptable = interceptable; }
    public int getMinVisibility() { return minVisibility; }
    public void setMinVisibility(int minVisibility) { this.minVisibility = minVisibility; }
    public int getInterceptCapacity() { return interceptCapacity; }
    public void setInterceptCapacity(int interceptCapacity) { this.interceptCapacity = interceptCapacity; }
    public int getAmmoCapacity() { return ammoCapacity; }
    public void setAmmoCapacity(int ammoCapacity) { this.ammoCapacity = ammoCapacity; }
    public int getMagazineSize() { return magazineSize; }
    public void setMagazineSize(int magazineSize) { this.magazineSize = magazineSize; }
    public double getCadence() { return cadence; }
    public void setCadence(double cadence) { this.cadence = cadence; }
    public double getAmmoCost() { return ammoCost; }
    public void setAmmoCost(double ammoCost) { this.ammoCost = ammoCost; }
}
