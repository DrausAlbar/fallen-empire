package com.microgames.fallenempire.logistics.view;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.microgames.fallenempire.colony.Colony;
import com.microgames.fallenempire.colony.ColonyEconomy;
import com.microgames.fallenempire.colony.ColonyRepository;
import com.microgames.fallenempire.colony.ColonyStocks;
import com.microgames.fallenempire.colony.ColonyStore;
import com.microgames.fallenempire.colony.Empire;
import com.microgames.fallenempire.colony.EmpireRepository;
import com.microgames.fallenempire.economy.catalog.Resource;
import com.microgames.fallenempire.economy.catalog.ResourceRepository;
import com.microgames.fallenempire.economy.catalog.ResourceScope;
import com.microgames.fallenempire.fleet.FleetOrders;
import com.microgames.fallenempire.fleet.MapFleet;
import com.microgames.fallenempire.fleet.MapFleetRepository;
import com.microgames.fallenempire.fleet.rules.Routes;
import com.microgames.fallenempire.game.entities.Game;
import com.microgames.fallenempire.game.entities.GamePlayer;
import com.microgames.fallenempire.game.entities.GameStatus;
import com.microgames.fallenempire.game.repository.GamePlayerRepository;
import com.microgames.fallenempire.game.repository.GameRepository;
import com.microgames.fallenempire.game.rules.ImperialCalendar;
import com.microgames.fallenempire.logistics.LogisticsOrder;
import com.microgames.fallenempire.logistics.LogisticsOrderRepository;
import com.microgames.fallenempire.logistics.rules.LogisticsRules;

/**
 * Pantalla de logística (docs/plan-colonias.md 6.5, pasos 6.2 y 6.3): las órdenes con su cumplimiento en el ciclo, el
 * motivo si fallan y lo que puede mover su flota por ciclo; y el formulario para crear otra. La de todo el dominio o la
 * de una colonia: las órdenes que salen de su almacén o llegan a él.
 */
@Service
public class LogisticsViewService {

    private final GameRepository games;
    private final GamePlayerRepository players;
    private final EmpireRepository empires;
    private final LogisticsOrderRepository orders;
    private final ColonyRepository colonies;
    private final MapFleetRepository fleets;
    private final FleetOrders fleetOrders;
    private final ResourceRepository resources;
    private final ColonyStocks stocks;
    private final ColonyEconomy economy;

    public LogisticsViewService(GameRepository games, GamePlayerRepository players, EmpireRepository empires,
                                LogisticsOrderRepository orders, ColonyRepository colonies, MapFleetRepository fleets,
                                FleetOrders fleetOrders, ResourceRepository resources, ColonyStocks stocks,
                                ColonyEconomy economy) {
        this.stocks = stocks;
        this.economy = economy;
        this.games = games;
        this.players = players;
        this.empires = empires;
        this.orders = orders;
        this.colonies = colonies;
        this.fleets = fleets;
        this.fleetOrders = fleetOrders;
        this.resources = resources;
    }

    /** Cabecera: la partida y si ya ha empezado (la página lleva además el marco de la web de colonias, DomainFrame). */
    public record Head(long gameId, String gameName, String date, long credits, boolean running) {
    }

    public record Option(String value, String label) {
    }

    public record OrderRow(long id, String code, String resource, String origin, String destination, String perCycle,
                           String keep, int priority, String delivered, int percent, String status, boolean failing,
                           boolean paused, String fleet, String fleetWhere, String cargo, String capacityPerCycle,
                           String stance) {
    }

    /**
     * @param colony      la colonia de la que es la página (null: la de todo el dominio)
     * @param origin      colonia que sale elegida como origen de una orden nueva (su {@code value}, o vacío)
     * @param destination la que sale elegida como destino
     * @param spaces      lo que cabe de cada mercancía en el almacén de cada colonia (por su {@code value}):
     *                    "RES000:300 RES027:300"; las que faltan no tienen sitio
     * @param assigns     el espacio que se puede asignar en el destino al crear la orden
     */
    public record Page(Head head, Option colony, String origin, String destination, List<OrderRow> orders, List<Option> colonies, List<Option> goods,
                       List<Option> fleets, int minPriority, int maxPriority, String cycleLeft,
                       Map<String, String> spaces, List<Integer> assigns) {
    }

    /** La logística de todo el dominio, o vacío si no lo tiene. */
    @Transactional(readOnly = true)
    public Optional<Page> page(long gameId, long userId) {
        return page(gameId, userId, null);
    }

    /** La de una colonia del jugador ({@code colonyId}; null: la de todas), o vacío si no es suya. */
    @Transactional(readOnly = true)
    public Optional<Page> page(long gameId, long userId, Long colonyId) {
        Optional<Game> game = games.findById(gameId).filter(g -> g.getColony().hasMap());
        Optional<GamePlayer> player = players.findByGameIdAndUserId(gameId, userId);
        Optional<Empire> empire = player.flatMap(p -> empires.findByPlayerId(p.getId()));
        if (game.isEmpty() || empire.isEmpty()) {
            return Optional.empty();
        }
        List<Colony> mine = colonies.findByOwnerIdOrderById(player.get().getId());
        Optional<Colony> colony = mine.stream().filter(c -> c.getId().equals(colonyId)).findFirst();
        if (colonyId != null && colony.isEmpty()) {
            return Optional.empty();
        }
        Game g = game.get();
        long now = g.currentGameSeconds(Instant.now());
        Map<String, String> names = new java.util.HashMap<>();
        List<Option> goods = new ArrayList<>();
        resources.findAll().stream().filter(r -> r.getScope() == ResourceScope.GOOD)
                .sorted(Comparator.comparing(Resource::getName)).forEach(r -> {
                    names.put(r.getCode(), r.getName());
                    goods.add(new Option(r.getCode(), r.getName()));
                });
        Map<Long, List<Routes.Edge>> graph = fleetOrders.graph(g);
        List<OrderRow> rows = orders.findByOwnerIdOrderById(player.get().getId()).stream()
                .filter(o -> colony.isEmpty() || touches(o, colony.get())).map(o -> row(o, names, graph)).toList();
        List<Option> colonyOptions = mine.stream().map(LogisticsViewService::option).toList();
        String origin = colony.or(() -> mine.stream().findFirst()).map(c -> option(c).value()).orElse("");
        String destination = colonyOptions.stream().map(Option::value).filter(v -> !v.equals(origin)).findFirst()
                .orElse("");
        List<Option> fleetOptions = new ArrayList<>();
        for (MapFleet f : fleets.findByOwnerIdOrderById(player.get().getId())) {
            int cap = fleetOrders.cargoCapacity(f);
            if (!f.busy() && cap > 0) {
                fleetOptions.add(new Option(String.valueOf(f.getId()), f.getName() + " · bodega " + cap));
            }
        }
        long cycleEnd = LogisticsRules.cycleStart(now) + ImperialCalendar.CYCLE_SECONDS;
        Head head = new Head(g.getId(), g.getName(), ImperialCalendar.date(now), empire.get().getCredits(),
                g.getStatus() == GameStatus.RUNNING);
        return Optional.of(new Page(head, colony.map(LogisticsViewService::option).orElse(null), origin, destination, rows, colonyOptions, goods, fleetOptions, LogisticsRules.MIN_PRIORITY,
                LogisticsRules.MAX_PRIORITY, ImperialCalendar.duration(cycleEnd - now), spaces(mine, goods),
                LogisticsRules.ASSIGN_STEPS));
    }

    private Map<String, String> spaces(List<Colony> mine, List<Option> goods) {
        ColonyEconomy.Catalog catalog = economy.catalog();
        Map<String, String> out = new java.util.HashMap<>();
        for (Colony c : mine) {
            ColonyStore store = stocks.open(c, catalog);
            out.put(option(c).value(), goods.stream().filter(g -> store.capacity(g.value()) > 0)
                    .map(g -> g.value() + ":" + store.capacity(g.value())).collect(Collectors.joining(" ")));
        }
        return out;
    }

    /** Si la orden sale del almacén de la colonia o llega a él (las lunas comparten el de su planeta). */
    static boolean touches(LogisticsOrder o, Colony c) {
        return sameStore(o.getOrigin(), c) || sameStore(o.getDestination(), c);
    }

    private static boolean sameStore(Colony a, Colony b) {
        return ColonyStocks.warehouseOf(a).getId().equals(ColonyStocks.warehouseOf(b).getId());
    }

    private static Option option(Colony c) {
        return new Option(String.valueOf(c.getId()), c.getName());
    }

    private OrderRow row(LogisticsOrder o, Map<String, String> names, Map<Long, List<Routes.Edge>> graph) {
        MapFleet f = o.getFleet();
        String fleet = f == null ? "—" : f.getName();
        String where = "";
        String cargo = "";
        String perCycle = "—";
        String stance = "";
        if (f != null) {
            where = f.moving() ? "De " + f.getSystem().getName() + " a " + f.getNextSystem().getName()
                    : "En " + f.getSystem().getName();
            cargo = f.loaded() ? names.getOrDefault(f.getCargoResource(), f.getCargoResource()) + " "
                    + Math.round(f.getCargoAmount()) : "vacía";
            stance = f.getStance().getLabel();
            Colony from = o.getOrigin();
            Colony to = o.getDestination();
            long trip = fleetOrders.tripSeconds(graph, f, from.getPlanet().getSystem().getId(),
                    to.getPlanet().getSystem().getId());
            if (trip >= 0) {
                perCycle = number(LogisticsRules.capacityPerCycle(fleetOrders.cargoCapacity(f), trip));
            }
        }
        int percent = (int) Math.round(LogisticsRules.fulfillment(o.getDelivered(), o.getPerCycle()) * 100);
        return new OrderRow(o.getId(), o.getResourceCode(), names.getOrDefault(o.getResourceCode(), o.getResourceCode()),
                o.getOrigin().getName(), o.getDestination().getName(), number(o.getPerCycle()),
                number(o.getKeepAtOrigin()), o.getPriority(), number(o.getDelivered()), percent,
                o.getStatus().getLabel(), o.getStatus().isFailing(), o.isPaused(), fleet, where, cargo, perCycle,
                stance);
    }

    static String number(double v) {
        if (v == Math.rint(v)) {
            return String.valueOf((long) v);
        }
        return String.format(Locale.ROOT, "%.1f", v).replaceAll("\\.0$", "");
    }
}