package com.microgames.fallenempire.warfare;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import com.microgames.fallenempire.colony.Colony;
import com.microgames.fallenempire.colony.ColonyRepository;
import com.microgames.fallenempire.diplomacy.Diplomacy;
import com.microgames.fallenempire.diplomacy.rules.Relations;
import com.microgames.fallenempire.fleet.MapFleet;
import com.microgames.fallenempire.fleet.MapFleetRepository;
import com.microgames.fallenempire.fleet.MapFleetShipRepository;
import com.microgames.fallenempire.game.engine.EmpireLog;
import com.microgames.fallenempire.game.engine.LogKind;
import com.microgames.fallenempire.game.engine.PulseContext;
import com.microgames.fallenempire.game.engine.PulseStage;
import com.microgames.fallenempire.game.engine.PulseStep;
import com.microgames.fallenempire.game.entities.GamePlayer;
import com.microgames.fallenempire.warfare.rules.CombatShip;
import com.microgames.fallenempire.warfare.rules.ProtectionPolicy;
import com.microgames.fallenempire.warfare.rules.SiegeObjective;
import com.microgames.fallenempire.warfare.rules.SiegeObjectives;
import com.microgames.fallenempire.warfare.rules.SiegeRules;

/**
 * Asedios en el pulso (paso 7.5), justo después de los encuentros: anula las intenciones que ya no valen (la colonia
 * cambió, la flota perdió sus armas o la protección ya no lo permite) y marca qué colonias quedan bloqueadas
 * ({@link SiegeRules#blockaded}), avisando al empezar y al terminar cada bloqueo.
 */
@Component
public class SiegeStep implements PulseStep {

    private final MapFleetRepository fleets;
    private final MapFleetShipRepository ships;
    private final ColonyRepository colonies;
    private final ColonyDefenses defenses;
    private final CombatCatalog catalog;
    private final EmpireLog log;
    private final Shields shields;

    private final Diplomacy diplomacy;

    /** Sin diplomacia: todos contra todos. */
    public SiegeStep(MapFleetRepository fleets, MapFleetShipRepository ships, ColonyRepository colonies,
                     ColonyDefenses defenses, CombatCatalog catalog, EmpireLog log, Shields shields) {
        this(fleets, ships, colonies, defenses, catalog, log, shields, (game, now) -> Relations.freeForAll());
    }

    @Autowired
    public SiegeStep(MapFleetRepository fleets, MapFleetShipRepository ships, ColonyRepository colonies,
                     ColonyDefenses defenses, CombatCatalog catalog, EmpireLog log, Shields shields, Diplomacy diplomacy) {
        this.diplomacy = diplomacy;
        this.shields = shields;
        this.fleets = fleets;
        this.ships = ships;
        this.colonies = colonies;
        this.defenses = defenses;
        this.catalog = catalog;
        this.log = log;
    }

    @Override
    public PulseStage stage() {
        return PulseStage.COMBAT;
    }

    /** Detrás de «encuentros» en la misma etapa. */
    @Override
    public String code() {
        return "encuentros-asedio";
    }

    @Override
    public void run(PulseContext context) {
        long gameId = context.game().getId();
        Map<String, CombatShip> classes = catalog.load();
        ProtectionPolicy protection = SiegeOrders.protection(context.game());
        java.util.Set<Long> shielded = shields.shielded(context.game(), context.atGameSeconds());
        Relations relations = diplomacy.relations(gameId, context.atGameSeconds());
        Map<Long, Colony> byId = new TreeMap<>();
        colonies.findByGameIdOrderById(gameId).forEach(c -> byId.put(c.getId(), c));
        // Flotas armadas paradas, por sistema y dueño; y las que bloquean, por colonia.
        Map<Long, List<MapFleet>> armedBySystem = new HashMap<>();
        Map<Long, List<MapFleet>> besiegers = new TreeMap<>();
        for (MapFleet f : fleets.findByGameIdOrderById(gameId)) {
            if (f.moving()) {
                continue;
            }
            boolean armed = CombatCatalog.armed(ships.findByFleetIdOrderByClassCode(f.getId()), classes);
            if (armed) {
                armedBySystem.computeIfAbsent(f.getSystem().getId(), k -> new ArrayList<>()).add(f);
            }
            if (!f.besieging()) {
                continue;
            }
            Colony target = byId.get(f.getSiegeColonyId());
            Optional<SiegeObjective> objective = SiegeObjectives.REGISTRY.find(f.getSiegeObjective());
            boolean valid = target != null && objective.isPresent() && objective.get().ready() && armed
                    && protection.allows(objective.get()) && !shielded.contains(target.getOwner().getId())
                    && relations.hostile(f.getOwner().getId(), target.getOwner().getId())
                    && target.getPlanet().getSystem().getId().equals(f.getSystem().getId());
            if (!valid) {
                f.clearSiege();
                log.add(context.game(), f.getOwner(), context.atGameSeconds(), LogKind.REPORT,
                        f.getName() + " levanta el asedio", "La intención de asedio ya no se puede cumplir.");
            } else if (objective.get().effects().cutsTrade()) {
                besiegers.computeIfAbsent(target.getId(), k -> new ArrayList<>()).add(f);
            }
        }
        Map<Long, List<ColonyDefenses.Defense>> guards = defenses.bySystem(gameId);
        for (Colony c : byId.values()) {
            long system = c.getPlanet().getSystem().getId();
            Long owner = c.getOwner().getId();
            boolean defended = armedBySystem.getOrDefault(system, List.of()).stream()
                    .anyMatch(f -> f.getOwner().getId().equals(owner))
                    || guards.getOrDefault(system, List.of()).stream()
                    .anyMatch(d -> d.units() > 0 && d.colony().getOwner().getId().equals(owner)
                            && classes.containsKey(d.classCode()) && classes.get(d.classCode()).armed());
            List<MapFleet> by = besiegers.getOrDefault(c.getId(), List.of());
            boolean now = SiegeRules.blockaded(!by.isEmpty(), defended);
            if (now != c.isBlockaded()) {
                c.setBlockaded(now);
                announce(context, c, by, now);
            }
        }
    }

    private void announce(PulseContext context, Colony c, List<MapFleet> by, boolean started) {
        long at = context.atGameSeconds();
        if (started) {
            log.add(context.game(), c.getOwner(), at, LogKind.ALERT, c.getName() + " bloqueada",
                    "Flotas hostiles dominan su órbita: no entra ni sale mercancía por logística hasta que las "
                            + "expulses.");
            Map<Long, GamePlayer> owners = new TreeMap<>();
            by.forEach(f -> owners.put(f.getOwner().getId(), f.getOwner()));
            for (GamePlayer p : owners.values()) {
                log.add(context.game(), p, at, LogKind.REPORT, "Bloqueo de " + c.getName(),
                        "Tus flotas dominan su órbita: la colonia queda bloqueada.");
            }
        } else {
            log.add(context.game(), c.getOwner(), at, LogKind.REPORT, "Fin del bloqueo de " + c.getName(),
                    "Su órbita vuelve a estar libre.");
        }
    }
}