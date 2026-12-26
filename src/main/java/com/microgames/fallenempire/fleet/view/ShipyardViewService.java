package com.microgames.fallenempire.fleet.view;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.microgames.fallenempire.battle.entities.ShipClass;
import com.microgames.fallenempire.colony.Colony;
import com.microgames.fallenempire.colony.ColonyRepository;
import com.microgames.fallenempire.colony.ColonyStocks;
import com.microgames.fallenempire.colony.ColonyStore;
import com.microgames.fallenempire.colony.StorageLoss;
import com.microgames.fallenempire.colony.EmpireRepository;
import com.microgames.fallenempire.economy.catalog.Resource;
import com.microgames.fallenempire.economy.catalog.ResourceRepository;
import com.microgames.fallenempire.fleet.FleetShipClassRepository;
import com.microgames.fallenempire.fleet.ShipCosts;
import com.microgames.fallenempire.fleet.ShipOrder;
import com.microgames.fallenempire.fleet.ShipOrderRepository;
import com.microgames.fallenempire.fleet.ShipyardOrders;
import com.microgames.fallenempire.fleet.rules.ShipyardRules;
import com.microgames.fallenempire.game.rules.ImperialCalendar;

/** Astillero de la pantalla de colonia (paso 5.2): clases que se pueden encargar, con su coste, y la cola. */
@Service
public class ShipyardViewService {

    private final ColonyRepository colonies;
    private final ShipyardOrders shipyards;
    private final ShipCosts costs;
    private final FleetShipClassRepository classes;
    private final ShipOrderRepository orders;
    private final ColonyStocks stocks;
    private final ResourceRepository resources;
    private final EmpireRepository empires;

    public ShipyardViewService(ColonyRepository colonies, ShipyardOrders shipyards, ShipCosts costs,
                               FleetShipClassRepository classes, ShipOrderRepository orders, ColonyStocks stocks,
                               ResourceRepository resources, EmpireRepository empires) {
        this.colonies = colonies;
        this.shipyards = shipyards;
        this.costs = costs;
        this.classes = classes;
        this.orders = orders;
        this.stocks = stocks;
        this.resources = resources;
        this.empires = empires;
    }

    public record Need(String name, int need, long have, boolean enough) {
    }

    public record ClassOption(String code, String name, String time, int credits, String upkeep, List<Need> inputs,
                              boolean affordable) {
    }

    public record OrderRow(long id, String name, int remaining, boolean running, String next, long refundCredits,
                           String loss) {
    }

    public record ShipyardView(int level, List<ClassOption> classes, List<OrderRow> queue, int queueMax,
                               int maxQuantity) {
    }

    /** El astillero de una colonia del usuario (vacío si no es suya). Nivel 0 = aún no tiene astillero. */
    @Transactional(readOnly = true)
    public Optional<ShipyardView> of(long gameId, long userId, long colonyId) {
        Optional<Colony> colony = colonies.findById(colonyId)
                .filter(c -> c.getGame().getId().equals(gameId) && c.getOwner().getUserId().equals(userId));
        if (colony.isEmpty()) {
            return Optional.empty();
        }
        Colony c = colony.get();
        int level = shipyards.level(c);
        long credits = empires.findByPlayerId(c.getOwner().getId()).map(e -> e.getCredits()).orElse(0L);
        List<ClassOption> options = new ArrayList<>();
        if (level > 0) {
            for (ShipClass sc : classes.findAllByOrderById()) {
                if (!ShipCosts.offered(sc)) {
                    continue;
                }
                ShipCosts.Cost cost = costs.of(sc);
                List<Need> needs = new ArrayList<>();
                for (Map.Entry<String, Integer> e : cost.inputs().entrySet()) {
                    long have = (long) Math.floor(stocks.amount(c, e.getKey()));
                    String name = resources.findByCode(e.getKey()).map(Resource::getName).orElse(e.getKey());
                    needs.add(new Need(name, e.getValue(), have, have >= e.getValue()));
                }
                boolean affordable = credits >= cost.credits() && needs.stream().allMatch(Need::enough);
                options.add(new ClassOption(sc.getCode(), sc.getName(),
                        ImperialCalendar.duration(ShipyardRules.seconds(cost.buildSeconds(), level)), cost.credits(),
                        number(cost.upkeep()), needs, affordable));
            }
        }
        long now = c.getGame().currentGameSeconds(Instant.now());
        ColonyStore store = stocks.open(c);
        Map<String, String> names = new HashMap<>();
        resources.findAll().forEach(r -> names.put(r.getCode(), r.getName()));
        List<OrderRow> queue = orders.findByColonyIdOrderById(c.getId()).stream().map(o -> row(o, now, store, names)).toList();
        return Optional.of(new ShipyardView(level, options, queue, ShipyardRules.MAX_QUEUE,
                ShipyardRules.MAX_QUANTITY));
    }

    private OrderRow row(ShipOrder o, long now, ColonyStore store, Map<String, String> names) {
        Map<String, Double> refund = new LinkedHashMap<>();
        ShipyardRules.times(ShipCosts.inputs(o.getUnitInputs()), o.getRemaining())
                .forEach((code, q) -> refund.put(code, q.doubleValue()));
        String name = classes.findByCode(o.getClassCode()).map(ShipClass::getName).orElse(o.getClassCode());
        String next = o.running() ? ImperialCalendar.duration(Math.max(0, o.getEndsAtGameSeconds() - now)) : "";
        return new OrderRow(o.getId(), name, o.getRemaining(), o.running(), next,
                o.getUnitCredits() * o.getRemaining(), StorageLoss.text(store.lost(refund), names));
    }

    static String number(double v) {
        return v == Math.rint(v) ? String.valueOf((long) v)
                : String.format(java.util.Locale.ROOT, "%.2f", v).replaceAll("0+$", "").replaceAll("\\.$", "");
    }
}