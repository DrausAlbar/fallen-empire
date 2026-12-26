package com.microgames.fallenempire.colony.view;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.microgames.fallenempire.colony.Colony;
import com.microgames.fallenempire.colony.ColonyRepository;
import com.microgames.fallenempire.diplomacy.Diplomacy;
import com.microgames.fallenempire.diplomacy.rules.Relations;
import com.microgames.fallenempire.economy.catalog.Resource;
import com.microgames.fallenempire.economy.catalog.ResourceRepository;
import com.microgames.fallenempire.fleet.MapFleet;
import com.microgames.fallenempire.fleet.MapFleetRepository;
import com.microgames.fallenempire.fleet.MapFleetShip;
import com.microgames.fallenempire.fleet.MapFleetShipRepository;
import com.microgames.fallenempire.fleet.rules.Routes;
import com.microgames.fallenempire.game.engine.EmpireLog;
import com.microgames.fallenempire.game.entities.Game;
import com.microgames.fallenempire.game.rules.ImperialCalendar;
import com.microgames.fallenempire.logistics.LogisticsOrder;
import com.microgames.fallenempire.logistics.LogisticsOrderRepository;
import com.microgames.fallenempire.logistics.rules.LogisticsRules;
import com.microgames.fallenempire.map.Galaxy;
import com.microgames.fallenempire.map.GalaxyRepository;
import com.microgames.fallenempire.map.HyperlaneRepository;
import com.microgames.fallenempire.map.MapControl;
import com.microgames.fallenempire.map.StarSystem;
import com.microgames.fallenempire.map.StarSystemRepository;
import com.microgames.fallenempire.warfare.ColonyDefenses;
import com.microgames.fallenempire.warfare.Encounter;
import com.microgames.fallenempire.warfare.EncounterRepository;
import com.microgames.fallenempire.warfare.SiegeOrders;
import com.microgames.fallenempire.warfare.rules.ProtectionPolicy;
import com.microgames.fallenempire.warfare.rules.SiegeObjective;
import com.microgames.fallenempire.warfare.rules.SiegeObjectives;
import com.microgames.fallenempire.warfare.view.SiegeViewService;

/**
 * Página Resumen ({@link SummaryView}): lo que pide atención en todo el dominio. Combates y ataques salen de los
 * encuentros abiertos, las flotas hostiles que viajan hacia un sistema con colonia tuya (como en el mapa: una flota
 * que va a un sistema que ves) y los asedios declarados (tuyos y contra tus colonias); comercio y rutas, de las órdenes
 * logísticas. Cada sección en su función; {@link #page} da la que se pide.
 */
@Service
public class SummaryViewService {

    /** Quien no tiene nombre conocido (un dueño que ya no está en la partida). */
    static final String UNKNOWN_OWNER = "otro jugador";
    /** Cumplimiento a partir del cual una orden ha cumplido su cupo del ciclo (en %). */
    static final int FULFILLED_PERCENT = 100;

    private final DomainFrameService frames;
    private final ColonyRepository colonies;
    private final MapFleetRepository fleets;
    private final MapFleetShipRepository ships;
    private final EncounterRepository encounters;
    private final LogisticsOrderRepository logistics;
    private final ResourceRepository resources;
    private final GalaxyRepository galaxies;
    private final StarSystemRepository systems;
    private final HyperlaneRepository lanes;
    private final MapControl control;
    private final Diplomacy diplomacy;
    private final ColonyDefenses defenses;
    private final SiegeViewService sieges;
    private final DomainSides sides;
    private final EmpireLog log;

    public SummaryViewService(DomainFrameService frames, ColonyRepository colonies, MapFleetRepository fleets,
                              MapFleetShipRepository ships, EncounterRepository encounters,
                              LogisticsOrderRepository logistics, ResourceRepository resources,
                              GalaxyRepository galaxies, StarSystemRepository systems, HyperlaneRepository lanes,
                              MapControl control, Diplomacy diplomacy, ColonyDefenses defenses,
                              SiegeViewService sieges, DomainSides sides, EmpireLog log) {
        this.sides = sides;
        this.log = log;
        this.frames = frames;
        this.colonies = colonies;
        this.fleets = fleets;
        this.ships = ships;
        this.encounters = encounters;
        this.logistics = logistics;
        this.resources = resources;
        this.galaxies = galaxies;
        this.systems = systems;
        this.lanes = lanes;
        this.control = control;
        this.diplomacy = diplomacy;
        this.defenses = defenses;
        this.sieges = sieges;
    }

    /** Lo que se sabe de la partida para las tarjetas de combate (se lee una vez por página). */
    private record Known(long gameId, long me, long now, Map<Long, String> names, Map<Long, String> alliances,
                         List<MapFleet> fleets, Map<Long, Colony> colonies, Map<Long, Integer> shipCounts) {

        String name(long owner) {
            return names.getOrDefault(owner, UNKNOWN_OWNER);
        }

        String alliance(long owner) {
            return alliances.getOrDefault(owner, "");
        }

        boolean mine(MapFleet f) {
            return f.getOwner().getId() == me;
        }
    }

    /**
     * Una sección del Resumen del jugador, o vacío si no tiene dominio en la partida. Los combates se calculan siempre:
     * la barra lateral dice cuántos hay.
     */
    @Transactional(readOnly = true)
    public Optional<SummaryView.Page> page(long gameId, long userId, DomainSides.SummarySection section) {
        Optional<DomainFrameService.Owner> owner = frames.owner(gameId, userId);
        if (owner.isEmpty()) {
            return Optional.empty();
        }
        DomainFrameService.Owner o = owner.get();
        Known k = known(o, userId);
        SummaryView.Combat combat = combat(o.game(), k, userId);
        DomainFrame frame = frames.general(o, DomainNav.Page.SUMMARY,
                sides.summary(o, section, log.unseen(o.player()), combat.count()));
        return Optional.of(new SummaryView.Page(frame, section, combat,
                section == DomainSides.SummarySection.TRADE ? trade(k) : null));
    }

    private Known known(DomainFrameService.Owner o, long userId) {
        Game g = o.game();
        long gameId = g.getId();
        Map<Long, Colony> byId = new HashMap<>();
        colonies.findByGameIdOrderById(gameId).forEach(c -> byId.put(c.getId(), c));
        List<MapFleet> all = fleets.findByGameIdOrderById(gameId);
        Map<Long, Integer> counts = new HashMap<>();
        for (MapFleet f : all) {
            counts.put(f.getId(), ships.findByFleetIdOrderByClassCode(f.getId()).stream()
                    .mapToInt(MapFleetShip::getCount).sum());
        }
        return new Known(gameId, o.player().getId(), g.currentGameSeconds(Instant.now()),
                control.owners(gameId, userId).names(), frames.alliances(g), all, byId, counts);
    }

    // ---------- Combates y ataques ----------

    private SummaryView.Combat combat(Game g, Known k, long userId) {
        Relations relations = diplomacy.relations(k.gameId(), k.now());
        List<SummaryView.Alert> fights = encounters(k);
        List<SummaryView.Alert> besieged = siegesOnMe(k);
        List<SummaryView.Alert> incoming = incoming(g, k, relations);
        List<SummaryView.Alert> mySieges = mySieges(k);
        List<SummaryView.Alert> alerts = new ArrayList<>();
        alerts.addAll(fights);
        alerts.addAll(besieged);
        alerts.addAll(incoming);
        alerts.addAll(mySieges);
        return new SummaryView.Combat(combatFigures(fights.size(), besieged.size(), incoming.size(), mySieges.size()),
                sieges.shieldNote(k.gameId(), userId), alerts);
    }

    /** Las cifras de la cabecera: solo las que no son cero. Pura. */
    static List<ColoniesView.Figure> combatFigures(int fights, int besieged, int incoming, int mySieges) {
        List<ColoniesView.Figure> out = new ArrayList<>();
        figure(out, fights, "combate en curso", "combates en curso");
        figure(out, besieged, "asedio a tus colonias", "asedios a tus colonias");
        figure(out, incoming, "ataque en camino", "ataques en camino");
        figure(out, mySieges, "asedio tuyo", "asedios tuyos");
        return out;
    }

    private static void figure(List<ColoniesView.Figure> out, int n, String singular, String plural) {
        if (n > 0) {
            out.add(new ColoniesView.Figure(DomainText.number(n), n == 1 ? singular : plural));
        }
    }

    /** Un combate por cada encuentro abierto en el que está el jugador. */
    private List<SummaryView.Alert> encounters(Known k) {
        List<SummaryView.Alert> out = new ArrayList<>();
        for (Encounter e : encounters.findByGameIdOrderById(k.gameId())) {
            if (!e.open() || !e.ownerIds().contains(k.me())) {
                continue;
            }
            StarSystem s = e.getSystem();
            List<MapFleet> here = k.fleets().stream()
                    .filter(f -> !f.moving() && f.getSystem().getId().equals(s.getId())).toList();
            List<MapFleet> own = here.stream().filter(k::mine).toList();
            Map<Long, Integer> enemyShips = new LinkedHashMap<>();
            here.stream().filter(f -> !k.mine(f))
                    .forEach(f -> enemyShips.merge(f.getOwner().getId(), k.shipCounts().get(f.getId()), Integer::sum));
            List<SummaryView.Datum> data = new ArrayList<>();
            data.add(SummaryView.Datum.of(own.size() == 1 ? "Tu flota:" : "Tus flotas:", fleetList(own, k)));
            data.add(enemies(enemyShips, k));
            data.add(SummaryView.Datum.of("Postura:", stances(own)));
            data.add(SummaryView.Datum.pending("Fuerzas:"));
            out.add(new SummaryView.Alert(SummaryView.DANGER, "Combate en " + s.getName(), "En combate",
                    place(s) + " · " + rounds(e.getRounds()),
                    since(k.now() - e.getStartedAtGameSeconds()),
                    data, "", List.of(fleetsAction(k, true))));
        }
        return out;
    }

    /** "Contra: Berto (6 naves)", con su alianza si es uno solo; los varios, separados por comas. */
    private static SummaryView.Datum enemies(Map<Long, Integer> enemyShips, Known k) {
        if (enemyShips.isEmpty()) {
            return SummaryView.Datum.of("Contra:", "defensas de la colonia");
        }
        List<String> parts = new ArrayList<>();
        enemyShips.forEach((owner, n) -> parts.add(k.name(owner) + " (" + ships(n) + ")"));
        String alliance = enemyShips.size() == 1 ? k.alliance(enemyShips.keySet().iterator().next()) : "";
        return SummaryView.Datum.rival("Contra:", String.join(", ", parts), alliance);
    }

    /** Asedios declarados contra colonias del jugador. */
    private List<SummaryView.Alert> siegesOnMe(Known k) {
        List<SummaryView.Alert> out = new ArrayList<>();
        for (MapFleet f : k.fleets()) {
            Colony target = f.besieging() && !f.moving() ? k.colonies().get(f.getSiegeColonyId()) : null;
            if (target == null || k.mine(f) || target.getOwner().getId() != k.me()) {
                continue;
            }
            long owner = f.getOwner().getId();
            StarSystem s = target.getPlanet().getSystem();
            List<SummaryView.Datum> data = List.of(
                    SummaryView.Datum.rival("Atacante:", k.name(owner), k.alliance(owner)),
                    SummaryView.Datum.of("Objetivo:", objectiveName(f.getSiegeObjective())),
                    SummaryView.Datum.of("Fuerza:", ships(k.shipCounts().get(f.getId()))),
                    SummaryView.Datum.of("Estado:", target.isBlockaded() ? "Bloqueada: no entra ni sale mercancía"
                            : "Sin bloquear: aún defiendes la órbita"));
            out.add(new SummaryView.Alert(SummaryView.DANGER, "Asedio a " + target.getName(), "Te asedian",
                    target.getPlanet().getName() + " · " + place(s), "", data, "",
                    List.of(colonyAction(k, target), fleetsAction(k, false))));
        }
        return out;
    }

    /**
     * Flotas hostiles que viajan hacia un sistema con colonia del jugador (su siguiente salto: lo que se ve desde el
     * sistema, como en el mapa). Su intención no se sabe hasta que declaran un asedio.
     */
    private List<SummaryView.Alert> incoming(Game g, Known k, Relations relations) {
        Map<Long, List<Colony>> mineBySystem = new HashMap<>();
        k.colonies().values().stream().filter(c -> c.getOwner().getId() == k.me())
                .sorted(Comparator.comparing(Colony::getId))
                .forEach(c -> mineBySystem.computeIfAbsent(c.getPlanet().getSystem().getId(),
                        x -> new ArrayList<>()).add(c));
        List<MapFleet> coming = k.fleets().stream().filter(f -> f.moving() && !k.mine(f)
                && mineBySystem.containsKey(f.getNextSystem().getId())
                && relations.hostile(k.me(), f.getOwner().getId())).toList();
        if (coming.isEmpty()) {
            return List.of();
        }
        Map<Long, List<ColonyDefenses.Defense>> defended = defenses.bySystem(k.gameId());
        String allowed = allowedObjectives(SiegeOrders.protection(g));
        List<SummaryView.Alert> out = new ArrayList<>();
        for (MapFleet f : coming) {
            StarSystem s = f.getNextSystem();
            long owner = f.getOwner().getId();
            List<Colony> targets = mineBySystem.get(s.getId());
            int units = defended.getOrDefault(s.getId(), List.of()).stream()
                    .filter(d -> d.colony().getOwner().getId() == k.me())
                    .mapToInt(ColonyDefenses.Defense::units).sum();
            List<SummaryView.Datum> data = List.of(
                    SummaryView.Datum.rival("Dueño:", k.name(owner), k.alliance(owner)),
                    SummaryView.Datum.of("Fuerza:", ships(k.shipCounts().get(f.getId()))),
                    SummaryView.Datum.pending("Intención:"),
                    SummaryView.Datum.of("Defensas:", units > 0 ? DomainText.count(units, "unidad en servicio",
                            "unidades en servicio") : "Sin defensas en servicio"));
            out.add(new SummaryView.Alert(SummaryView.WARNING, "Flota hostil hacia " + s.getName(),
                    "Ataque en camino", place(s) + " · " + colonyNames(targets),
                    "Llega en " + ImperialCalendar.duration(Math.max(0, f.getLegEndAtGameSeconds() - k.now())), data,
                    allowed.isEmpty() ? "" : "Al llegar puede declarar: " + allowed + ".",
                    List.of(new SummaryView.Action("Ver el mapa", "/games/" + k.gameId() + "/map", true))));
        }
        return out;
    }

    /** Los asedios que tiene declarados el jugador con sus flotas paradas. */
    private List<SummaryView.Alert> mySieges(Known k) {
        List<SummaryView.Alert> out = new ArrayList<>();
        for (MapFleet f : k.fleets()) {
            if (!k.mine(f) || f.moving() || !f.besieging()) {
                continue;
            }
            Colony target = k.colonies().get(f.getSiegeColonyId());
            String name = target == null ? "una colonia perdida" : target.getName();
            String where = target == null ? place(f.getSystem())
                    : "Colonia de " + k.name(target.getOwner().getId()) + " · " + place(target.getPlanet().getSystem());
            List<SummaryView.Datum> data = List.of(
                    SummaryView.Datum.of("Tu flota:", fleetList(List.of(f), k)),
                    SummaryView.Datum.of("Objetivo:", objectiveName(f.getSiegeObjective())),
                    SummaryView.Datum.of("Estado:", target != null && target.isBlockaded() ? "Bloqueo efectivo"
                            : "Sin efecto: el dueño aún defiende la órbita"));
            out.add(new SummaryView.Alert(SummaryView.INFO, "Asedio de " + name, "Asedio tuyo", where, "", data, "",
                    List.of(fleetsAction(k, true))));
        }
        return out;
    }

    /** "Sistema Vela · Sector Ardent". */
    static String place(StarSystem s) {
        return "Sistema " + s.getName() + " · Sector " + s.getSector().getName();
    }

    /** "Desde hace 3 jornadas"; recién empezado, "Acaba de empezar". Pura. */
    static String since(long seconds) {
        return seconds <= 0 ? "Acaba de empezar" : "Desde hace " + ImperialCalendar.duration(seconds);
    }

    /** "ronda 14"; antes de la primera, "primera ronda". Pura. */
    static String rounds(int rounds) {
        return rounds <= 0 ? "primera ronda" : "ronda " + rounds;
    }

    /** "6 naves". Pura. */
    static String ships(Integer n) {
        return DomainText.count(n == null ? 0 : n, "nave", "naves");
    }

    /** "1.ª Flota (9 naves), Escolta (3 naves)" o "—" si no hay. */
    private static String fleetList(List<MapFleet> list, Known k) {
        if (list.isEmpty()) {
            return "—";
        }
        return String.join(", ", list.stream()
                .map(f -> f.getName() + " (" + ships(k.shipCounts().get(f.getId())) + ")").toList());
    }

    /** Las posturas de las flotas, sin repetir. */
    private static String stances(List<MapFleet> list) {
        Set<String> out = new LinkedHashSet<>();
        list.forEach(f -> out.add(f.getStance().getLabel()));
        return out.isEmpty() ? "—" : String.join(", ", out);
    }

    /** "tu colonia Vela III" o "tus colonias Vela III, Vela IV". Pura. */
    static String colonyNames(List<Colony> list) {
        String names = String.join(", ", list.stream().map(Colony::getName).toList());
        return (list.size() == 1 ? "tu colonia " : "tus colonias ") + names;
    }

    private static String objectiveName(String code) {
        return SiegeObjectives.REGISTRY.find(code).map(SiegeObjective::name).orElse(code);
    }

    /** Los objetivos de asedio que ya existen y permite la protección de la partida, en minúscula: "bloquear". */
    static String allowedObjectives(ProtectionPolicy protection) {
        return String.join(", ", SiegeObjectives.REGISTRY.all().stream()
                .filter(o -> o.ready() && protection.allows(o)).map(o -> o.name().toLowerCase()).toList());
    }

    private static SummaryView.Action fleetsAction(Known k, boolean main) {
        return new SummaryView.Action("Ver flotas", "/games/" + k.gameId() + "/fleets", main);
    }

    private static SummaryView.Action colonyAction(Known k, Colony c) {
        return new SummaryView.Action("Ver colonia", "/games/" + k.gameId() + "/colonies/" + c.getId(), true);
    }

    // ---------- Comercio y rutas ----------

    private SummaryView.Trade trade(Known k) {
        List<LogisticsOrder> orders = logistics.findByOwnerIdOrderById(k.me());
        if (orders.isEmpty()) {
            return new SummaryView.Trade(tradeFigures(List.of()), List.of());
        }
        Map<String, Resource> byCode = new HashMap<>();
        resources.findAll().forEach(r -> byCode.put(r.getCode(), r));
        Optional<Galaxy> galaxy = galaxies.findByGameId(k.gameId());
        Map<Long, String> systemNames = new HashMap<>();
        Map<Long, List<Routes.Edge>> graph = Map.of();
        if (galaxy.isPresent()) {
            systems.findByGalaxyIdOrderById(galaxy.get().getId()).forEach(s -> systemNames.put(s.getId(), s.getName()));
            graph = GalaxyMapService.graph(lanes.findByGalaxyIdOrderById(galaxy.get().getId()));
        }
        List<SummaryView.RouteRow> rows = new ArrayList<>();
        for (LogisticsOrder order : orders) {
            rows.add(routeRow(order, byCode.get(order.getResourceCode()), graph, systemNames));
        }
        return new SummaryView.Trade(tradeFigures(orders), rows);
    }

    /** Flotas de carga (y cuántas viajan), órdenes (y cuántas en pausa) y cumplimiento medio de las activas. */
    static List<ColoniesView.Figure> tradeFigures(List<LogisticsOrder> orders) {
        Map<Long, MapFleet> carriers = new LinkedHashMap<>();
        orders.stream().filter(o -> o.getFleet() != null).forEach(o -> carriers.put(o.getFleet().getId(), o.getFleet()));
        long moving = carriers.values().stream().filter(MapFleet::moving).count();
        long paused = orders.stream().filter(LogisticsOrder::isPaused).count();
        List<ColoniesView.Figure> out = new ArrayList<>();
        out.add(new ColoniesView.Figure(DomainText.number(carriers.size()),
                (carriers.size() == 1 ? "flota de carga" : "flotas de carga")
                        + (moving > 0 ? " (" + DomainText.number(moving) + " en ruta)" : "")));
        out.add(new ColoniesView.Figure(DomainText.number(orders.size()),
                (orders.size() == 1 ? "orden logística" : "órdenes logísticas")
                        + (paused > 0 ? " (" + DomainText.number(paused) + " en pausa)" : "")));
        List<LogisticsOrder> active = orders.stream().filter(o -> !o.isPaused()).toList();
        if (!active.isEmpty()) {
            long mean = Math.round(active.stream().mapToInt(SummaryViewService::percent).average().orElse(0));
            out.add(new ColoniesView.Figure(mean + " %", "de cumplimiento medio"));
        }
        return out;
    }

    /** Lo entregado en el ciclo frente al cupo, de 0 a 100. */
    static int percent(LogisticsOrder o) {
        double f = LogisticsRules.fulfillment(o.getDelivered(), o.getPerCycle());
        return (int) Math.round(Math.max(0, Math.min(1, f)) * 100);
    }

    private static SummaryView.RouteRow routeRow(LogisticsOrder o, Resource resource,
                                                 Map<Long, List<Routes.Edge>> graph, Map<Long, String> systemNames) {
        long from = o.getOrigin().getPlanet().getSystem().getId();
        long to = o.getDestination().getPlanet().getSystem().getId();
        String path = from == to ? "Dentro de " + systemNames.getOrDefault(from, "")
                : path(from, Routes.shortestPath(graph, from, to), systemNames);
        int percent = percent(o);
        String tone = "";
        String reason = "";
        if (o.isPaused()) {
            reason = "En pausa";
        } else if (o.getStatus() != null && o.getStatus().isFailing()) {
            tone = SummaryView.DANGER;
            reason = o.getStatus().getLabel();
        } else if (percent >= FULFILLED_PERCENT) {
            tone = SummaryView.OK;
        }
        String unit = resource == null ? "u" : DomainText.unit(resource.getUnit());
        return new SummaryView.RouteRow(o.getResourceCode(),
                resource == null ? o.getResourceCode() : resource.getName(), o.getOrigin().getName(), o.getDestination().getName(), path,
                DomainText.number(Math.round(o.getPerCycle())) + " " + unit, percent, tone, reason,
                o.getFleet() == null ? "—" : o.getFleet().getName());
    }

    /** "Vela → Kesra → Ilyra · 2 saltos"; sin camino, "Sin ruta". Pura. */
    static String path(long from, List<Long> steps, Map<Long, String> systemNames) {
        if (steps.isEmpty()) {
            return "Sin ruta";
        }
        List<String> names = new ArrayList<>();
        names.add(systemNames.getOrDefault(from, "?"));
        steps.forEach(id -> names.add(systemNames.getOrDefault(id, "?")));
        return String.join(" → ", names) + " · " + DomainText.count(steps.size(), "salto", "saltos");
    }
}
