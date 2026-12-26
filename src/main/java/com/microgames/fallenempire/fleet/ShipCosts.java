package com.microgames.fallenempire.fleet;

import com.microgames.fallenempire.fleet.rules.ColonizationRules;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

import org.springframework.stereotype.Component;

import com.microgames.fallenempire.battle.entities.ShipClass;
import com.microgames.fallenempire.colony.rules.Shares;
import com.microgames.fallenempire.fleet.catalog.ShipCost;
import com.microgames.fallenempire.fleet.catalog.ShipCostRepository;
import com.microgames.fallenempire.fleet.rules.ShipCostDraft;
import com.microgames.fallenempire.fleet.rules.ShipRecipes;
import com.microgames.fallenempire.fleet.rules.ShipyardRules;

/**
 * Coste estratégico de cada clase de nave (docs/plan-colonias.md 5.1): el guardado en {@link ShipCost} o, si la clase
 * aún no tiene, el borrador según su valor ({@link ShipCostDraft}).
 */
@Component
public class ShipCosts {

    /** Valor por punto de firma si la clase aún no tiene valor guardado (el de ShipValue con velocidad de referencia). */
    static final double VALUE_PER_SIGNATURE = 1.15;

    private final ShipCostRepository costs;
    private final FleetShipClassRepository classes;

    public ShipCosts(ShipCostRepository costs, FleetShipClassRepository classes) {
        this.costs = costs;
        this.classes = classes;
    }

    /** Coste de una nave de la clase; {@code stored} dice si está guardado o es el borrador. */
    public record Cost(String classCode, int buildSeconds, int credits, double upkeep, Map<String, Integer> inputs,
                       boolean stored) {
    }

    public Cost of(ShipClass c) {
        Optional<ShipCost> saved = costs.findByClassCode(c.getCode());
        if (saved.isPresent()) {
            ShipCost s = saved.get();
            return new Cost(c.getCode(), s.getBuildSeconds(), s.getCredits(), s.getUpkeep(), inputs(s.getInputs()),
                    true);
        }
        ShipCostDraft.Draft d = draft(c);
        return new Cost(c.getCode(), d.buildSeconds(), d.credits(), d.upkeep(), d.inputs(), false);
    }

    public Optional<Cost> of(String classCode) {
        return classes.findByCode(classCode).map(this::of);
    }

    /** Borrador de la clase: su receta propia ({@link ShipRecipes}) o, si no tiene, según su valor (civil si es de carga). */
    public static ShipCostDraft.Draft draft(ShipClass c) {
        return ShipRecipes.of(c.getCode()).orElseGet(() -> ShipCostDraft.of(value(c), civil(c)));
    }

    /** Si se construye en astilleros: las clases estáticas (velocidad 0, las de las defensas) no. */
    public static boolean buildable(ShipClass c) {
        return c.getSpeed() > 0;
    }

    /** Si se puede encargar ahora: se construye en astilleros y está entre las que ofrecen. */
    public static boolean offered(ShipClass c) {
        return buildable(c) && ShipyardRules.offered(c.getCode());
    }

    public static boolean civil(ShipClass c) {
        return c.getCargoCapacity() > 0 || ColonizationRules.COLONY_SHIP.equals(c.getCode());
    }

    public static double value(ShipClass c) {
        return c.getValue() > 0 ? c.getValue() : c.getSignature() * VALUE_PER_SIGNATURE;
    }

    /** Guarda el borrador de las clases que aún no tienen coste. Devuelve cuántas. */
    public int ensureAll() {
        int n = 0;
        for (ShipClass c : classes.findAllByOrderById()) {
            if (costs.findByClassCode(c.getCode()).isEmpty()) {
                ShipCostDraft.Draft d = draft(c);
                costs.save(new ShipCost(c.getCode(), d.buildSeconds(), d.credits(), d.upkeep(), format(d.inputs())));
                n++;
            }
        }
        return n;
    }

    /**
     * Subida de créditos × 10 (24-12-2026) en los costes ya guardados: solo los créditos o el mantenimiento que siguen
     * siendo los del borrador anterior de su clase. Devuelve cuántas clases cambia.
     */
    public int ensureCreditScale() {
        int n = 0;
        for (ShipClass c : classes.findAllByOrderById()) {
            ShipCost saved = costs.findByClassCode(c.getCode()).orElse(null);
            if (saved != null && scaleCredits(saved, c)) {
                costs.save(saved);
                n++;
            }
        }
        return n;
    }

    private static boolean scaleCredits(ShipCost saved, ShipClass c) {
        ShipCostDraft.Draft d = draft(c);
        boolean credits = saved.getCredits() == ShipCostDraft.oldCredits(value(c)) && saved.getCredits() != d.credits();
        boolean upkeep = saved.getUpkeep() == ShipCostDraft.oldUpkeep(value(c)) && saved.getUpkeep() != d.upkeep();
        if (credits) {
            saved.setCredits(d.credits());
        }
        if (upkeep) {
            saved.setUpkeep(d.upkeep());
        }
        return credits || upkeep;
    }

    public static Map<String, Integer> inputs(String text) {
        Map<String, Integer> out = new LinkedHashMap<>();
        Shares.parse(text).forEach((code, v) -> {
            if (v >= 1) {
                out.put(code, (int) Math.round(v));
            }
        });
        return out;
    }

    public static String format(Map<String, Integer> inputs) {
        Map<String, Double> m = new LinkedHashMap<>();
        inputs.forEach((k, v) -> m.put(k, v.doubleValue()));
        return Shares.format(m);
    }
}