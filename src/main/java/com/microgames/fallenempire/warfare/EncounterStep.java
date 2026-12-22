package com.microgames.fallenempire.warfare;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import com.microgames.fallenempire.fleet.FleetOrders;
import com.microgames.fallenempire.fleet.MapFleet;
import com.microgames.fallenempire.fleet.MapFleetRepository;
import com.microgames.fallenempire.game.engine.EmpireLog;
import com.microgames.fallenempire.game.engine.LogKind;
import com.microgames.fallenempire.game.engine.PulseContext;
import com.microgames.fallenempire.game.engine.PulseStage;
import com.microgames.fallenempire.game.engine.PulseStep;
import com.microgames.fallenempire.game.entities.GamePlayer;
import com.microgames.fallenempire.game.repository.GamePlayerRepository;
import com.microgames.fallenempire.map.StarSystem;
import com.microgames.fallenempire.warfare.rules.CombatShip;
import com.microgames.fallenempire.diplomacy.Diplomacy;
import com.microgames.fallenempire.diplomacy.rules.Relations;
import com.microgames.fallenempire.warfare.rules.EncounterRules;
import com.microgames.fallenempire.warfare.rules.Hostility;

/**
 * Etapa de encuentros y combate del pulso (docs/plan-colonias.md 7.1 y 7.2): abre un encuentro donde haya flotas
 * hostiles paradas en el mismo sistema, resuelve una ronda de combate automático en cada encuentro abierto
 * ({@link EncounterCombat}) y cierra los que ya no tienen flotas hostiles frente a frente; avisa a cada imperio en su
 * registro. Las defensas armadas de las colonias cuentan como presencia de su dueño (paso 7.4) y se reparan cuando
 * en su sistema no hay combate. Marca trabadas las flotas paradas frente a flotas hostiles y cumple las retiradas pendientes de las que ya
 * no lo están (paso 7.3). Los imperios protegidos (paz al empezar, novatos: {@link Shields}, paso 7.6) no cuentan:
 * ni abren encuentros ni combaten. El azar es el del pulso, en orden de encuentro.
 */
@Component
public class EncounterStep implements PulseStep {

    private final MapFleetRepository fleets;
    private final EncounterRepository encounters;
    private final EmpireLog log;
    private final GamePlayerRepository gamePlayers;
    private final EncounterCombat combat;
    private final CombatCatalog catalog;
    private final FleetOrders fleetOrders;
    private final ColonyDefenses defenses;
    private final Shields shields;
    private final Diplomacy diplomacy;

    /** Sin diplomacia: todos contra todos. */
    public EncounterStep(MapFleetRepository fleets, EncounterRepository encounters, EmpireLog log,
                         GamePlayerRepository gamePlayers, EncounterCombat combat, CombatCatalog catalog,
                         FleetOrders fleetOrders, ColonyDefenses defenses, Shields shields) {
        this(fleets, encounters, log, gamePlayers, combat, catalog, fleetOrders, defenses, shields,
                (game, now) -> Relations.freeForAll());
    }

    @Autowired
    public EncounterStep(MapFleetRepository fleets, EncounterRepository encounters, EmpireLog log,
                         GamePlayerRepository gamePlayers, EncounterCombat combat, CombatCatalog catalog,
                         FleetOrders fleetOrders, ColonyDefenses defenses, Shields shields, Diplomacy diplomacy) {
        this.diplomacy = diplomacy;
        this.shields = shields;
        this.defenses = defenses;
        this.fleetOrders = fleetOrders;
        this.gamePlayers = gamePlayers;
        this.fleets = fleets;
        this.encounters = encounters;
        this.log = log;
        this.combat = combat;
        this.catalog = catalog;
    }

    @Override
    public PulseStage stage() {
        return PulseStage.COMBAT;
    }

    @Override
    public String code() {
        return "encuentros";
    }

    @Override
    public void run(PulseContext context) {
        Map<String, CombatShip> ships = catalog.load();
        Set<Long> shielded = shields.shielded(context.game(), context.atGameSeconds());
        Relations relations = diplomacy.relations(context.game().getId(), context.atGameSeconds());
        Hostility hostility = relations::hostile;
        List<Encounter> open = sync(context, ships, shielded, hostility);
        // Donde se ha combatido en este pulso no se repara hasta el siguiente.
        Set<Long> fighting = new java.util.TreeSet<>();
        open.forEach(e -> fighting.add(e.getSystem().getId()));
        if (!open.isEmpty()) {
            Map<Long, List<MapFleet>> bySystem = stationaryBySystem(context, shielded);
            Map<Long, List<ColonyDefenses.Defense>> guards = defenses.bySystem(context.game().getId());
            for (Encounter e : open) {
                long system = e.getSystem().getId();
                Set<Long> sides = e.ownerIds();
                combat.round(context, e, bySystem.getOrDefault(system, List.of()).stream()
                                .filter(f -> sides.contains(f.getOwner().getId())).toList(),
                        guards.getOrDefault(system, List.of()).stream()
                                .filter(d -> !shielded.contains(d.colony().getOwner().getId())
                                        && sides.contains(d.colony().getOwner().getId())).toList(), ships, hostility);
            }
            open = sync(context, ships, shielded, hostility);
        }
        open.forEach(e -> fighting.add(e.getSystem().getId()));
        defenses.repair(defenses.bySystem(context.game().getId()), fighting);
        for (MapFleet f : fleets.findByGameIdOrderById(context.game().getId())) {
            if (!f.moving() && !f.isEngaged() && f.getRetreatSystemId() != null) {
                fleetOrders.retreatNow(context.game(), f, context.atGameSeconds());
            }
        }
    }

    private Map<Long, List<MapFleet>> stationaryBySystem(PulseContext context, Set<Long> shielded) {
        Map<Long, List<MapFleet>> out = new TreeMap<>();
        for (MapFleet f : fleets.findByGameIdOrderById(context.game().getId())) {
            if (!f.moving() && !shielded.contains(f.getOwner().getId())) {
                out.computeIfAbsent(f.getSystem().getId(), k -> new ArrayList<>()).add(f);
            }
        }
        return out;
    }

    /** Abre y cierra los encuentros según las flotas paradas; devuelve los abiertos, en orden de id. */
    private List<Encounter> sync(PulseContext context, Map<String, CombatShip> ships, Set<Long> shielded,
                                 Hostility hostility) {
        List<EncounterRules.Presence> presences = new ArrayList<>();
        Map<Long, StarSystem> systems = new HashMap<>();
        Map<Long, GamePlayer> players = new HashMap<>();
        Map<Long, List<MapFleet>> present = new HashMap<>();
        for (MapFleet f : fleets.findByGameIdOrderById(context.game().getId())) {
            if (!f.moving() && !shielded.contains(f.getOwner().getId())) {
                present.computeIfAbsent(f.getSystem().getId(), k -> new ArrayList<>()).add(f);
                presences.add(new EncounterRules.Presence(f.getSystem().getId(), f.getOwner().getId()));
                systems.put(f.getSystem().getId(), f.getSystem());
                players.put(f.getOwner().getId(), f.getOwner());
            }
        }
        for (List<ColonyDefenses.Defense> list : defenses.bySystem(context.game().getId()).values()) {
            for (ColonyDefenses.Defense d : list) {
                CombatShip ship = ships.get(d.classCode());
                if (d.units() > 0 && ship != null && ship.armed() && !shielded.contains(d.colony().getOwner().getId())) {
                    presences.add(new EncounterRules.Presence(d.systemId(), d.colony().getOwner().getId()));
                    systems.put(d.systemId(), d.colony().getPlanet().getSystem());
                    players.put(d.colony().getOwner().getId(), d.colony().getOwner());
                }
            }
        }
        Map<Long, Set<Long>> now = EncounterRules.encounters(presences, hostility);
        Map<Long, Encounter> open = new HashMap<>();
        for (Encounter e : encounters.findByGameIdOrderById(context.game().getId())) {
            if (e.open()) {
                open.put(e.getSystem().getId(), e);
            }
        }
        long at = context.atGameSeconds();
        List<Encounter> result = new ArrayList<>();
        for (Map.Entry<Long, Set<Long>> e : now.entrySet()) {
            Encounter current = open.remove(e.getKey());
            String owners = EncounterRules.format(e.getValue());
            if (current == null) {
                StarSystem system = systems.get(e.getKey());
                current = encounters.save(new Encounter(context.game(), system, at, owners));
                for (long owner : e.getValue()) {
                    log.add(context.game(), players.get(owner), at, LogKind.ALERT, "Flotas hostiles en " + system.getName(),
                            "Tus flotas y flotas ajenas coinciden en " + system.getName() + ".");
                }
            } else {
                current.setOwners(owners);
            }
            result.add(current);
        }
        for (Encounter ended : open.values()) {
            ended.end(at);
            present.getOrDefault(ended.getSystem().getId(), List.of()).forEach(f -> f.setCombatStartValue(0));
            for (long owner : ended.ownerIds()) {
                GamePlayer p = players.containsKey(owner) ? players.get(owner)
                        : gamePlayers.findById(owner).orElse(null);
                if (p != null) {
                    log.add(context.game(), p, at, LogKind.REPORT, "Fin del encuentro en " + ended.getSystem().getName(),
                            "Ya no hay flotas hostiles frente a las tuyas en " + ended.getSystem().getName()
                                    + rounds(ended.getRounds()) + ".");
                }
            }
        }
        for (MapFleet f : fleets.findByGameIdOrderById(context.game().getId())) {
            f.setEngaged(!f.moving() && now.getOrDefault(f.getSystem().getId(), Set.of()).contains(f.getOwner().getId())
                    && !shielded.contains(f.getOwner().getId()));
        }
        result.sort((a, b) -> Long.compare(a.getId() == null ? 0 : a.getId(), b.getId() == null ? 0 : b.getId()));
        return result;
    }

    private static String rounds(int n) {
        return n == 0 ? "" : n == 1 ? " (1 ronda de combate)" : " (" + n + " rondas de combate)";
    }
}
