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

    /** Borrador de la clase según su valor; civil si es de carga. */
    public static ShipCostDraft.Draft draft(ShipClass c) {
        return ShipCostDraft.of(value(c), civil(c));
    }

    /** Si se construye en astilleros: las clases estáticas (velocidad 0, las de las defensas) no. */
    public static boolean buildable(ShipClass c) {
        return c.getSpeed() > 0;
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