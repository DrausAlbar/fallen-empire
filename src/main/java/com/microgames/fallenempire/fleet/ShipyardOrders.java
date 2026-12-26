package com.microgames.fallenempire.fleet;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.stereotype.Component;

import com.microgames.fallenempire.battle.entities.ShipClass;
import com.microgames.fallenempire.colony.Colony;
import com.microgames.fallenempire.colony.ColonyBuilding;
import com.microgames.fallenempire.colony.ColonyBuildingRepository;
import com.microgames.fallenempire.colony.ColonyStocks;
import com.microgames.fallenempire.colony.ColonyStore;
import com.microgames.fallenempire.colony.Empire;
import com.microgames.fallenempire.colony.EmpireRepository;
import com.microgames.fallenempire.colony.catalog.ConstructionKind;
import com.microgames.fallenempire.colony.catalog.ConstructionTypeRepository;
import com.microgames.fallenempire.economy.catalog.Resource;
import com.microgames.fallenempire.economy.catalog.ResourceRepository;
import com.microgames.fallenempire.fleet.rules.ShipyardRules;
import com.microgames.fallenempire.game.engine.EmpireLog;
import com.microgames.fallenempire.game.engine.GameEventQueue;
import com.microgames.fallenempire.game.engine.LogKind;
import com.microgames.fallenempire.game.entities.Game;
import com.microgames.fallenempire.game.entities.GamePlayer;

/**
 * Astilleros de las colonias (docs/plan-colonias.md 5.2), con la partida ya bloqueada por quien llama: encargar naves
 * (se paga todo al encargar: créditos del imperio y mercancías del almacén de la colonia), cancelar (se devuelve lo que
 * falte), y terminar cada nave (evento {@link #SHIP_EVENT}), que se entrega a la flota de la colonia en su sistema.
 */
@Component
public class ShipyardOrders {

    /** Tipo del evento de fin de una nave; su refId es el pedido. */
    public static final String SHIP_EVENT = "SHIP_BUILT";
    /** Prefijo del nombre de la flota donde aparecen las naves nuevas. */
    public static final String FLEET_PREFIX = "Flota de ";

    private final ShipOrderRepository orders;
    private final ShipCosts costs;
    private final FleetShipClassRepository classes;
    private final ColonyBuildingRepository buildings;
    private final ConstructionTypeRepository types;
    private final ColonyStocks stocks;
    private final EmpireRepository empires;
    private final FleetOrders fleets;
    private final GameEventQueue events;
    private final EmpireLog log;
    private final ResourceRepository resources;

    public ShipyardOrders(ShipOrderRepository orders, ShipCosts costs, FleetShipClassRepository classes,
                          ColonyBuildingRepository buildings, ConstructionTypeRepository types, ColonyStocks stocks,
                          EmpireRepository empires, FleetOrders fleets, GameEventQueue events, EmpireLog log,
                          ResourceRepository resources) {
        this.resources = resources;
        this.orders = orders;
        this.costs = costs;
        this.classes = classes;
        this.buildings = buildings;
        this.types = types;
        this.stocks = stocks;
        this.empires = empires;
        this.fleets = fleets;
        this.events = events;
        this.log = log;
    }

    /** Nivel del mejor astillero de la colonia (0 = no tiene). */
    public int level(Colony colony) {
        int best = 0;
        for (ColonyBuilding b : buildings.findByColonyIdOrderById(colony.getId())) {
            boolean shipyard = types.findByCode(b.getTypeCode())
                    .map(t -> t.getKind() == ConstructionKind.SHIPYARD).orElse(false);
            if (shipyard) {
                best = Math.max(best, b.getLevel());
            }
        }
        return best;
    }

    /** Encarga naves. Devuelve los errores (vacío = encargadas). */
    public List<String> order(Game game, GamePlayer player, Colony colony, String classCode, int quantity, long now) {
        if (!colony.getOwner().getId().equals(player.getId())) {
            return List.of("No es tu colonia.");
        }
        if (level(colony) == 0) {
            return List.of("Esta colonia no tiene astillero.");
        }
        Optional<ShipClass> c = classes.findByCode(classCode).filter(ShipCosts::buildable);
        if (c.isEmpty()) {
            return List.of("Esa clase de nave no existe.");
        }
        if (!ShipCosts.offered(c.get())) {
            return List.of(ShipyardRules.NOT_OFFERED);
        }
        List<ShipOrder> queue = orders.findByColonyIdOrderById(colony.getId());
        String problem = ShipyardRules.quantityProblem(quantity, queue.size());
        if (problem != null) {
            return List.of(problem);
        }
        Optional<Empire> empire = empires.findByPlayerId(player.getId());
        if (empire.isEmpty()) {
            return List.of("No tienes un Dominio en esta partida.");
        }
        ShipCosts.Cost cost = costs.of(c.get());
        long credits = (long) cost.credits() * quantity;
        if (empire.get().getCredits() < credits) {
            return List.of("No tienes créditos suficientes: cuesta " + credits + ".");
        }
        Map<String, Integer> goods = ShipyardRules.times(cost.inputs(), quantity);
        for (Map.Entry<String, Integer> e : goods.entrySet()) {
            double have = stocks.amount(colony, e.getKey());
            if (have < e.getValue()) {
                String name = resources.findByCode(e.getKey()).map(Resource::getName).orElse(e.getKey());
                return List.of("Faltan mercancías en el almacén: " + name + " (" + Math.round(have) + " de "
                        + e.getValue() + ").");
            }
        }
        goods.forEach((code, q) -> stocks.take(colony, code, q));
        empire.get().setCredits(empire.get().getCredits() - credits);
        ShipOrder o = orders.save(new ShipOrder(game, colony, classCode, quantity, cost.credits(),
                ShipCosts.format(cost.inputs()), cost.buildSeconds()));
        if (queue.stream().noneMatch(ShipOrder::running)) {
            start(game, o, now);
        }
        return List.of();
    }

    /** Cancela un pedido y devuelve lo de las naves que faltan; si estaba en marcha, empieza el siguiente. */
    public List<String> cancel(Game game, GamePlayer player, ShipOrder o, long now) {
        if (!o.getColony().getOwner().getId().equals(player.getId())) {
            return List.of("No es tu colonia.");
        }
        int n = o.getRemaining();
        empires.findByPlayerId(player.getId()).ifPresent(e -> e.setCredits(e.getCredits() + o.getUnitCredits() * n));
        ColonyStore store = stocks.open(o.getColony());
        ShipyardRules.times(ShipCosts.inputs(o.getUnitInputs()), n).forEach((code, q) -> store.add(code, q));
        boolean wasRunning = o.running();
        Colony colony = o.getColony();
        orders.delete(o);
        if (wasRunning) {
            startNext(game, colony, now);
        }
        return List.of();
    }

    /** Termina la nave en curso (lo llama el evento): la entrega y sigue con la siguiente. */
    public void complete(Game game, ShipOrder o, long at) {
        Colony colony = o.getColony();
        fleets.deliver(game, colony.getOwner(), colony.getPlanet().getSystem(), FLEET_PREFIX + colony.getName(),
                o.getClassCode(), 1);
        o.shipDone();
        String name = classes.findByCode(o.getClassCode()).map(ShipClass::getName).orElse(o.getClassCode());
        log.add(game, colony.getOwner(), at, LogKind.REPORT, "Nave terminada en " + colony.getName(),
                name + " se une a la " + FLEET_PREFIX.toLowerCase() + colony.getName()
                        + (o.getRemaining() > 0 ? "; faltan " + o.getRemaining() + "." : "."));
        if (o.getRemaining() > 0) {
            start(game, o, at);
            return;
        }
        orders.delete(o);
        startNext(game, colony, at);
    }

    private void startNext(Game game, Colony colony, long at) {
        orders.findByColonyIdOrderById(colony.getId()).stream().filter(x -> !x.running()).findFirst()
                .ifPresent(next -> start(game, next, at));
    }

    private void start(Game game, ShipOrder o, long at) {
        o.start(at, ShipyardRules.seconds(o.getUnitSeconds(), level(o.getColony())));
        events.schedule(game, o.getEndsAtGameSeconds(), SHIP_EVENT, o.getId(), "", at);
    }
}