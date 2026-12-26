package com.microgames.fallenempire.logistics;

import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;

import com.microgames.fallenempire.colony.Colony;
import com.microgames.fallenempire.colony.ColonyStocks;
import com.microgames.fallenempire.colony.IncomingGoods;

/** Lo que las órdenes logísticas en marcha llevan a un almacén (también las que van a sus lunas); las pausadas no cuentan. */
@Component
public class LogisticsIncoming implements IncomingGoods {

    private final LogisticsOrderRepository orders;

    public LogisticsIncoming(LogisticsOrderRepository orders) {
        this.orders = orders;
    }

    @Override
    public Set<String> incoming(Colony root) {
        return orders.findByOwnerIdOrderById(root.getOwner().getId()).stream().filter(o -> !o.isPaused())
                .filter(o -> ColonyStocks.warehouseOf(o.getDestination()).getId().equals(root.getId()))
                .map(LogisticsOrder::getResourceCode).collect(Collectors.toSet());
    }
}
