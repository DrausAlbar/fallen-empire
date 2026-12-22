package com.microgames.fallenempire.fleet;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.stereotype.Component;

import com.microgames.fallenempire.battle.entities.ShipClass;
import com.microgames.fallenempire.fleet.rules.FleetSplit;
import com.microgames.fallenempire.fleet.rules.FleetStance;
import com.microgames.fallenempire.fleet.rules.Routes;
import com.microgames.fallenempire.fleet.rules.TravelRules;
import com.microgames.fallenempire.game.engine.EmpireLog;
import com.microgames.fallenempire.game.engine.GameEventQueue;
import com.microgames.fallenempire.game.engine.LogKind;
import com.microgames.fallenempire.game.entities.Game;
import com.microgames.fallenempire.game.entities.GamePlayer;
import com.microgames.fallenempire.map.Galaxy;
import com.microgames.fallenempire.map.GalaxyRepository;
import com.microgames.fallenempire.map.Hyperlane;
import com.microgames.fallenempire.map.HyperlaneRepository;
import com.microgames.fallenempire.map.StarSystem;
import com.microgames.fallenempire.map.StarSystemRepository;

/**
 * Órdenes de las flotas del mapa (docs/plan-colonias.md 5.3 y 5.4), con la partida ya bloqueada por quien llama:
 * crear, mover por el camino más corto (un evento {@link #ARRIVAL_EVENT} por tramo), detener (para en el siguiente
 * sistema), dividir, unir y cambiar de postura.
 */
@Component
public class FleetOrders {

    /** Tipo del evento de llegada al final de un tramo; su refId es la flota. */
    public static final String ARRIVAL_EVENT = "FLEET_ARRIVAL";

    private final MapFleetRepository fleets;
    private final MapFleetShipRepository ships;
    private final FleetShipClassRepository classes;
    private final GalaxyRepository galaxies;
    private final StarSystemRepository systems;
    private final HyperlaneRepository lanes;
    private final GameEventQueue events;
    private final EmpireLog log;

    public FleetOrders(MapFleetRepository fleets, MapFleetShipRepository ships, FleetShipClassRepository classes,
                       GalaxyRepository galaxies, StarSystemRepository systems, HyperlaneRepository lanes,
                       GameEventQueue events, EmpireLog log) {
        this.fleets = fleets;
        this.ships = ships;
        this.classes = classes;
        this.galaxies = galaxies;
        this.systems = systems;
        this.lanes = lanes;
        this.events = events;
        this.log = log;
    }

    /** Crea una flota parada en un sistema con esas naves (las clases que no existan se saltan). */
    public MapFleet create(Game game, GamePlayer owner, StarSystem system, String name, Map<String, Integer> content) {
        MapFleet fleet = fleets.save(new MapFleet(game, owner, system, name));
        content.forEach((code, n) -> {
            if (n > 0 && classes.findByCode(code).isPresent()) {
                ships.save(new MapFleetShip(fleet, code, n));
            }
        });
        return fleet;
    }

    /**
     * Entrega naves nuevas en un sistema: a la flota parada del dueño con ese nombre, o a una nueva si no hay.
     */
    public MapFleet deliver(Game game, GamePlayer owner, StarSystem system, String name, String classCode, int n) {
        Optional<MapFleet> existing = fleets.findByOwnerIdOrderById(owner.getId()).stream()
                .filter(f -> !f.moving() && f.getSystem().getId().equals(system.getId()) && f.getName().equals(name))
                .findFirst();
        if (existing.isEmpty()) {
            return create(game, owner, system, name, Map.of(classCode, n));
        }
        MapFleet fleet = existing.get();
        Optional<MapFleetShip> row = ships.findByFleetIdAndClassCode(fleet.getId(), classCode);
        if (row.isPresent()) {
            row.get().setCount(row.get().getCount() + n);
        } else {
            ships.save(new MapFleetShip(fleet, classCode, n));
        }
        return fleet;
    }

    /** Carga que lleva la flota entera: naves × carga de su clase. */
    public int cargoCapacity(MapFleet fleet) {
        int total = 0;
        for (MapFleetShip s : ships.findByFleetIdOrderByClassCode(fleet.getId())) {
            total += s.getCount() * classes.findByCode(s.getClassCode()).map(ShipClass::getCargoCapacity).orElse(0);
        }
        return total;
    }

    /** Segundos de juego de un viaje de la flota entre dos sistemas por el camino más corto (-1 si no hay camino). */
    public long tripSeconds(Map<Long, List<Routes.Edge>> graph, MapFleet fleet, long from, long to) {
        if (from == to) {
            return 0;
        }
        List<Long> path = Routes.shortestPath(graph, from, to);
        if (path.isEmpty()) {
            return -1;
        }
        int speed = speed(fleet);
        long total = 0;
        long at = from;
        for (long next : path) {
            total += TravelRules.legSeconds(Routes.length(graph, at, next), speed);
            at = next;
        }
        return total;
    }

    /** Naves por clase de una flota. */
    public Map<String, Integer> content(MapFleet fleet) {
        Map<String, Integer> out = new LinkedHashMap<>();
        ships.findByFleetIdOrderByClassCode(fleet.getId()).forEach(s -> out.put(s.getClassCode(), s.getCount()));
        return out;
    }

    /** Velocidad de la flota: la de su nave más lenta. */
    public int speed(MapFleet fleet) {
        List<Integer> speeds = new ArrayList<>();
        for (String code : content(fleet).keySet()) {
            classes.findByCode(code).map(ShipClass::getSpeed).ifPresent(speeds::add);
        }
        return TravelRules.fleetSpeed(speeds);
    }

    /** Las rutas de la galaxia de la partida como vecinos. */
    public Map<Long, List<Routes.Edge>> graph(Game game) {
        Optional<Galaxy> g = galaxies.findByGameId(game.getId());
        if (g.isEmpty()) {
            return Map.of();
        }
        List<Routes.Lane> list = new ArrayList<>();
        for (Hyperlane h : lanes.findByGalaxyIdOrderById(g.get().getId())) {
            StarSystem a = h.getSystemA();
            StarSystem b = h.getSystemB();
            list.add(new Routes.Lane(a.getId(), b.getId(), Math.hypot(a.getX() - b.getX(), a.getY() - b.getY())));
        }
        return Routes.graph(list);
    }

    /** Manda la flota a un sistema. Si viaja, cambia el destino al acabar el tramo en curso. */
    public List<String> move(Game game, GamePlayer player, MapFleet fleet, long targetId, long now) {
        if (!fleet.getOwner().getId().equals(player.getId())) {
            return List.of("No es tu flota.");
        }
        Optional<StarSystem> target = systems.findById(targetId)
                .filter(s -> s.getGalaxy().getGame().getId().equals(game.getId()));
        if (target.isEmpty()) {
            return List.of("Ese sistema no existe.");
        }
        int speed = speed(fleet);
        if (speed <= 0) {
            return List.of("La flota no tiene naves que puedan viajar.");
        }
        Map<Long, List<Routes.Edge>> graph = graph(game);
        long from = fleet.moving() ? fleet.getNextSystem().getId() : fleet.getSystem().getId();
        if (from == targetId) {
            fleet.setRouteIds(List.of());
            return fleet.moving() ? List.of() : List.of("La flota ya está en ese sistema.");
        }
        List<Long> path = Routes.shortestPath(graph, from, targetId);
        if (path.isEmpty()) {
            return List.of("No hay camino hasta ese sistema.");
        }
        if (fleet.moving()) {
            fleet.setRouteIds(path);
            return List.of();
        }
        fleet.setRouteIds(path.subList(1, path.size()));
        startLeg(game, fleet, path.get(0), graph, speed, now);
        return List.of();
    }

    /** La flota para en el siguiente sistema (si está parada, no cambia nada); anula una retirada pendiente. */
    public List<String> stop(GamePlayer player, MapFleet fleet) {
        if (!fleet.getOwner().getId().equals(player.getId())) {
            return List.of("No es tu flota.");
        }
        fleet.setRouteIds(List.of());
        fleet.setRetreatSystemId(null);
        return List.of();
    }

    /** Lo que se le dice al jugador que mueve una flota trabada a un sistema que no es vecino. */
    public static final String ENGAGED_MOVE = "La flota está trabada en combate: solo puede retirarse a un sistema "
            + "vecino, y sale tras la próxima ronda.";

    /**
     * Orden de retirada de una flota trabada en combate (paso 7.3): a un sistema vecino; sale tras la próxima ronda de
     * combate, en la que no dispara (la cumple la etapa de combate con {@link #retreatNow}).
     */
    public List<String> orderRetreat(Game game, GamePlayer player, MapFleet fleet, long targetId) {
        if (!fleet.getOwner().getId().equals(player.getId())) {
            return List.of("No es tu flota.");
        }
        boolean neighbour = graph(game).getOrDefault(fleet.getSystem().getId(), List.of()).stream()
                .anyMatch(e -> e.to() == targetId);
        if (!neighbour) {
            return List.of(ENGAGED_MOVE);
        }
        fleet.setRetreatSystemId(targetId);
        return List.of();
    }

    /** Cumple la retirada pendiente de una flota: sale hacia el sistema vecino. Devuelve los errores de la orden. */
    public List<String> retreatNow(Game game, MapFleet fleet, long now) {
        Long target = fleet.getRetreatSystemId();
        fleet.setRetreatSystemId(null);
        if (target == null) {
            return List.of();
        }
        fleet.setEngaged(false);
        fleet.setCombatStartValue(0);
        return move(game, fleet.getOwner(), fleet, target, now);
    }

    /** Fin de un tramo (lo llama el evento): llega y sigue con el siguiente tramo, o se queda si era el último. */
    public void arrive(Game game, MapFleet fleet, long at) {
        fleet.arrive();
        List<Long> rest = fleet.routeIds();
        if (rest.isEmpty()) {
            log.add(game, fleet.getOwner(), at, LogKind.REPORT, fleet.getName() + " llega a "
                    + fleet.getSystem().getName(), "La flota espera órdenes.");
            return;
        }
        int speed = speed(fleet);
        if (speed <= 0) {
            fleet.setRouteIds(List.of());
            return;
        }
        fleet.setRouteIds(rest.subList(1, rest.size()));
        startLeg(game, fleet, rest.get(0), graph(game), speed, at);
    }

    private void startLeg(Game game, MapFleet fleet, long nextId, Map<Long, List<Routes.Edge>> graph, int speed,
                          long now) {
        StarSystem next = systems.findById(nextId).orElseThrow();
        double length = Routes.length(graph, fleet.getSystem().getId(), nextId);
        long end = now + TravelRules.legSeconds(Math.max(0, length), speed);
        fleet.startLeg(next, now, end);
        events.schedule(game, end, ARRIVAL_EVENT, fleet.getId(), "", now);
    }

    /** Separa parte de una flota parada en una flota nueva en el mismo sistema. */
    public List<String> split(Game game, GamePlayer player, MapFleet fleet, Map<String, Integer> take, String name) {
        if (!fleet.getOwner().getId().equals(player.getId())) {
            return List.of("No es tu flota.");
        }
        if (fleet.moving()) {
            return List.of("Una flota en viaje no se divide.");
        }
        String problem = FleetSplit.problem(content(fleet), take);
        if (problem != null) {
            return List.of(problem);
        }
        MapFleet part = fleets.save(new MapFleet(game, player, fleet.getSystem(), name));
        part.setStance(fleet.getStance());
        take.forEach((code, n) -> {
            if (n <= 0) {
                return;
            }
            MapFleetShip s = ships.findByFleetIdAndClassCode(fleet.getId(), code).orElseThrow();
            if (s.getCount() == n) {
                ships.delete(s);
            } else {
                s.setCount(s.getCount() - n);
            }
            ships.save(new MapFleetShip(part, code, n));
        });
        return List.of();
    }

    /** Une {@code other} a {@code fleet}: las dos paradas en el mismo sistema y del mismo dueño. */
    public List<String> merge(GamePlayer player, MapFleet fleet, MapFleet other) {
        if (!fleet.getOwner().getId().equals(player.getId()) || !other.getOwner().getId().equals(player.getId())) {
            return List.of("No es tu flota.");
        }
        if (fleet.getId().equals(other.getId())) {
            return List.of("Elige otra flota.");
        }
        if (fleet.moving() || other.moving() || !fleet.getSystem().getId().equals(other.getSystem().getId())) {
            return List.of("Solo se unen flotas paradas en el mismo sistema.");
        }
        for (MapFleetShip s : ships.findByFleetIdOrderByClassCode(other.getId())) {
            Optional<MapFleetShip> mine = ships.findByFleetIdAndClassCode(fleet.getId(), s.getClassCode());
            if (mine.isPresent()) {
                mine.get().setCount(mine.get().getCount() + s.getCount());
                mine.get().setHullDamage(Math.max(mine.get().getHullDamage(), s.getHullDamage()));
                ships.delete(s);
            } else {
                s.setFleet(fleet);
            }
        }
        fleets.delete(other);
        return List.of();
    }

    public List<String> stance(GamePlayer player, MapFleet fleet, FleetStance stance) {
        if (!fleet.getOwner().getId().equals(player.getId())) {
            return List.of("No es tu flota.");
        }
        fleet.setStance(stance);
        return List.of();
    }
}