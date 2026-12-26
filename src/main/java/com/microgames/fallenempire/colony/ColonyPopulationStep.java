package com.microgames.fallenempire.colony;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import com.microgames.fallenempire.colony.rules.PopulationRules;
import com.microgames.fallenempire.colony.rules.StabilityRules;
import com.microgames.fallenempire.economy.catalog.NeedTier;
import com.microgames.fallenempire.game.engine.EmpireLog;
import com.microgames.fallenempire.game.engine.LogKind;
import com.microgames.fallenempire.game.engine.PulseContext;
import com.microgames.fallenempire.game.engine.PulseStage;
import com.microgames.fallenempire.game.engine.PulseStep;

/**
 * Etapa de población del pulso (docs/plan-colonias.md 4.4, P5f): cada colonia consume sus necesidades del almacén,
 * mueve con ellas su estabilidad ({@link StabilityRules}), crece o baja, y paga impuestos al imperio según el lujo
 * ({@link PopulationRules}). Los créditos de
 * sus edificios (el centro de gobierno local), menos el mantenimiento de todos ellos, van aparte, sin repartirse con los
 * tratados. Sin azar.
 */
@Component
public class ColonyPopulationStep implements PulseStep {

    private final List<TaxShares> shares;
    private final ColonyRepository colonies;
    private static final double EPSILON = 1e-6;

    private final EmpireRepository empires;
    private final ColonyStocks stocks;
    private final ColonyEconomy economy;
    private final EmpireLog log;
    private final StopNotices notices;

    public ColonyPopulationStep(ColonyRepository colonies, EmpireRepository empires, ColonyStocks stocks,
                                ColonyEconomy economy, EmpireLog log, StopNotices notices) {
        this(colonies, empires, stocks, economy, log, notices, List.of());
    }

    @Autowired
    public ColonyPopulationStep(ColonyRepository colonies, EmpireRepository empires, ColonyStocks stocks,
                                ColonyEconomy economy, EmpireLog log, StopNotices notices,
                                List<TaxShares> shares) {
        this.notices = notices;
        this.log = log;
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
        Map<Long, Double> income = new TreeMap<>();
        for (Colony colony : colonies.findByGameIdOrderById(context.game().getId())) {
            List<String> missing = new ArrayList<>();
            double t = live(colony, catalog, missing);
            if (!missing.isEmpty()) {
                notices.needs(context, colony, stocks.open(colony, catalog), missing);
            }
            taxes.merge(colony.getOwner().getId(), t, Double::sum);
            ColonyEconomy.Status s = economy.status(colony, catalog);
            income.merge(colony.getOwner().getId(), s.credits() - s.upkeep(), Double::sum);
        }
        shares.forEach(s -> s.share(context, taxes));
        taxes.forEach((playerId, amount) -> income.merge(playerId, amount, Double::sum));
        income.forEach((playerId, amount) -> empires.findByPlayerId(playerId)
                .ifPresent(e -> settle(context, e, amount)));
    }

    /** Suma (o resta) el saldo del pulso y avisa si el imperio entra en números rojos. */
    private void settle(PulseContext context, Empire e, double amount) {
        boolean wasSolvent = e.getCredits() >= 0;
        e.addCredits(amount);
        if (wasSolvent && e.getCredits() < 0) {
            log.add(context.game(), e.getPlayer(), context.atGameSeconds(), LogKind.ALERT, "Créditos en negativo",
                    "El mantenimiento de los edificios supera lo que ingresas: no podrás encargar obras ni naves hasta "
                            + "volver a tener créditos.");
        }
    }

    /** Un pulso de la población de la colonia; devuelve sus impuestos y apunta en {@code missing} lo básico que falta. */
    private double live(Colony colony, ColonyEconomy.Catalog catalog, List<String> missing) {
        double pop = colony.getPopulation();
        Map<NeedTier, double[]> met = new HashMap<>();
        for (ColonyEconomy.Need n : catalog.needs()) {
            double demand = n.demand(pop);
            double taken = demand <= 0 ? 0 : stocks.takeForPeople(colony, n.code(), demand);
            double[] acc = met.computeIfAbsent(n.tier(), k -> new double[2]);
            acc[0] += demand;
            acc[1] += taken;
            if (n.tier() == NeedTier.BASIC && taken + EPSILON < demand) {
                missing.add(n.code());
            }
        }
        double basic = fraction(met.get(NeedTier.BASIC));
        double comfort = fraction(met.get(NeedTier.COMFORT));
        double luxury = fraction(met.get(NeedTier.LUXURY));
        colony.setNeedsMet(basic, comfort, luxury);
        double capacity = economy.status(colony, catalog).capacity();
        double stability = StabilityRules.next(colony.getStability(), basic, comfort, luxury);
        colony.setStability(stability);
        colony.setPopulation(PopulationRules.next(pop, capacity, basic, stability));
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