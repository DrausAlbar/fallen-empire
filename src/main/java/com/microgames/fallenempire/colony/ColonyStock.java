package com.microgames.fallenempire.colony;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import com.microgames.fallenempire.colony.catalog.ReserveKind;
import com.microgames.fallenempire.colony.rules.ReserveGoal;
import com.microgames.fallenempire.colony.rules.StopReason;
import com.microgames.fallenempire.colony.rules.StoredLine;

/**
 * Existencias de una mercancía en el almacén de una colonia (paso 4.2) y el sitio que le ha dado el jugador
 * (docs/almacenes.md; las cuentas, en colony.rules.StorageLedger). Las subcolonias de las lunas usan el almacén
 * de la colonia de su planeta. La energía no se guarda.
 */
@Entity
@Table(name = "fe_colony_stock",
        uniqueConstraints = @UniqueConstraint(columnNames = { "colony_id", "resource_code" }))
public class ColonyStock implements StoredLine {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "colony_id", nullable = false)
    private Colony colony;

    @Column(name = "resource_code", nullable = false, length = 10)
    private String resourceCode;

    @Column(nullable = false)
    private double amount;

    /** Espacio asignado, además del depósito propio que le dan los edificios. */
    @Column(nullable = false, columnDefinition = "INT NOT NULL DEFAULT 0")
    private int assigned;

    /** Lo que hay en su reserva de infraestructura ({@link ReserveKind}); no cuenta en {@link #amount}. */
    @Column(nullable = false, columnDefinition = "DOUBLE NOT NULL DEFAULT 0")
    private double reserved;

    /** Espacio bloqueado para una compra que está en camino (factions.TradeRouteOrders); no cuenta en {@link #amount}. */
    @Column(nullable = false, columnDefinition = "DOUBLE NOT NULL DEFAULT 0")
    private double blocked;

    /** Hasta dónde se llena la reserva antes que el almacén ({@link ReserveGoal}); null = el de partida. */
    @Column(name = "reserve_goal", columnDefinition = "INT NULL")
    private Integer reserveGoal;

    /** Si el jugador lo ha quitado de la lista del almacén: no sale mientras esté a 0 y no se espere. */
    @Column(nullable = false, columnDefinition = "BOOLEAN NOT NULL DEFAULT FALSE")
    private boolean unlisted;

    /** Último turno (segundos de juego) en que paró un edificio por faltar, paró uno por no caber o faltó a la población;
     * null = nunca ({@link StopNotices}). */
    @Column(name = "short_at", columnDefinition = "BIGINT NULL")
    private Long shortAt;
    @Column(name = "full_at", columnDefinition = "BIGINT NULL")
    private Long fullAt;
    @Column(name = "need_at", columnDefinition = "BIGINT NULL")
    private Long needAt;

    protected ColonyStock() {
    }

    public ColonyStock(Colony colony, String resourceCode) {
        this.colony = colony;
        this.resourceCode = resourceCode;
    }

    public Long getId() { return id; }
    public Colony getColony() { return colony; }
    @Override
    public String getResourceCode() { return resourceCode; }
    @Override
    public double getAmount() { return amount; }
    @Override
    public void setAmount(double amount) { this.amount = amount; }
    @Override
    public int getAssigned() { return assigned; }
    @Override
    public void setAssigned(int assigned) { this.assigned = Math.max(0, assigned); }
    @Override
    public double getReserved() { return reserved; }
    @Override
    public void setReserved(double reserved) { this.reserved = Math.max(0, reserved); }
    @Override
    public double getBlocked() { return blocked; }
    @Override
    public void setBlocked(double blocked) { this.blocked = Math.max(0, blocked); }

    public void setReserveGoal(int reserveGoal) { this.reserveGoal = reserveGoal; }

    /** El objetivo elegido o, si el jugador no lo ha tocado, el de partida de esa reserva. */
    public int reserveGoal(ReserveKind kind) {
        return reserveGoal == null ? ReserveGoal.initial(kind) : reserveGoal;
    }

    public boolean isUnlisted() { return unlisted; }
    public void setUnlisted(boolean unlisted) { this.unlisted = unlisted; }

    public Long getStoppedAt(StopReason reason) {
        return switch (reason) {
            case INGREDIENT -> shortAt;
            case SPACE -> fullAt;
            case NEED -> needAt;
        };
    }

    public void setStoppedAt(StopReason reason, long atGameSeconds) {
        switch (reason) {
            case INGREDIENT -> shortAt = atGameSeconds;
            case SPACE -> fullAt = atGameSeconds;
            case NEED -> needAt = atGameSeconds;
        }
    }
}