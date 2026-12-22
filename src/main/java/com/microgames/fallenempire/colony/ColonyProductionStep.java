package com.microgames.fallenempire.colony;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.stereotype.Component;

import com.microgames.fallenempire.colony.catalog.ConstructionType;
import com.microgames.fallenempire.colony.rules.ProductionRules;
import com.microgames.fallenempire.colony.rules.Shares;
import com.microgames.fallenempire.economy.catalog.ProductionBuilding;
import com.microgames.fallenempire.economy.catalog.ProductionBuildingRepository;
import com.microgames.fallenempire.game.engine.PulseContext;
import com.microgames.fallenempire.game.engine.PulseStage;
import com.microgames.fallenempire.game.engine.PulseStep;
import com.microgames.fallenempire.map.DistrictSource;
import com.microgames.fallenempire.map.DistrictSourceRepository;
import com.microgames.fallenempire.map.PlanetDistrict;

/**
 * Etapa de producción del pulso (docs/plan-colonias.md 4.5): en cada colonia, por orden de id, sus edificios extraen
 * de la fuente de su distrito o avanzan los lotes de sus recetas ({@link ProductionRules}). Sin azar.
 */
@Component
public class ColonyProductionStep implements PulseStep {

    private final ColonyRepository colonies;
    private final ColonyBuildingRepository buildings;
    private final ColonySites sites;
    private final DistrictSourceRepository sources;
    private final ProductionBuildingRepository productionBuildings;
    private final ColonyStocks stocks;
    private final ColonyEconomy economy;

    public ColonyProductionStep(ColonyRepository colonies, ColonyBuildingRepository buildings, ColonySites sites,
                                DistrictSourceRepository sources, ProductionBuildingRepository productionBuildings,
                                ColonyStocks stocks, ColonyEconomy economy) {
        this.colonies = colonies;
        this.buildings = buildings;
        this.sites = sites;
        this.sources = sources;
        this.productionBuildings = productionBuildings;
        this.stocks = stocks;
        this.economy = economy;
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
        Map<String, Double> extractionPerPulse = new java.util.HashMap<>();
        productionBuildings.findAll().forEach(b -> extractionPerPulse.put(b.getCode(), b.getExtractionPerPulse()));
        for (Colony colony : colonies.findByGameIdOrderById(context.game().getId())) {
            produce(colony, catalog, extractionPerPulse);
        }
    }

    void produce(Colony colony, ColonyEconomy.Catalog catalog, Map<String, Double> extractionPerPulse) {
        ColonyEconomy.Status status = economy.status(colony, catalog);
        for (ColonyBuilding b : buildings.findByColonyIdOrderById(colony.getId())) {
            ConstructionType t = catalog.types().get(b.getTypeCode());
            if (t == null || t.getProductionBuilding() == null || t.getProductionBuilding().isEmpty()) {
                continue;
            }
            double coverage = t.getEnergy() > 0 ? 1 : status.energy().coverage();
            double rate = ProductionRules.rate(b.getLevel(), status.staffing(), status.stability(), coverage);
            if (rate <= 0) {
                continue;
            }
            if (t.isExtraction()) {
                extract(colony, b, rate, extractionPerPulse.getOrDefault(t.getProductionBuilding(),
                        ProductionBuilding.DEFAULT_EXTRACTION_PER_PULSE));
            } else {
                manufacture(colony, b, catalog.lines(t.getProductionBuilding()), rate);
            }
        }
    }

    private void extract(Colony colony, ColonyBuilding b, double rate, double perPulse) {
        Optional<PlanetDistrict> district = sites.districts(colony).stream()
                .filter(d -> d.getPosition() == b.getPosition()).findFirst();
        Optional<DistrictSource> source = district.flatMap(d -> sources.findByDistrictIdOrderById(d.getId()).stream()
                .findFirst());
        source.ifPresent(s -> stocks.add(colony, s.getResourceCode(),
                ProductionRules.extraction(perPulse, s.getYieldPercent(), rate)));
    }

    private void manufacture(Colony colony, ColonyBuilding b, List<ColonyEconomy.Line> lines, double rate) {
        if (lines.isEmpty()) {
            return;
        }
        Map<String, Double> fractions = Shares.fractions(b.getAllocation(),
                lines.stream().map(ColonyEconomy.Line::code).toList());
        Map<String, Double> progress = Shares.parse(b.getProgress());
        for (ColonyEconomy.Line line : lines) {
            double p = ProductionRules.advance(progress.getOrDefault(line.code(), 0.0), rate,
                    fractions.getOrDefault(line.code(), 0.0), line.pulsesPerBatch());
            while (p >= 1) {
                if (!hasIngredients(colony, line)) {
                    p = 1;
                    break;
                }
                for (ColonyEconomy.Ingredient i : line.ingredients()) {
                    if (i.stored()) {
                        stocks.takeUpTo(colony, i.code(), i.quantity());
                    }
                }
                if (line.storedOutput()) {
                    stocks.add(colony, line.productCode(), line.outputQuantity());
                }
                p -= 1;
            }
            progress.put(line.code(), p);
        }
        b.setProgress(Shares.format(progress));
    }

    private boolean hasIngredients(Colony colony, ColonyEconomy.Line line) {
        for (ColonyEconomy.Ingredient i : line.ingredients()) {
            if (i.stored() && stocks.amount(colony, i.code()) + 1e-9 < i.quantity()) {
                return false;
            }
        }
        return true;
    }
}