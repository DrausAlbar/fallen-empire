package com.microgames.fallenempire.logistics;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.stereotype.Component;

import com.microgames.fallenempire.colony.Colony;
import com.microgames.fallenempire.colony.ColonyRepository;
import com.microgames.fallenempire.colony.ColonyStocks;
import com.microgames.fallenempire.colony.ColonyStore;
import com.microgames.fallenempire.economy.catalog.Resource;
import com.microgames.fallenempire.economy.catalog.ResourceRepository;
import com.microgames.fallenempire.economy.catalog.ResourceScope;
import com.microgames.fallenempire.fleet.FleetOrders;
import com.microgames.fallenempire.fleet.MapFleet;
import com.microgames.fallenempire.fleet.MapFleetRepository;
import com.microgames.fallenempire.fleet.rules.FleetStance;
import com.microgames.fallenempire.fleet.rules.Routes;
import com.microgames.fallenempire.game.entities.Game;
import com.microgames.fallenempire.game.entities.GamePlayer;
import com.microgames.fallenempire.logistics.rules.LogisticsProblem;
import com.microgames.fallenempire.logistics.rules.LogisticsRules;

/**
 * Órdenes logísticas (docs/plan-colonias.md 6.5, pasos 6.2 y 6.3), con la partida ya bloqueada por quien llama: crear
 * (la flota queda ocupada y pasa a evitar el combate), cambiar, pausar, borrar (la flota queda libre), y el plan de cada
 * pulso: cargar en origen, viajar, descargar en destino y volver.
 */
@Component
public class LogisticsOrders {

    /** Tarea que marca una flota asignada a una orden logística. */
    public static final String TASK = "LOGISTICS";

    private final LogisticsOrderRepository orders;
    private final ColonyRepository colonies;
    private final MapFleetRepository fleets;
    private final FleetOrders fleetOrders;
    private final ColonyStocks stocks;
    private final ResourceRepository resources;

    public LogisticsOrders(LogisticsOrderRepository orders, ColonyRepository colonies, MapFleetRepository fleets,
                           FleetOrders fleetOrders, ColonyStocks stocks, ResourceRepository resources) {
        this.orders = orders;
        this.colonies = colonies;
        this.fleets = fleets;
        this.fleetOrders = fleetOrders;
        this.stocks = stocks;
        this.resources = resources;
    }

    /** Datos de una orden nueva o cambiada (los ids, de la partida; se validan aquí). {@code assign}: el espacio de almacén
     * que se le asigna de paso a la mercancía en el destino ({@link LogisticsRules#ASSIGN_STEPS}; 0 = ninguno). */
    public record Form(long originId, long destinationId, String resourceCode, double perCycle, double keepAtOrigin,
                       int priority, long fleetId, int assign) {
    }

    public List<String> create(Game game, GamePlayer player, Form f) {
        if (orders.findByOwnerIdOrderById(player.getId()).size() >= LogisticsRules.MAX_ORDERS) {
            return List.of("Tienes el máximo de órdenes logísticas (" + LogisticsRules.MAX_ORDERS + ").");
        }
        Optional<Colony> origin = own(game, player, f.originId());
        Optional<Colony> destination = own(game, player, f.destinationId());
        if (origin.isEmpty() || destination.isEmpty()) {
            return List.of("Elige dos colonias tuyas.");
        }
        if (origin.get().getId().equals(destination.get().getId())) {
            return List.of("El origen y el destino deben ser colonias distintas.");
        }
        String problem = numbersProblem(f);
        if (problem != null) {
            return List.of(problem);
        }
        Optional<Resource> r = resources.findByCode(f.resourceCode());
        if (r.isEmpty() || r.get().getScope() != ResourceScope.GOOD) {
            return List.of("Elige una mercancía que se pueda transportar.");
        }
        Optional<MapFleet> fleet = fleets.findById(f.fleetId())
                .filter(x -> x.getGame().getId().equals(game.getId()) && x.getOwner().getId().equals(player.getId()));
        if (fleet.isEmpty()) {
            return List.of("Elige una flota tuya.");
        }
        if (fleet.get().busy()) {
            return List.of("Esa flota ya cumple otra orden.");
        }
        if (fleetOrders.cargoCapacity(fleet.get()) <= 0) {
            return List.of("Esa flota no lleva naves de carga.");
        }
        ColonyStore store = stocks.open(destination.get());
        problem = spaceProblem(store, r.get(), destination.get(), f.assign());
        if (problem != null) {
            return List.of(problem);
        }
        store.ledger().increase(f.resourceCode(), f.assign());
        fleet.get().setTask(TASK);
        fleet.get().setStance(FleetStance.AVOID);
        orders.save(new LogisticsOrder(game, player, origin.get(), destination.get(), f.resourceCode(), f.perCycle(),
                f.keepAtOrigin(), f.priority(), fleet.get()));
        return List.of();
    }

    /** Si la mercancía no cabría nunca en el destino, o no queda allí el espacio que se le quiere asignar. */
    private static String spaceProblem(ColonyStore store, Resource r, Colony destination, int assign) {
        if (assign != 0 && !LogisticsRules.ASSIGN_STEPS.contains(assign)) {
            return "El espacio en destino: elige una de las cantidades de la lista.";
        }
        if (assign > store.ledger().assignable(r.getCode())) {
            return destination.getName() + " solo tiene " + store.ledger().assignable(r.getCode())
                    + " de espacio sin repartir para " + r.getName() + ".";
        }
        return assign == 0 && store.capacity(r.getCode()) == 0 ? r.getName() + " no tiene sitio en el almacén de "
                + destination.getName() + ": elige cuánto espacio asignarle en «Espacio en destino»." : null;
    }

    /** Cambia cantidad por ciclo, mínimo en origen y prioridad. */
    public List<String> update(GamePlayer player, LogisticsOrder o, double perCycle, double keep, int priority) {
        if (!o.getOwner().getId().equals(player.getId())) {
            return List.of("No es tu orden.");
        }
        String problem = numbersProblem(new Form(0, 0, "", perCycle, keep, priority, 0, 0));
        if (problem != null) {
            return List.of(problem);
        }
        o.setNumbers(perCycle, keep, priority);
        return List.of();
    }

    public List<String> pause(GamePlayer player, LogisticsOrder o, boolean paused) {
        if (!o.getOwner().getId().equals(player.getId())) {
            return List.of("No es tu orden.");
        }
        o.setPaused(paused);
        o.setStatus(paused ? LogisticsProblem.PAUSED : LogisticsProblem.OK);
        return List.of();
    }

    /**
     * Borra la orden y deja libre la flota. Si lleva carga y está parada en un sistema con una colonia propia, la
     * descarga allí (primero en el destino o el origen); si no, la carga sigue a bordo.
     */
    public List<String> delete(GamePlayer player, LogisticsOrder o) {
        if (!o.getOwner().getId().equals(player.getId())) {
            return List.of("No es tu orden.");
        }
        MapFleet fleet = o.getFleet();
        if (fleet != null) {
            fleet.setTask(null);
            if (fleet.loaded() && !fleet.moving()) {
                Long at = fleet.getSystem().getId();
                colonies.findByOwnerIdOrderById(player.getId()).stream()
                        .filter(c -> c.getPlanet().getSystem().getId().equals(at))
                        .sorted(Comparator.comparing((Colony c) -> !c.getId().equals(o.getDestination().getId()))
                                .thenComparing(c -> !c.getId().equals(o.getOrigin().getId())))
                        .findFirst()
                        .ifPresent(c -> fleet.keepCargo(fleet.getCargoAmount()
                                - stocks.add(c, fleet.getCargoResource(), fleet.getCargoAmount())));
            }
        }
        orders.delete(o);
        return List.of();
    }

    /** Un pulso de todas las órdenes de la partida: las de más prioridad primero. */
    public void pulse(Game game, long now) {
        List<LogisticsOrder> list = orders.findByGameIdOrderById(game.getId()).stream()
                .sorted(Comparator.comparingInt(LogisticsOrder::getPriority).reversed()
                        .thenComparing(LogisticsOrder::getId))
                .toList();
        if (list.isEmpty()) {
            return;
        }
        Map<Long, List<Routes.Edge>> graph = fleetOrders.graph(game);
        long cycle = LogisticsRules.cycleStart(now);
        for (LogisticsOrder o : list) {
            o.rollCycle(cycle);
            o.setStatus(step(game, o, now, graph));
        }
    }

    /** Lo que hace una orden en un pulso; devuelve su estado. */
    LogisticsProblem step(Game game, LogisticsOrder o, long now, Map<Long, List<Routes.Edge>> graph) {
        if (o.isPaused()) {
            return LogisticsProblem.PAUSED;
        }
        MapFleet fleet = o.getFleet();
        if (fleet == null) {
            return LogisticsProblem.NO_FLEET;
        }
        Long owner = o.getOwner().getId();
        if (!o.getOrigin().getOwner().getId().equals(owner) || !o.getDestination().getOwner().getId().equals(owner)) {
            return LogisticsProblem.COLONY_LOST;
        }
        if (fleet.moving()) {
            return LogisticsProblem.TRAVELLING;
        }
        if (fleet.isEngaged()) {
            return LogisticsProblem.ENGAGED;
        }
        int capacity = fleetOrders.cargoCapacity(fleet);
        if (capacity <= 0 && !fleet.loaded()) {
            return LogisticsProblem.NO_CARGO_SHIPS;
        }
        long here = fleet.getSystem().getId();
        long from = o.getOrigin().getPlanet().getSystem().getId();
        long to = o.getDestination().getPlanet().getSystem().getId();
        if (fleet.loaded()) {
            if (here != to) {
                return travel(game, o, fleet, to, now, graph);
            }
            if (o.getDestination().isBlockaded()) {
                return LogisticsProblem.BLOCKADED;
            }
            if (!unload(o, fleet)) {
                return LogisticsProblem.DESTINATION_FULL;
            }
            return here == from ? LogisticsProblem.OK : travel(game, o, fleet, from, now, graph);
        }
        if (here != from) {
            return travel(game, o, fleet, from, now, graph);
        }
        if (o.getOrigin().isBlockaded() || (from == to && o.getDestination().isBlockaded())) {
            return LogisticsProblem.BLOCKADED;
        }
        double load = LogisticsRules.load(capacity, o.getPerCycle(), o.getDelivered(),
                stocks.amount(o.getOrigin(), o.getResourceCode()), o.getKeepAtOrigin());
        if (load <= 0) {
            return o.getDelivered() >= o.getPerCycle() ? LogisticsProblem.DONE : LogisticsProblem.NO_GOODS;
        }
        stocks.take(o.getOrigin(), o.getResourceCode(), load);
        fleet.load(o.getResourceCode(), load);
        if (from == to) {
            return unload(o, fleet) ? LogisticsProblem.OK : LogisticsProblem.DESTINATION_FULL;
        }
        return travel(game, o, fleet, to, now, graph);
    }

    /** Descarga en destino lo que quepa; true si la bodega queda vacía. */
    private boolean unload(LogisticsOrder o, MapFleet fleet) {
        double accepted = stocks.add(o.getDestination(), fleet.getCargoResource(), fleet.getCargoAmount());
        if (fleet.getCargoResource().equals(o.getResourceCode())) {
            o.addDelivered(accepted);
        }
        fleet.keepCargo(fleet.getCargoAmount() - accepted);
        return !fleet.loaded();
    }

    private LogisticsProblem travel(Game game, LogisticsOrder o, MapFleet fleet, long target, long now,
                                    Map<Long, List<Routes.Edge>> graph) {
        if (Routes.shortestPath(graph, fleet.getSystem().getId(), target).isEmpty()) {
            return LogisticsProblem.NO_ROUTE;
        }
        List<String> errors = fleetOrders.move(game, o.getOwner(), fleet, target, now);
        return errors.isEmpty() ? LogisticsProblem.TRAVELLING : LogisticsProblem.NO_ROUTE;
    }

    private Optional<Colony> own(Game game, GamePlayer player, long colonyId) {
        return colonies.findById(colonyId)
                .filter(c -> c.getGame().getId().equals(game.getId()) && c.getOwner().getId().equals(player.getId()));
    }

    private static String numbersProblem(Form f) {
        if (!(f.perCycle() > 0) || f.perCycle() > LogisticsRules.MAX_PER_CYCLE) {
            return "La cantidad por ciclo: más de 0 y como mucho " + (long) LogisticsRules.MAX_PER_CYCLE + ".";
        }
        if (!(f.keepAtOrigin() >= 0) || f.keepAtOrigin() > LogisticsRules.MAX_PER_CYCLE) {
            return "El mínimo que dejar en origen: 0 o más.";
        }
        if (f.priority() < LogisticsRules.MIN_PRIORITY || f.priority() > LogisticsRules.MAX_PRIORITY) {
            return "La prioridad: de " + LogisticsRules.MIN_PRIORITY + " a " + LogisticsRules.MAX_PRIORITY + ".";
        }
        return null;
    }
}