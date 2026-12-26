package com.microgames.fallenempire.admin;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.microgames.fallenempire.battle.entities.ShipClass;
import com.microgames.fallenempire.economy.catalog.Resource;
import com.microgames.fallenempire.economy.catalog.ResourceRepository;
import com.microgames.fallenempire.economy.catalog.ResourceScope;
import com.microgames.fallenempire.fleet.FleetShipClassRepository;
import com.microgames.fallenempire.fleet.ShipCosts;
import com.microgames.fallenempire.fleet.catalog.ShipCost;
import com.microgames.fallenempire.fleet.catalog.ShipCostRepository;
import com.microgames.fallenempire.fleet.rules.ShipCostDraft;
import com.microgames.fallenempire.game.rules.ImperialCalendar;

/**
 * Pestaña Flotas → Coste de naves (docs/plan-colonias.md 5.1): mercancías, créditos, tiempo y mantenimiento de cada
 * clase en el modo colonias, con el borrador según su valor y el precio de referencia de lo que pide.
 */
@Service
public class AdminShipCostService {

    /** Filas de mercancía en el formulario de cada clase. */
    public static final int INPUT_ROWS = 14;
    static final int MIN_SECONDS = 60;
    static final int MAX_SECONDS = 10_000_000;
    static final int MAX_CREDITS = 10_000_000;
    static final double MAX_UPKEEP = 100_000;
    static final int MAX_QUANTITY = 1_000_000;

    private final FleetShipClassRepository classes;
    private final ShipCostRepository costs;
    private final ShipCosts shipCosts;
    private final ResourceRepository resources;
    private final AdminEconomyService economy;

    public AdminShipCostService(FleetShipClassRepository classes, ShipCostRepository costs, ShipCosts shipCosts,
                                ResourceRepository resources, AdminEconomyService economy) {
        this.classes = classes;
        this.costs = costs;
        this.shipCosts = shipCosts;
        this.resources = resources;
        this.economy = economy;
    }

    public record Option(String value, String label) {
    }

    public record Input(String code, String name, int quantity) {
    }

    public record Row(String code, String name, String value, boolean civil, boolean coloniesOnly, int cargo,
                      int buildSeconds, String buildTime, int credits, String upkeep, List<Input> inputs,
                      String goodsPrice, String draft, boolean stored, boolean offered) {
    }

    public record Page(List<Row> rows, List<Option> goods, int inputRows) {
    }

    @Transactional(readOnly = true)
    public Page page() {
        Map<String, String> names = new LinkedHashMap<>();
        List<Option> goods = new ArrayList<>();
        resources.findAll().stream().filter(r -> r.getScope() == ResourceScope.GOOD)
                .sorted(Comparator.comparing(Resource::getCode)).forEach(r -> {
                    names.put(r.getCode(), r.getName());
                    goods.add(new Option(r.getCode(), r.getCode() + " · " + r.getName()));
                });
        Map<String, Double> prices = economy.prices();
        List<Row> rows = new ArrayList<>();
        for (ShipClass c : classes.findAllByOrderById()) {
            ShipCosts.Cost cost = shipCosts.of(c);
            List<Input> inputs = cost.inputs().entrySet().stream()
                    .map(e -> new Input(e.getKey(), names.getOrDefault(e.getKey(), e.getKey()), e.getValue())).toList();
            double goodsPrice = cost.inputs().entrySet().stream()
                    .mapToDouble(e -> prices.getOrDefault(e.getKey(), 0.0) * e.getValue()).sum();
            ShipCostDraft.Draft d = ShipCosts.draft(c);
            String draft = ImperialCalendar.duration(d.buildSeconds()) + " · " + d.credits() + " cr · "
                    + number(d.upkeep()) + " cr/turno · "
                    + "" + d.inputs().values().stream().mapToInt(Integer::intValue).sum()
                    + " mercancías";
            rows.add(new Row(c.getCode(), c.getName(), number(ShipCosts.value(c)), ShipCosts.civil(c),
                    c.isColoniesOnly(), c.getCargoCapacity(), cost.buildSeconds(),
                    ImperialCalendar.duration(cost.buildSeconds()), cost.credits(), number(cost.upkeep()), inputs,
                    number(goodsPrice), draft, cost.stored(), ShipCosts.offered(c)));
        }
        return new Page(rows, goods, INPUT_ROWS);
    }

    /** Guarda el coste de una clase. Campos: buildSeconds, credits, upkeep, in_i y qty_i. Devuelve los errores. */
    @Transactional
    public List<String> save(String classCode, Map<String, String> form) {
        Optional<ShipClass> c = classes.findByCode(classCode);
        if (c.isEmpty()) {
            return List.of("La clase " + classCode + " no existe.");
        }
        List<String> errors = new ArrayList<>();
        int seconds = (int) number(form, "buildSeconds", "Tiempo (s)", MIN_SECONDS, MAX_SECONDS, true, errors);
        int credits = (int) number(form, "credits", "Créditos", 0, MAX_CREDITS, true, errors);
        double upkeep = number(form, "upkeep", "Mantenimiento por turno", 0, MAX_UPKEEP, false, errors);
        Map<String, Integer> inputs = new LinkedHashMap<>();
        for (int i = 0; i < INPUT_ROWS; i++) {
            String code = form.getOrDefault("in_" + i, "").trim();
            String qty = form.getOrDefault("qty_" + i, "").trim();
            if (code.isEmpty() && qty.isEmpty()) {
                continue;
            }
            Optional<Resource> r = resources.findByCode(code);
            if (r.isEmpty() || r.get().getScope() != ResourceScope.GOOD) {
                errors.add("Fila " + (i + 1) + ": elige una mercancía.");
                continue;
            }
            if (inputs.containsKey(code)) {
                errors.add("Fila " + (i + 1) + ": " + r.get().getName() + " ya está en otra fila.");
                continue;
            }
            Integer n = parseInt(qty);
            if (n == null || n < 1 || n > MAX_QUANTITY) {
                errors.add("Fila " + (i + 1) + ": la cantidad, un número entero de 1 a " + MAX_QUANTITY + ".");
                continue;
            }
            inputs.put(code, n);
        }
        if (!errors.isEmpty()) {
            return errors;
        }
        ShipCost cost = costs.findByClassCode(classCode)
                .orElseGet(() -> new ShipCost(classCode, seconds, credits, upkeep, ""));
        cost.setBuildSeconds(seconds);
        cost.setCredits(credits);
        cost.setUpkeep(upkeep);
        cost.setInputs(ShipCosts.format(inputs));
        costs.save(cost);
        return List.of();
    }

    /** Vuelve al borrador según el valor actual de la clase. */
    @Transactional
    public List<String> resetToDraft(String classCode) {
        Optional<ShipClass> c = classes.findByCode(classCode);
        if (c.isEmpty()) {
            return List.of("La clase " + classCode + " no existe.");
        }
        ShipCostDraft.Draft d = ShipCosts.draft(c.get());
        ShipCost cost = costs.findByClassCode(classCode)
                .orElseGet(() -> new ShipCost(classCode, d.buildSeconds(), d.credits(), d.upkeep(), ""));
        cost.setBuildSeconds(d.buildSeconds());
        cost.setCredits(d.credits());
        cost.setUpkeep(d.upkeep());
        cost.setInputs(ShipCosts.format(d.inputs()));
        costs.save(cost);
        return List.of();
    }

    private static double number(Map<String, String> form, String field, String label, double min, double max,
                                 boolean integer, List<String> errors) {
        String raw = form.getOrDefault(field, "").trim().replace(',', '.');
        try {
            double v = Double.parseDouble(raw);
            if (v < min || v > max || (integer && v != Math.rint(v)) || Double.isNaN(v)) {
                throw new NumberFormatException();
            }
            return v;
        } catch (NumberFormatException e) {
            errors.add(label + ": un número" + (integer ? " entero" : "") + " de " + number(min) + " a "
                    + number(max) + ".");
            return 0;
        }
    }

    private static Integer parseInt(String s) {
        try {
            return Integer.parseInt(s);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    static String number(double v) {
        if (v == Math.rint(v)) {
            return String.valueOf((long) v);
        }
        return String.format(Locale.ROOT, "%.2f", v).replaceAll("0+$", "").replaceAll("\\.$", "");
    }
}