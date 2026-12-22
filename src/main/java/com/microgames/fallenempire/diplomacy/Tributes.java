package com.microgames.fallenempire.diplomacy;

import java.util.Map;

import org.springframework.stereotype.Component;

import com.microgames.fallenempire.colony.TaxShares;
import com.microgames.fallenempire.diplomacy.rules.TreatyType;
import com.microgames.fallenempire.game.engine.PulseContext;

/** Tributo del protectorado (paso 11): el vasallo paga al protector su % de los impuestos de cada pulso. */
@Component
public class Tributes implements TaxShares {

    private final TreatyRepository treaties;

    public Tributes(TreatyRepository treaties) {
        this.treaties = treaties;
    }

    @Override
    public void share(PulseContext context, Map<Long, Double> taxes) {
        long now = context.atGameSeconds();
        for (Treaty t : treaties.findByGameIdOrderById(context.game().getId())) {
            if (t.getType() != TreatyType.VASSALAGE || !t.inForce(now)) {
                continue;
            }
            long vassal = t.getPlayerB().getId();
            double paid = taxes.getOrDefault(vassal, 0.0) * t.getTributePercent() / 100.0;
            if (paid > 0) {
                taxes.merge(vassal, -paid, Double::sum);
                taxes.merge(t.getPlayerA().getId(), paid, Double::sum);
            }
        }
    }
}