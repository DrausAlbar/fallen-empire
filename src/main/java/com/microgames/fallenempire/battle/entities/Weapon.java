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
     * Alcance máximo en unidades del eje (0-3000): distancia entre las posiciones de los dos grupos. Dentro del alcance
     * la distancia cuenta en el esquive (tiempo de vuelo y giro) y en la defensa contra misiles.
     */
    @Column(name = "range_units", nullable = false, columnDefinition = "INT NOT NULL DEFAULT 0")
    private int rangeUnits;

    /**
     * Solo misiles (interceptable): velocidad en unidades del eje por tick, como las naves. Da los intentos del
     * antiaéreo por su vuelo simulado (CombatFormulas.interceptAttempts) y, frente a las bengalas, MISSILE_REFERENCE_SPEED
     * (la del torpedo) = ×1, más rápido, más difícil de desviar (CombatFormulas.missileSpeedFactor). 0 = un intento y la
     * de referencia.
     */
    @Column(name = "missile_speed", nullable = false, columnDefinition = "DOUBLE NOT NULL DEFAULT 0")
    private double missileSpeed = 0;

    /**
     * Solo bahías: suministros que reparte por tick cada montura de cada nave para reponer munición a otro grupo
     * (CombatEngine.resupply). > 0 = arma de servicio (no dispara).
     */
    @Column(name = "resupply_budget", nullable = false, columnDefinition = "DOUBLE NOT NULL DEFAULT 0")
    private double resupplyBudget = 0;

    /** Resolución: firma del blanco contra la que el arma acierta el 75 % (más firma, más fácil; menos, más difícil). */
    @Column(nullable = false, columnDefinition = "DOUBLE NOT NULL DEFAULT 0")
    private double resolution = 0.0;

    /** Seguimiento de la montura: cuanto más sigue, mejor acierta de cerca a un blanco que cruza el visor deprisa. */
    @Column(nullable = false, columnDefinition = "DOUBLE NOT NULL DEFAULT 0")
    private double trackingSpeed = 0.0;

    /** Velocidad del proyectil: cuanto más rápido, menos tiempo tiene el blanco para esquivar a distancia. */
    @Column(nullable = false, columnDefinition = "DOUBLE NOT NULL DEFAULT 0")
    private double projectileSpeed = 0.0;

    /**
     * Firma mínima: la firma del grupo blanco que el arma necesita; con más acierta más y con menos, menos
     * (CombatFormulas.signatureBonus). 0 = no cuenta.
     */
    @Column(nullable = false, columnDefinition = "DOUBLE NOT NULL DEFAULT 0")
    private double minSignature = 0.0;

    /**
     * Umbral de pista (0-1): barra de la pista del grupo sobre el blanco que necesita para dispararle. Las armas
     * ligeras disparan con una pista a medias; las pesadas necesitan la pista completa (TrackingFormulas).
     */
    @Column(nullable = false, columnDefinition = "DOUBLE NOT NULL DEFAULT 1")
    private double lockThreshold = 1.0;

    /**
     * Fijación propia (misiles y torpedos): ticks que tarda en fijar su blanco con la pista completa (con media pista,
     * el doble). Se gasta al disparar. 0 = sin fijación propia: basta con el umbral de pista.
     */
    @Column(name = "lock_ticks", nullable = false, columnDefinition = "DOUBLE NOT NULL DEFAULT 0")
    private double lockTicks = 0;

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

    /**
     * Inteligencia mínima sobre el blanco para seguirlo y dispararle (0-100; ver IntelLevel: 60 Analizando, 80
     * Escaneando...). Es la única regla de cuándo se puede disparar: la decide cada arma.
     */
    @Column(nullable = false, columnDefinition = "DOUBLE NOT NULL DEFAULT 60")
    private double minIntel = 60;

    /**
     * Contramedida (bengalas): probabilidad de desviar cada misil o torpedo lanzado contra su propio grupo, 0-1, antes
     * de la distancia y la velocidad del misil (CombatFormulas.missileStopChance). Cada misil desviado gasta 1 bengala
     * de una nave. Nunca dispara. 0 = no es contramedida.
     */
    @Column(name = "self_defense", nullable = false, columnDefinition = "DOUBLE NOT NULL DEFAULT 0")
    private double selfDefense = 0;

    /**
     * Más de 0: el arma es antiaérea e intercepta misiles. Los misiles que atiende por tick y montura ya no salen de
     * aquí sino de su cadencia (Ammo.shotsPerTurn); ver CombatEngine.baseInterceptCapacity.
     */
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
     * Emisión por disparo (una montura de una nave): la andanada emite esto × disparos^0,68 (IntelFormulas.volleyEmission)
     * por su canal (emissionType), y si el pasivo enemigo la oye su inteligencia salta (CombatEngine.pulse). 0 = no
     * delata (bengalas, bahías).
     */
    @Column(nullable = false, columnDefinition = "DOUBLE NOT NULL DEFAULT 0")
    private double emission = 0;

    /** Canal de la emisión del disparo: térmica (cañones, torpedos) o electrónica (radar de tiro, guiado). */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, columnDefinition = "VARCHAR(12) NOT NULL DEFAULT 'THERMAL'")
    private EmissionType emissionType = EmissionType.THERMAL;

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
    public double getMissileSpeed() { return missileSpeed; }
    public void setMissileSpeed(double missileSpeed) { this.missileSpeed = missileSpeed; }
    public double getResupplyBudget() { return resupplyBudget; }
    public void setResupplyBudget(double resupplyBudget) { this.resupplyBudget = resupplyBudget; }
    /** Un arma de servicio (repara o reabastece) nunca dispara. */
    public boolean isService() { return repairHull > 0 || repairShield > 0 || resupplyBudget > 0; }
    public double getSelfDefense() { return selfDefense; }
    public void setSelfDefense(double selfDefense) { this.selfDefense = selfDefense; }
    /** Contramedida (bengalas): solo desvía misiles lanzados contra su grupo. */
    public boolean isCountermeasure() { return selfDefense > 0; }
    /** No dispara a blancos: servicio o contramedida. */
    public boolean isPassive() { return isService() || isCountermeasure(); }

    public double getEmission() { return emission; }
    public void setEmission(double emission) { this.emission = emission; }
    public EmissionType getEmissionType() { return EmissionType.orDefault(emissionType); }
    public void setEmissionType(EmissionType emissionType) { this.emissionType = emissionType; }

    public double getLockThreshold() { return lockThreshold; }
    public void setLockThreshold(double lockThreshold) { this.lockThreshold = lockThreshold; }
    public double getLockTicks() { return lockTicks; }
    public void setLockTicks(double lockTicks) { this.lockTicks = lockTicks; }
    public double getProjectileSpeed() { return projectileSpeed; }
    public void setProjectileSpeed(double projectileSpeed) { this.projectileSpeed = projectileSpeed; }
    public double getMinSignature() { return minSignature; }
    public void setMinSignature(double minSignature) { this.minSignature = minSignature; }
    public int getRangeUnits() { return rangeUnits; }
    public void setRangeUnits(int rangeUnits) { this.rangeUnits = rangeUnits; }
    public int getCooldownTurns() { return cooldownTurns; }
    public void setCooldownTurns(int cooldownTurns) { this.cooldownTurns = cooldownTurns; }
    public boolean isInterceptable() { return interceptable; }
    public void setInterceptable(boolean interceptable) { this.interceptable = interceptable; }
    public double getMinIntel() { return minIntel; }
    public void setMinIntel(double minIntel) { this.minIntel = minIntel; }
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
