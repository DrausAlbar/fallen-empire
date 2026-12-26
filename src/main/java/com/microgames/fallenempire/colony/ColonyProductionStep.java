package com.microgames.fallenempire.colony;

import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Component;

import com.microgames.fallenempire.colony.rules.EnergyBalance;
import com.microgames.fallenempire.colony.rules.ProductionRules;
import com.microgames.fallenempire.colony.rules.Shares;
import com.microgames.fallenempire.game.engine.PulseContext;
import com.microgames.fallenempire.game.engine.PulseStage;
import com.microgames.fallenempire.game.engine.PulseStep;

/**
 * Etapa de producción del pulso (docs/plan-colonias.md 4.5): en cada colonia, por orden de id, sus edificios extraen
 * de la fuente de su distrito o avanzan los lotes de sus recetas ({@link ProductionRules}). Lo que rinde cada uno
 * lo calcula {@link ColonyOutput}; aquí se aplica al almacén ({@link ColonyStore}): solo se
 * fabrica lo que cabe, y la energía que sobra o falta pasa por la reserva. De lo que se queda parado avisa
 * {@link StopNotices}. Sin azar.
 */
@Component
public class ColonyProductionStep implements PulseStep {

    private final ColonyRepository colonies;
    private final ColonyStocks stocks;
    private final ColonyEconomy economy;
    private final ColonyOutput output;
    private final StopNotices notices;

    public ColonyProductionStep(ColonyRepository colonies, ColonyStocks stocks, ColonyEconomy economy,
                                ColonyOutput output, StopNotices notices) {
        this.notices = notices;
        this.colonies = colonies;
        this.stocks = stocks;
        this.economy = economy;
        this.output = output;
    }

    @Override
    public PulseStage stage() {
        return PulseStage.PRODUCTION;
    }

    @Override
    public String code() {
        return "colonias-produccion";
    }

    @Override
    public void run(PulseContext context) {
        ColonyEconomy.Catalog catalog = economy.catalog();
        Map<String, Double> extractionPerPulse = output.extractionRates();
        for (Colony colony : colonies.findByGameIdOrderById(context.game().getId())) {
            produce(context, colony, catalog, extractionPerPulse);
        }
    }

    private void produce(PulseContext context, Colony colony, ColonyEconomy.Catalog catalog,
                         Map<String, Double> extractionPerPulse) {
        ColonyStore store = stocks.open(colony, catalog);
        EnergyBalance energy = economy.status(colony, catalog).energy();
        List<ColonyOutput.Work> plan = output.plan(colony, catalog, extractionPerPulse);
        for (ColonyOutput.Work w : plan) {
            w.extracted().forEach(store::add);
            manufacture(store, w);
        }
        store.settleEnergy(energy);
        notices.production(context, colony, store, ColonyStops.of(plan, store), catalog);
    }

    private static void manufacture(ColonyStore store, ColonyOutput.Work w) {
        if (w.batches().isEmpty()) {
            return;
        }
        ColonyBuilding b = w.building();
        Map<String, Double> progress = Shares.parse(b.getProgress());
        for (ColonyOutput.Batch batch : w.batches()) {
            ColonyEconomy.Line line = batch.line();
            double p = batch.advance(progress.getOrDefault(line.code(), 0.0));
            double finished = Math.floor(p);
            double made = Math.min(finished,
                    Math.min(possibleBatches(store, line, w.reserves()), store.batchesThatFit(line)));
            if (made > 0) {
                finish(store, line, made, w.reserves());
            }
            progress.put(line.code(), made < finished ? 1 : p - made); // sin ingredientes o sin sitio espera un lote
        }
        b.setProgress(Shares.format(progress));
    }

    /** Saca esos lotes: gasta sus ingredientes y guarda el producto y los coproductos (de estos, lo que quepa). */
    private static void finish(ColonyStore store, ColonyEconomy.Line line, double batches, boolean reserves) {
        for (ColonyEconomy.Ingredient i : line.ingredients()) {
            if (i.stored()) {
                store.use(i.code(), i.quantity() * batches, reserves);
            }
        }
        if (line.storedOutput()) {
            store.add(line.productCode(), line.outputQuantity() * batches);
        }
        for (ColonyEconomy.Ingredient c : line.coproducts()) {
            if (c.stored()) {
                store.add(c.code(), c.quantity() * batches);
            }
        }
    }

    /** Lotes enteros para los que hay ingredientes en el almacén y, si puede gastarlas, en las reservas. */
    private static double possibleBatches(ColonyStore store, ColonyEconomy.Line line, boolean reserves) {
        return line.ingredients().stream().mapToDouble(i -> store.batchesWith(i, reserves)).min()
                .orElse(Double.MAX_VALUE);
    }
}