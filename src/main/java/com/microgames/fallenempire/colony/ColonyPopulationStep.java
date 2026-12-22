package com.microgames.fallenempire.colony;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import com.microgames.fallenempire.colony.rules.PopulationRules;
import com.microgames.fallenempire.economy.catalog.NeedTier;
import com.microgames.fallenempire.game.engine.PulseContext;
import com.microgames.fallenempire.game.engine.PulseStage;
import com.microgames.fallenempire.game.engine.PulseStep;

/**
 * Etapa de población del pulso (docs/plan-colonias.md 4.4, P5f): cada colonia consume sus necesidades del almacén,
 * crece o baja según las básicas y paga impuestos al imperio según el lujo ({@link PopulationRules}). Sin azar.
 */
@Component
public class ColonyPopulationStep implements PulseStep {

    private final List<TaxShares> shares;
    private final ColonyRepository colonies;
    private final EmpireRepository empires;
    private final ColonyStocks stocks;
    private final ColonyEconomy economy;

    public ColonyPopulationStep(ColonyRepository colonies, EmpireRepository empires, ColonyStocks stocks,
                                ColonyEconomy economy) {
        this(colonies, empires, stocks, economy, List.of());
    }

    @Autowired
    public ColonyPopulationStep(ColonyRepository colonies, EmpireRepository empires, ColonyStocks stocks,
                                ColonyEconomy economy, List<TaxShares> shares) {
        this.shares = List.copyOf(shares);
        this.colonies = colonies;
        this.empires = empires;
        this.stocks = stocks;
        this.economy = economy;
    }

    @Override
    public PulseStage stage() {
        return PulseStage.POPULATION;
    }

    @Override
    public String code() {
        return "colonias-poblacion";
    }

    @Override
    public void run(PulseContext context) {
        ColonyEconomy.Catalog catalog = economy.catalog();
        Map<Long, Double> taxes = new HashMap<>();
        for (Colony colony : colonies.findByGameIdOrderById(context.game().getId())) {
            double t = live(colony, catalog);
            taxes.merge(colony.getOwner().getId(), t, Double::sum);
        }
        shares.forEach(s -> s.share(context, taxes));
        taxes.forEach((playerId, amount) -> empires.findByPlayerId(playerId)
                .ifPresent(e -> e.addCredits(amount)));
    }

    /** Un pulso de la población de la colonia; devuelve sus impuestos. */
    double live(Colony colony, ColonyEconomy.Catalog catalog) {
        double pop = colony.getPopulation();
        Map<NeedTier, double[]> met = new HashMap<>();
        for (ColonyEconomy.Need n : catalog.needs()) {
            double demand = PopulationRules.demand(pop, n.per1000());
            double taken = demand <= 0 ? 0 : stocks.takeUpTo(colony, n.code(), demand);
            double[] acc = met.computeIfAbsent(n.tier(), k -> new double[2]);
            acc[0] += demand;
            acc[1] += taken;
        }
        double basic = fraction(met.get(NeedTier.BASIC));
        double comfort = fraction(met.get(NeedTier.COMFORT));
        double luxury = fraction(met.get(NeedTier.LUXURY));
        colony.setNeedsMet(basic, comfort, luxury);
        double capacity = economy.status(colony, catalog).capacity();
        colony.setPopulation(PopulationRules.next(pop, capacity, basic));
        return PopulationRules.taxes(pop, luxury);
    }

    /** Parte cubierta (1 si no se pedía nada, 0 si no hay recursos de ese nivel con población). */
    private static double fraction(double[] acc) {
        if (acc == null || acc[0] <= 0) {
            return 1;
        }
        return Math.min(1, acc[1] / acc[0]);
    }
}