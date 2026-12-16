package com.microgames.fallenempire.battle.entities;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/**
 * Bufo/desbufo de una orden mientras dura.
 */
@Entity
@Table(name = "fe_order_type_modifier")
public class OrderTypeModifier extends ModifierSpec {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_type_id")
    private OrderType orderType;

    /** Solo vale en destino (desde que llega hasta que emprende el regreso), no en el viaje: la adquisición del bombardeo. */
    @Column(name = "on_station", nullable = false, columnDefinition = "BOOLEAN NOT NULL DEFAULT FALSE")
    private boolean onStation;

    public boolean isOnStation() { return onStation; }
    public void setOnStation(boolean onStation) { this.onStation = onStation; }

    public OrderType getOrderType() { return orderType; }
    public void setOrderType(OrderType orderType) { this.orderType = orderType; }
}
