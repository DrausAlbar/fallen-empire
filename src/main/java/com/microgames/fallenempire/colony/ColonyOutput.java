package com.microgames.fallenempire.colony;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Component;

import com.microgames.fallenempire.colony.catalog.ConstructionType;
import com.microgames.fallenempire.colony.catalog.ModifierEffect;
import com.microgames.fallenempire.colony.rules.ProductionRules;
import com.microgames.fallenempire.colony.rules.Shares;
import com.microgames.fallenempire.colony.rules.SpecializationRules;
import com.microgames.fallenempire.economy.catalog.ProductionBuilding;
import com.microgames.fallenempire.economy.catalog.ProductionBuildingRepository;

/**
 * Lo que rinde cada edificio de una colonia en un pulso, antes de gastar el almacén: lo que extrae y a qué ritmo avanza
 * cada receta. Es la cuenta común de la etapa de producción ({@link ColonyProductionStep}, que la aplica) y del balance
 * que enseña la página de la colonia ({@link ColonyFlows}). Sin azar.
 */
@Component
public class ColonyOutput {

    private final ColonyBuildingRepository buildings;
    private final ColonySites sites;
    private final ProductionBuildingRepository productionBuildings;
    private final ColonyEconomy economy;
    private final ColonyCrews crews;

    public ColonyOutput(ColonyBuildingRepository buildings, ColonySites sites,
                        ProductionBuildingRepository productionBuildings, ColonyEconomy economy, ColonyCrews crews) {
        this.crews = crews;
        this.buildings = buildings;
        this.sites = sites;
        this.productionBuildings = productionBuildings;
        this.economy = economy;
    }

    /** Una receta en marcha: su ritmo y la parte de los trabajadores del edificio que está en ella. */
    public record Batch(ColonyEconomy.Line line, double rate, double fraction) {

        /** Avance del lote tras el pulso. */
        double advance(double progress) {
            return ProductionRules.advance(progress, rate, fraction, line.pulsesPerBatch());
        }

        /** Lotes por pulso, de media, si no falta nada. */
        double lotsPerPulse() {
            return advance(0);
        }
    }

    /** Lo de un edificio: lo que extrae (recurso → cantidad), sus recetas y si puede gastar las reservas de
     * infraestructura ({@link ConstructionType#isUsesReserves}). */
    public record Work(ColonyBuilding building, Map<String, Double> extracted, List<Batch> batches, boolean reserves) {
    }

    /** Lo que saca por nivel y pulso cada edificio de extracción, con riqueza 100 %. */
    public Map<String, Double> extractionRates() {
        Map<String, Double> out = new HashMap<>();
        productionBuildings.findAll().forEach(b -> out.put(b.getCode(), b.getExtractionPerPulse()));
        return out;
    }

    /** Lo de cada edificio que rinde algo, por orden de id. */
    public List<Work> plan(Colony colony, ColonyEconomy.Catalog catalog, Map<String, Double> extractionRates) {
        ColonyEconomy.Status status = economy.status(colony, catalog);
        Map<Integer, List<String>> zones = economy.zonesByPosition(colony);
        Map<Long, Map<String, Integer>> byRecipe = crews.of(colony, catalog, status.workforce());
        List<ColonyBuilding> built = buildings.findByColonyIdOrderById(colony.getId());
        DistrictBonuses bonuses = DistrictBonuses.of(built, catalog.types());
        List<Work> out = new ArrayList<>();
        for (ColonyBuilding b : built) {
            ConstructionType t = catalog.types().get(b.getTypeCode());
            if (t == null || t.getProductionBuilding() == null || t.getProductionBuilding().isEmpty()) {
                continue;
            }
            double coverage = t.getEnergy() > 0 ? 1 : status.energy().coverage();
            double rate = ProductionRules.rate(b.getLevel(), status.workforce().staffing(b.getId()),
                    status.productionFactor(), coverage)
                    * catalog.modifiers().factor(t.getCode(), ModifierEffect.PRODUCTION,
                            zones.getOrDefault(b.getPosition(), List.of()))
                    * ProductionRules.districtFactor(bonuses.at(b.getPosition()).percent(t, ModifierEffect.PRODUCTION));
            if (rate <= 0) {
                continue;
            }
            out.add(t.isExtraction()
                    ? new Work(b, extracted(colony, b, t, rate, extractionRates.getOrDefault(t.getProductionBuilding(),
                            ProductionBuilding.DEFAULT_EXTRACTION_PER_PULSE)), List.of(), t.isUsesReserves())
                    : new Work(b, Map.of(), batches(b, catalog.lines(t.getProductionBuilding()), rate,
                            byRecipe.get(b.getId())), t.isUsesReserves()));
        }
        return out;
    }

    /**
     * Lo que saca el edificio (el yacimiento de su ranura o su recurso del entorno) y, si la construcción tiene coproducto
     * de extracción, esa fracción de lo extraído; no si el coproducto es lo mismo que lo extraído.
     */
    private Map<String, Double> extracted(Colony colony, ColonyBuilding b, ConstructionType t, double rate,
                                          double perPulse) {
        Map<String, Double> out = new LinkedHashMap<>();
        sites.extraction(colony, b, t).ifPresent(e -> {
            double amount = ProductionRules.extraction(perPulse, e.yieldPercent(), rate);
            out.put(e.resourceCode(), amount);
            String coproduct = t.getExtractionCoproduct();
            if (!coproduct.isEmpty() && !coproduct.equals(e.resourceCode())
                    && t.getExtractionCoproductRatio() > 0) {
                out.put(coproduct, amount * t.getExtractionCoproductRatio());
            }
        });
        return out;
    }

    /** {@code groups}: los trabajadores de cada receta; nulo si el edificio no los necesita (a partes iguales). */
    private static List<Batch> batches(ColonyBuilding b, List<ColonyEconomy.Line> lines, double rate,
                                       Map<String, Integer> groups) {
        Map<String, Double> fractions = groups == null
                ? Shares.fractions(b.getAllocation(), lines.stream().map(ColonyEconomy.Line::code).toList())
                : fractions(groups);
        return lines.stream().map(l -> new Batch(l,
                rate * l.lotsPerPulse() * SpecializationRules.factor(b.getSpecialization(), l.code(), b.getLevel()),
                fractions.getOrDefault(l.code(), 0.0))).toList();
    }

    private static Map<String, Double> fractions(Map<String, Integer> groups) {
        double total = Math.max(1, groups.values().stream().mapToInt(Integer::intValue).sum());
        Map<String, Double> out = new HashMap<>();
        groups.forEach((code, n) -> out.put(code, n / total));
        return out;
    }
}
