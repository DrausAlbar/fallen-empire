package com.microgames.fallenempire.fleet.view;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.microgames.fallenempire.battle.entities.ShipClass;
import com.microgames.fallenempire.colony.Empire;
import com.microgames.fallenempire.colony.EmpireRepository;
import com.microgames.fallenempire.economy.catalog.Resource;
import com.microgames.fallenempire.economy.catalog.ResourceRepository;
import com.microgames.fallenempire.fleet.Colonization;
import com.microgames.fallenempire.fleet.FleetOrders;
import com.microgames.fallenempire.fleet.FleetShipClassRepository;
import com.microgames.fallenempire.fleet.MapFleet;
import com.microgames.fallenempire.fleet.MapFleetRepository;
import com.microgames.fallenempire.fleet.rules.FleetStance;
import com.microgames.fallenempire.game.entities.Game;
import com.microgames.fallenempire.game.entities.GamePlayer;
import com.microgames.fallenempire.game.entities.GameStatus;
import com.microgames.fallenempire.game.repository.GamePlayerRepository;
import com.microgames.fallenempire.game.repository.GameRepository;
import com.microgames.fallenempire.game.rules.ImperialCalendar;
import com.microgames.fallenempire.map.GalaxyRepository;
import com.microgames.fallenempire.map.StarSystem;
import com.microgames.fallenempire.map.StarSystemRepository;

/** Pantalla de flotas de un jugador: solo las suyas. */
@Service
public class FleetViewService {

    private final GameRepository games;
    private final GamePlayerRepository players;
    private final EmpireRepository empires;
    private final MapFleetRepository fleets;
    private final FleetShipClassRepository classes;
    private final GalaxyRepository galaxies;
    private final StarSystemRepository systems;
    private final FleetOrders orders;
    private final ResourceRepository resources;
    private final Colonization colonization;

    public FleetViewService(GameRepository games, GamePlayerRepository players, EmpireRepository empires,
                            MapFleetRepository fleets, FleetShipClassRepository classes, GalaxyRepository galaxies,
                            StarSystemRepository systems, FleetOrders orders, ResourceRepository resources,
                            Colonization colonization) {
        this.colonization = colonization;
        this.resources = resources;
        this.games = games;
        this.players = players;
        this.empires = empires;
        this.fleets = fleets;
        this.classes = classes;
        this.galaxies = galaxies;
        this.systems = systems;
        this.orders = orders;
    }

    /** Las flotas del jugador, o vacío si no tiene imperio en la partida. */
    @Transactional(readOnly = true)
    public Optional<FleetViews.FleetsPage> page(long gameId, long userId) {
        Optional<Game> game = games.findById(gameId).filter(g -> g.getColony().hasMap());
        Optional<GamePlayer> player = players.findByGameIdAndUserId(gameId, userId);
        Optional<Empire> empire = player.flatMap(p -> empires.findByPlayerId(p.getId()));
        if (game.isEmpty() || empire.isEmpty()) {
            return Optional.empty();
        }
        Game g = game.get();
        long now = g.currentGameSeconds(Instant.now());
        Map<String, String> classNames = classes.findAllByOrderById().stream()
                .collect(Collectors.toMap(ShipClass::getCode, ShipClass::getName, (a, b) -> a));
        List<StarSystem> all = galaxies.findByGameId(gameId).map(x -> systems.findByGalaxyIdOrderById(x.getId()))
                .orElse(List.of());
        Map<Long, StarSystem> byId = all.stream().collect(Collectors.toMap(StarSystem::getId, Function.identity()));
        List<MapFleet> mine = fleets.findByOwnerIdOrderById(player.get().getId());
        List<FleetViews.FleetRow> rows = new ArrayList<>();
        for (MapFleet f : mine) {
            rows.add(row(f, mine, classNames, byId, now));
        }
        List<FleetViews.Option> destinations = all.stream()
                .sorted(Comparator.comparing(StarSystem::getName))
                .map(s -> new FleetViews.Option(String.valueOf(s.getId()), s.getName() + " · " + s.getSector().getName()))
                .toList();
        List<FleetViews.Option> stances = Arrays.stream(FleetStance.values())
                .map(s -> new FleetViews.Option(s.name(), s.getLabel())).toList();
        FleetViews.Head head = new FleetViews.Head(g.getId(), g.getName(), ImperialCalendar.date(now),
                empire.get().getCredits(), g.getStatus() == GameStatus.RUNNING);
        return Optional.of(new FleetViews.FleetsPage(head, rows, destinations, stances));
    }

    private FleetViews.FleetRow row(MapFleet f, List<MapFleet> mine, Map<String, String> classNames,
                                    Map<Long, StarSystem> byId, long now) {
        List<FleetViews.ShipLine> ships = orders.content(f).entrySet().stream()
                .map(e -> new FleetViews.ShipLine(e.getKey(), classNames.getOrDefault(e.getKey(), e.getKey()),
                        e.getValue()))
                .toList();
        List<Long> rest = f.routeIds();
        String where;
        String next = "";
        String destination = "";
        int jumps = 0;
        if (f.moving()) {
            where = "De " + f.getSystem().getName() + " a " + f.getNextSystem().getName();
            next = ImperialCalendar.duration(Math.max(0, f.getLegEndAtGameSeconds() - now));
            long last = rest.isEmpty() ? f.getNextSystem().getId() : rest.get(rest.size() - 1);
            destination = Optional.ofNullable(byId.get(last)).map(StarSystem::getName).orElse("");
            jumps = 1 + rest.size();
        } else {
            where = "En " + f.getSystem().getName();
        }
        List<FleetViews.Option> mergeWith = f.moving() || f.busy() || f.isEngaged() ? List.of() : mine.stream()
                .filter(o -> !o.getId().equals(f.getId()) && !o.moving() && !o.busy() && !o.isEngaged()
                        && o.getSystem().getId().equals(f.getSystem().getId()))
                .map(o -> new FleetViews.Option(String.valueOf(o.getId()), o.getName())).toList();
        return new FleetViews.FleetRow(f.getId(), f.getName(), where, f.moving(), next, destination, jumps,
                f.getStance().name(), f.getStance().getLabel(), orders.speed(f), ships, mergeWith, f.busy(),
                orders.cargoCapacity(f), f.loaded() ? f.getCargoResource() : "", cargo(f), f.isEngaged(),
                f.getRetreatSystemId() == null ? "" : Optional.ofNullable(byId.get(f.getRetreatSystemId()))
                        .map(StarSystem::getName).orElse(""),
                f.getStance().getDescription(),
                colonization.targets(f).stream()
                        .map(p -> new FleetViews.Option(String.valueOf(p.getId()), p.getName())).toList());
    }

    /** Lo que lleva a bordo: "Mena de hierro 1200", o vacío. */
    private String cargo(MapFleet f) {
        if (!f.loaded()) {
            return "";
        }
        String name = resources.findByCode(f.getCargoResource()).map(Resource::getName).orElse(f.getCargoResource());
        return name + " " + Math.round(f.getCargoAmount());
    }
}