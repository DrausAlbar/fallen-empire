package com.microgames.fallenempire.battle.entities;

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
import jakarta.persistence.UniqueConstraint;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

/**
 * Qué sabe un bando de cada grupo enemigo: su inteligencia (0-100), que cada tick se acerca a su objetivo
 * (IntelFormulas). El nivel (lo que se ve y lo que se puede hacer) se deriva de ella: IntelLevel.of.
 */
@Entity
@Table(name = "fe_battle_visibility",
       uniqueConstraints = @UniqueConstraint(columnNames = { "observer_side_id", "target_stack_id" }))
public class BattleVisibility {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "observer_side_id")
    private BattleSide observerSide;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    @JoinColumn(name = "target_stack_id")
    private BattleStack targetStack;

    /** Inteligencia sobre el grupo (0-100). */
    @Column(nullable = false, columnDefinition = "DOUBLE NOT NULL DEFAULT 0")
    private double intel = 0.0;

    /** Al disparar, el grupo queda revelado hasta este turno. */
    @Column(nullable = false)
    private int revealedUntilTurn = 0;

    /**
     * Grupo del bando observador que recolectó la inteligencia en el último tick: el mejor observador, si su
     * objetivo era mayor que 0 (CombatEngine.updateIntel). Null si nadie la recolectaba (solo se conserva o se pierde).
     * Solo informa (la tarjeta grande separa "Recolectando" y "Compartiendo"); id suelto, sin relación.
     */
    @Column(name = "best_observer_id")
    private Long bestObserverId;

    /** Canal que dio el objetivo más alto en el último tick (o el disparo oído); null si nadie lo detectaba. */
    @Enumerated(EnumType.STRING)
    @Column(name = "detected_by", columnDefinition = "VARCHAR(12)")
    private IntelChannel detectedBy;

    /**
     * Señal bruta del último tick por canal (CombatEngine.recordSignals: la del mejor observador de cada canal; 0 si
     * no lo captaba). Solo informa: la tarjeta del contacto la enseña para el equilibrio.
     */
    @Column(name = "radar_signal", nullable = false, columnDefinition = "DOUBLE NOT NULL DEFAULT 0")
    private double radarSignal;

    @Column(name = "electronic_signal", nullable = false, columnDefinition = "DOUBLE NOT NULL DEFAULT 0")
    private double electronicSignal;

    @Column(name = "thermal_signal", nullable = false, columnDefinition = "DOUBLE NOT NULL DEFAULT 0")
    private double thermalSignal;

    /** Bulto de la zona (radar y térmico de todos sus grupos juntos). */
    @Column(name = "zone_signal", nullable = false, columnDefinition = "DOUBLE NOT NULL DEFAULT 0")
    private double zoneSignal;

    /** Disparos oídos este tick (CombatEngine.pulse). */
    @Column(name = "fire_signal", nullable = false, columnDefinition = "DOUBLE NOT NULL DEFAULT 0")
    private double fireSignal;

    public Long getId() { return id; }
    public BattleSide getObserverSide() { return observerSide; }
    public void setObserverSide(BattleSide observerSide) { this.observerSide = observerSide; }
    public BattleStack getTargetStack() { return targetStack; }
    public void setTargetStack(BattleStack targetStack) { this.targetStack = targetStack; }
    public double getIntel() { return intel; }
    public void setIntel(double intel) { this.intel = intel; }
    public int getRevealedUntilTurn() { return revealedUntilTurn; }
    public void setRevealedUntilTurn(int revealedUntilTurn) { this.revealedUntilTurn = revealedUntilTurn; }
    public Long getBestObserverId() { return bestObserverId; }
    public void setBestObserverId(Long bestObserverId) { this.bestObserverId = bestObserverId; }
    public IntelChannel getDetectedBy() { return detectedBy; }
    public void setDetectedBy(IntelChannel detectedBy) { this.detectedBy = detectedBy; }
    public double getRadarSignal() { return radarSignal; }
    public void setRadarSignal(double radarSignal) { this.radarSignal = radarSignal; }
    public double getElectronicSignal() { return electronicSignal; }
    public void setElectronicSignal(double electronicSignal) { this.electronicSignal = electronicSignal; }
    public double getThermalSignal() { return thermalSignal; }
    public void setThermalSignal(double thermalSignal) { this.thermalSignal = thermalSignal; }
    public double getZoneSignal() { return zoneSignal; }
    public void setZoneSignal(double zoneSignal) { this.zoneSignal = zoneSignal; }
    public double getFireSignal() { return fireSignal; }
    public void setFireSignal(double fireSignal) { this.fireSignal = fireSignal; }
}
