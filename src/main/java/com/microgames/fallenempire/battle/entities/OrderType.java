package com.microgames.fallenempire.battle.entities;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.Table;
import java.util.HashSet;
import java.util.Set;

/**
 * Catálogo de órdenes de nivel 3 (turnos de 15 min).
 */
@Entity
@Table(name = "fe_order_type")
public class OrderType {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 40)
    private String code;

    @Column(nullable = false, length = 80)
    private String name;

    /** % del grupo que ejecuta la orden (el resto se queda). */
    @Column(nullable = false)
    private int commitmentPercent = 100;

    @Column(nullable = false)
    private int durationTurns = 1;

    /** Turnos de espera tras terminar antes de poder repetirla. */
    @Column(nullable = false)
    private int cooldownTurns = 0;

    /** Zonas que se desplaza la fracción enviada (positivo = hacia el enemigo). */
    @Column(nullable = false)
    private int zoneOffset = 0;

    /** Inteligencia que genera por turno (reconocimiento). */
    @Column(nullable = false)
    private double intelligencePerTurn = 0.0;

    /** Vuelve sola a la zona de origen al terminar. */
    @Column(nullable = false)
    private boolean autoReturn = true;

    /** Puede elegirse al azar si el jugador no da orden. */
    @Column(nullable = false)
    private boolean inRandomPool = false;

    /** Clases que pueden recibirla. Vacío = cualquiera. */
    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(name = "fe_order_type_ship_class",
            joinColumns = @JoinColumn(name = "order_type_id"),
            inverseJoinColumns = @JoinColumn(name = "ship_class_id"))
    private Set<ShipClass> allowedClasses = new HashSet<>();

    public Long getId() { return id; }
    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public int getCommitmentPercent() { return commitmentPercent; }
    public void setCommitmentPercent(int commitmentPercent) { this.commitmentPercent = commitmentPercent; }
    public int getDurationTurns() { return durationTurns; }
    public void setDurationTurns(int durationTurns) { this.durationTurns = durationTurns; }
    public int getCooldownTurns() { return cooldownTurns; }
    public void setCooldownTurns(int cooldownTurns) { this.cooldownTurns = cooldownTurns; }
    public int getZoneOffset() { return zoneOffset; }
    public void setZoneOffset(int zoneOffset) { this.zoneOffset = zoneOffset; }
    public double getIntelligencePerTurn() { return intelligencePerTurn; }
    public void setIntelligencePerTurn(double intelligencePerTurn) { this.intelligencePerTurn = intelligencePerTurn; }
    public boolean isAutoReturn() { return autoReturn; }
    public void setAutoReturn(boolean autoReturn) { this.autoReturn = autoReturn; }
    public boolean isInRandomPool() { return inRandomPool; }
    public void setInRandomPool(boolean inRandomPool) { this.inRandomPool = inRandomPool; }
    public Set<ShipClass> getAllowedClasses() { return allowedClasses; }
    public void setAllowedClasses(Set<ShipClass> allowedClasses) { this.allowedClasses = allowedClasses; }
}
