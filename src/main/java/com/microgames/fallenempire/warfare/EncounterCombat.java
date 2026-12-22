package com.microgames.fallenempire.warfare;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalLong;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;

import com.microgames.fallenempire.colony.ColonyBuilding;
import com.microgames.fallenempire.colony.ColonyRepository;
import com.microgames.fallenempire.fleet.FleetOrders;
import com.microgames.fallenempire.fleet.MapFleet;
import com.microgames.fallenempire.fleet.MapFleetRepository;
import com.microgames.fallenempire.fleet.MapFleetShip;
import com.microgames.fallenempire.fleet.MapFleetShipRepository;
import com.microgames.fallenempire.fleet.rules.Routes;
import com.microgames.fallenempire.game.engine.EmpireLog;
import com.microgames.fallenempire.game.engine.LogKind;
import com.microgames.fallenempire.game.engine.PulseContext;
import com.microgames.fallenempire.game.entities.GamePlayer;
import com.microgames.fallenempire.logistics.LogisticsOrderRepository;
import com.microgames.fallenempire.warfare.rules.AutoCombat;
import com.microgames.fallenempire.warfare.rules.BattleResolver;
import com.microgames.fallenempire.warfare.rules.BattleResolvers;
import com.microgames.fallenempire.warfare.rules.CombatShip;
import com.microgames.fallenempire.warfare.rules.CombatStack;
import com.microgames.fallenempire.warfare.rules.Hostility;
import com.microgames.fallenempire.warfare.rules.RetreatRules;

/**
 * Una ronda de combate automático en un encuentro (docs/plan-colonias.md 7.2): junta los grupos de naves de las flotas
 * paradas en el sistema y de las defensas de sus colonias (paso 7.4), aplica las retiradas de antes de la ronda, resuelve la ronda con la forma de resolver de la
 * partida, guarda bajas y daño, borra las flotas destruidas, retira las que su postura manda retirar y deja un informe
 * a cada imperio. Usa solo el azar del pulso.
 */
@Component
public class EncounterCombat {

    private final MapFleetRepository fleets;
    private final MapFleetShipRepository ships;
    private final FleetOrders fleetOrders;
    private final ColonyRepository colonies;
    private final LogisticsOrderRepository logistics;
    private final EmpireLog log;

    public EncounterCombat(MapFleetRepository fleets, MapFleetShipRepository ships, FleetOrders fleetOrders,
                           ColonyRepository colonies, LogisticsOrderRepository logistics, EmpireLog log) {
        this.fleets = fleets;
        this.ships = ships;
        this.fleetOrders = fleetOrders;
        this.colonies = colonies;
        this.logistics = logistics;
        this.log = log;
    }

    /** La forma de resolver de las partidas de colonias (de momento, siempre la automática). */
    static BattleResolver resolver() {
        return BattleResolvers.REGISTRY.find(BattleResolvers.AUTOMATIC).orElseThrow();
    }

    /** Lo que pasó a un imperio en la ronda, para su informe. */
    private static final class Outcome {
        final GamePlayer player;
        final Map<String, Integer> lost = new LinkedHashMap<>();
        final Map<String, Integer> killed = new LinkedHashMap<>();
        final List<String> notes = new ArrayList<>();

        Outcome(GamePlayer player) {
            this.player = player;
        }
    }

    /**
     * Resuelve una ronda del encuentro con las flotas paradas en su sistema. Devuelve si hubo ronda (no la hay si nadie
     * puede disparar a nadie).
     */
    public boolean round(PulseContext context, Encounter encounter, List<MapFleet> present,
                         List<ColonyDefenses.Defense> guards, Map<String, CombatShip> catalog) {
        return round(context, encounter, present, guards, catalog, Hostility.ALL);
    }

    /** Igual, con la diplomacia de la partida: solo combaten entre sí los hostiles. */
    public boolean round(PulseContext context, Encounter encounter, List<MapFleet> present,
                         List<ColonyDefenses.Defense> guards, Map<String, CombatShip> catalog, Hostility hostility) {
        List<MapFleet> order = present.stream().sorted((a, b) -> a.getId().compareTo(b.getId())).toList();
        List<CombatStack> stacks = new ArrayList<>();
        List<MapFleetShip> rows = new ArrayList<>();
        List<ColonyDefenses.Defense> defenses = new ArrayList<>();
        for (MapFleet f : order) {
            for (MapFleetShip row : ships.findByFleetIdOrderByClassCode(f.getId())) {
                CombatShip ship = catalog.get(row.getClassCode());
                if (ship != null && row.getCount() > 0) {
                    stacks.add(new CombatStack(f.getId(), f.getOwner().getId(), ship, row.getCount(),
                            row.getHullDamage()));
                    rows.add(row);
                    defenses.add(null);
                }
            }
        }
        for (ColonyDefenses.Defense d : guards) {
            CombatShip ship = catalog.get(d.classCode());
            if (ship != null && d.units() > 0) {
                stacks.add(new CombatStack(-d.building().getId(), d.colony().getOwner().getId(), ship, d.units(),
                        d.building().getDefenseDamage()));
                rows.add(null);
                defenses.add(d);
            }
        }
        if (!AutoCombat.canFight(stacks, hostility)) {
            for (MapFleet f : order) {
                if (f.getRetreatSystemId() != null) {
                    fleetOrders.retreatNow(context.game(), f, context.atGameSeconds());
                }
            }
            return false;
        }
        Map<Long, Outcome> outcomes = new TreeMap<>();
        order.forEach(f -> outcomes.computeIfAbsent(f.getOwner().getId(), k -> new Outcome(f.getOwner())));
        defenses.stream().filter(d -> d != null).forEach(d -> outcomes.computeIfAbsent(d.colony().getOwner().getId(),
                k -> new Outcome(d.colony().getOwner())));
        Set<Long> retreating = new TreeSet<>();
        Map<Long, Double> own = ownValues(stacks, false);
        Map<Long, Double> armed = ownValues(stacks, true);
        for (MapFleet f : order) {
            double value = fleetValue(stacks, f.getId());
            long owner = f.getOwner().getId();
            if (f.getCombatStartValue() <= 0) {
                f.setCombatStartValue(value);
                if (encounter.getRounds() > 0 && value > 0) {
                    reinforcement(outcomes, f);
                }
            }
            if (f.getRetreatSystemId() != null
                    || RetreatRules.beforeRound(f.getStance(), own.getOrDefault(owner, 0.0),
                            hostile(armed, owner, hostility))) {
                retreating.add(f.getId());
                stacks.stream().filter(s -> s.fleetId() == f.getId()).forEach(s -> s.setHoldFire(true));
            }
        }

        resolver().resolveRound(stacks, context.random(), hostility);
        encounter.addRound();

        for (int i = 0; i < stacks.size(); i++) {
            CombatStack s = stacks.get(i);
            MapFleetShip row = rows.get(i);
            if (s.lost() > 0) {
                outcomes.get(s.ownerId()).lost.merge(s.ship().name(), s.lost(), Integer::sum);
                outcomes.forEach((owner, o) -> {
                    if (hostility.hostile(owner, s.ownerId())) {
                        o.killed.merge(s.ship().name(), s.lost(), Integer::sum);
                    }
                });
            }
            if (row == null) {
                ColonyBuilding b = defenses.get(i).building();
                b.setDefenseLost(b.getDefenseLost() + s.lost());
                b.setDefenseDamage(s.damage());
            } else if (s.count() == 0) {
                ships.delete(row);
            } else {
                row.setCount(s.count());
                row.setHullDamage(s.damage());
            }
        }

        own = ownValues(stacks, false);
        armed = ownValues(stacks, true);
        Map<Long, List<Routes.Edge>> graph = null;
        for (MapFleet f : order) {
            Outcome o = outcomes.get(f.getOwner().getId());
            double value = fleetValue(stacks, f.getId());
            boolean fought = stacks.stream().anyMatch(s -> s.fleetId() == f.getId());
            if (fought && stacks.stream().noneMatch(s -> s.fleetId() == f.getId() && s.alive())) {
                logistics.findByFleetId(f.getId()).ifPresent(l -> l.setFleet(null));
                fleets.delete(f);
                o.notes.add(f.getName() + " ha sido destruida.");
                continue;
            }
            long owner = f.getOwner().getId();
            if (!retreating.contains(f.getId()) && RetreatRules.afterRound(f.getStance(), f.getCombatStartValue(),
                    value, own.getOrDefault(owner, 0.0), hostile(armed, owner, hostility))) {
                retreating.add(f.getId());
            }
            if (f.getRetreatSystemId() != null) {
                List<String> errors = fleetOrders.retreatNow(context.game(), f, context.atGameSeconds());
                o.notes.add(errors.isEmpty() ? f.getName() + " se retira por orden."
                        : f.getName() + " no puede retirarse: " + String.join(" ", errors));
            } else if (retreating.contains(f.getId())) {
                if (graph == null) {
                    graph = fleetOrders.graph(context.game());
                }
                o.notes.add(retreat(context, f, graph));
            }
        }
        String place = encounter.getSystem().getName();
        for (Outcome o : outcomes.values()) {
            log.add(context.game(), o.player, context.atGameSeconds(), o.lost.isEmpty() ? LogKind.REPORT : LogKind.ALERT,
                    "Combate en " + place + " · ronda " + encounter.getRounds(), report(o));
        }
        return true;
    }

    /** Retira la flota hacia el sistema propio más cercano; devuelve la línea del informe. */
    private String retreat(PulseContext context, MapFleet f, Map<Long, List<Routes.Edge>> graph) {
        Set<Long> ownSystems = colonies.findByOwnerIdOrderById(f.getOwner().getId()).stream()
                .map(c -> c.getPlanet().getSystem().getId()).collect(Collectors.toCollection(TreeSet::new));
        OptionalLong target = RetreatRules.destination(graph, f.getSystem().getId(), ownSystems);
        if (target.isEmpty()) {
            return f.getName() + " no tiene por dónde retirarse.";
        }
        List<String> errors = fleetOrders.move(context.game(), f.getOwner(), f, target.getAsLong(),
                context.atGameSeconds());
        if (!errors.isEmpty()) {
            return f.getName() + " no puede retirarse: " + String.join(" ", errors);
        }
        f.setCombatStartValue(0);
        f.setEngaged(false);
        return f.getName() + " se retira (" + f.getStance().getLabel().toLowerCase() + ").";
    }

    /** Una flota que llega a un combate ya empezado: se avisa a su imperio y a los demás. */
    private static void reinforcement(Map<Long, Outcome> outcomes, MapFleet f) {
        outcomes.forEach((owner, o) -> o.notes.add(owner.equals(f.getOwner().getId())
                ? f.getName() + " se une al combate."
                : "Llegan refuerzos enemigos: " + f.getName() + "."));
    }

    private static String report(Outcome o) {
        StringBuilder b = new StringBuilder();
        b.append(o.lost.isEmpty() ? "Sin pérdidas propias." : "Tus pérdidas: " + list(o.lost) + ".");
        if (!o.killed.isEmpty()) {
            b.append(" Pérdidas enemigas: ").append(list(o.killed)).append('.');
        }
        o.notes.forEach(n -> b.append(' ').append(n));
        return b.toString();
    }

    private static String list(Map<String, Integer> byName) {
        return byName.entrySet().stream().map(e -> e.getValue() + " " + e.getKey()).collect(Collectors.joining(", "));
    }

    /** Valor de las naves de cada imperio (solo las armadas, si {@code armedOnly}). */
    static Map<Long, Double> ownValues(List<CombatStack> stacks, boolean armedOnly) {
        Map<Long, Double> out = new TreeMap<>();
        for (CombatStack s : stacks) {
            if (s.alive() && (!armedOnly || s.ship().armed())) {
                out.merge(s.ownerId(), s.value(), Double::sum);
            }
        }
        return out;
    }

    /** Valor armado hostil a un imperio: el de los que se combaten con él. */
    static double hostile(Map<Long, Double> armed, long owner, Hostility hostility) {
        return armed.entrySet().stream().filter(e -> hostility.hostile(e.getKey(), owner))
                .mapToDouble(Map.Entry::getValue).sum();
    }

    private static double fleetValue(List<CombatStack> stacks, long fleetId) {
        return stacks.stream().filter(s -> s.fleetId() == fleetId).mapToDouble(CombatStack::value).sum();
    }
}
