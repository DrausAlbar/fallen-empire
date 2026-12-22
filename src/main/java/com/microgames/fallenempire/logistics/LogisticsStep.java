package com.microgames.fallenempire.logistics;

import org.springframework.stereotype.Component;

import com.microgames.fallenempire.game.engine.PulseContext;
import com.microgames.fallenempire.game.engine.PulseStage;
import com.microgames.fallenempire.game.engine.PulseStep;

/** Etapa de logística del pulso (paso 6.2): cada orden carga, viaja o descarga ({@link LogisticsOrders#pulse}). */
@Component
public class LogisticsStep implements PulseStep {

    private final LogisticsOrders orders;

    public LogisticsStep(LogisticsOrders orders) {
        this.orders = orders;
    }

    @Override
    public PulseStage stage() {
        return PulseStage.LOGISTICS;
    }

    @Override
    public String code() {
        return "logistica";
    }

    @Override
    public void run(PulseContext context) {
        orders.pulse(context.game(), context.atGameSeconds());
    }
}