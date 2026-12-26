package com.microgames.fallenempire.victory;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.TreeMap;

import org.springframework.stereotype.Component;

import com.microgames.fallenempire.battle.entities.ShipClass;
import com.microgames.fallenempire.colony.Colony;
import com.microgames.fallenempire.colony.ColonyBuilding;
import com.microgames.fallenempire.colony.ColonyBuildingRepository;
import com.microgames.fallenempire.colony.ColonyRepository;
import com.microgames.fallenempire.colony.SystemBase;
import com.microgames.fallenempire.colony.SystemBaseRepository;
import com.microgames.fallenempire.fleet.FleetShipClassRepository;
import com.microgames.fallenempire.fleet.MapFleet;
import com.microgames.fallenempire.fleet.MapFleetRepository;
import com.microgames.fallenempire.fleet.MapFleetShip;
import com.microgames.fallenempire.fleet.MapFleetShipRepository;
import com.microgames.fallenempire.fleet.ShipCosts;
import com.microgames.fallenempire.game.engine.EmpireLog;
import com.microgames.fallenempire.game.engine.LogKind;
import com.microgames.fallenempire.game.engine.PulseContext;
import com.microgames.fallenempire.game.engine.PulseStage;
import com.microgames.fallenempire.game.engine.PulseStep;
import com.microgames.fallenempire.game.entities.GamePlayer;
import com.microgames.fallenempire.game.repository.GamePlayerRepository;
import com.microgames.fallenempire.map.Galaxy;
import com.microgames.fallenempire.map.GalaxyRepository;
import com.microgames.fallenempire.map.Sector;
import com.microgames.fallenempire.map.SectorRepository;
import com.microgames.fallenempire.map.StarSystem;
import com.microgames.fallenempire.map.StarSystemRepository;
import com.microgames.fallenempire.map.catalog.SectorRole;
import com.microgames.fallenempire.victory.rules.ControlRules;

/**
 * Control en el pulso (paso 9.2, {@link ControlRules}): suma el poder político de cada jugador en cada sistema, marca
 * quién controla cada sistema y quién domina cada sector, y avisa al ganar o perder un sector. El núcleo imperial y las
 * zonas de facción no se dominan.
 */
@Component
public class ControlStep implements PulseStep {

    private final GalaxyRepository galaxies;
    private final SectorRepository sectors;
    private final StarSystemRepository systems;
    private final ColonyRepository colonies;
    private final ColonyBuildingRepository buildings;
    private final SystemBaseRepository bases;
    private final MapFleetRepository fleets;
    private final MapFleetShipRepository ships;
    private final FleetShipClassRepository classes;
    private final GamePlayerRepository players;
    private final EmpireLog log;

    public ControlStep(GalaxyRepository galaxies, SectorRepository sectors, StarSystemRepository systems,
                       ColonyRepository colonies, ColonyBuildingRepository buildings, SystemBaseRepository bases,
                       MapFleetRepository fleets, MapFleetShipRepository ships, FleetShipClassRepository classes,
                       GamePlayerRepository players, EmpireLog log) {
        this.galaxies = galaxies;
        this.sectors = sectors;
        this.systems = systems;
        this.colonies = colonies;
        this.buildings = buildings;
        this.bases = bases;
        this.fleets = fleets;
        this.ships = ships;
        this.classes = classes;
        this.players = players;
        this.log = log;
    }

    @Override
    public PulseStage stage() {
        return PulseStage.CONTROL;
    }

    @Override
    public String code() {
        return "control";
    }

    @Override
    public void run(PulseContext context) {
        long gameId = context.game().getId();
        Optional<Galaxy> galaxy = galaxies.findByGameId(gameId);
        if (galaxy.isEmpty()) {
            return;
        }
        Map<Long, Map<Long, Double>> power = power(gameId);
        Map<Long, Map<Long, Double>> bySector = new TreeMap<>();
        for (StarSystem s : systems.findByGalaxyIdOrderById(galaxy.get().getId())) {
            Map<Long, Double> here = power.getOrDefault(s.getId(), Map.of());
            s.setControllerId(ControlRules.leader(new TreeMap<>(here)));
            Map<Long, Double> sector = bySector.computeIfAbsent(s.getSector().getId(), k -> new TreeMap<>());
            here.forEach((player, p) -> sector.merge(player, p, Double::sum));
        }
        for (Sector sector : sectors.findByGalaxyIdOrderById(galaxy.get().getId())) {
            boolean npc = sector.getRole() == SectorRole.IMPERIAL_CORE || sector.getRole() == SectorRole.FACTION_ZONE;
            Long now = npc ? null : ControlRules.majority(bySector.getOrDefault(sector.getId(), Map.of()));
            Long before = sector.getControllerId();
            if (!Objects.equals(before, now)) {
                sector.setControllerId(now);
                announce(context, sector, before, now);
            }
        }
    }

    /**
     * Poder político por sistema y jugador ({@code GamePlayer}): sistema → jugador → poder. Lo usan también las
     * vistas de la web de colonias (poder del jugador en cada sector).
     */
    public Map<Long, Map<Long, Double>> power(long gameId) {
        Map<Long, Map<Long, Double>> out = new HashMap<>();
        for (Colony c : colonies.findByGameIdOrderById(gameId)) {
            int levels = buildings.findByColonyIdOrderById(c.getId()).stream().mapToInt(ColonyBuilding::getLevel).sum();
            add(out, c.getPlanet().getSystem().getId(), c.getOwner().getId(),
                    ControlRules.colonyPower(c.getPopulation(), levels));
        }
        for (SystemBase b : bases.findBySystemGalaxyGameIdOrderById(gameId)) {
            if (b.getOwner() != null) {
                add(out, b.getSystem().getId(), b.getOwner().getId(), ControlRules.basePower(b.getLevel()));
            }
        }
        Map<String, Double> values = new HashMap<>();
        for (ShipClass c : classes.findAllByOrderById()) {
            values.put(c.getCode(), ShipCosts.value(c));
        }
        for (MapFleet f : fleets.findByGameIdOrderById(gameId)) {
            if (f.moving()) {
                continue;
            }
            double value = 0;
            for (MapFleetShip s : ships.findByFleetIdOrderByClassCode(f.getId())) {
                value += values.getOrDefault(s.getClassCode(), 0.0) * s.getCount();
            }
            add(out, f.getSystem().getId(), f.getOwner().getId(), ControlRules.fleetPower(value));
        }
        return out;
    }

    private static void add(Map<Long, Map<Long, Double>> out, long system, long player, double power) {
        out.computeIfAbsent(system, k -> new TreeMap<>()).merge(player, power, Double::sum);
    }

    private void announce(PulseContext context, Sector sector, Long before, Long now) {
        long at = context.atGameSeconds();
        if (before != null) {
            player(before).ifPresent(p -> log.add(context.game(), p, at, LogKind.ALERT,
                    "Pierdes el sector " + sector.getName(), "Ya no tienes la mayoría del poder político del sector."));
        }
        if (now != null) {
            player(now).ifPresent(p -> log.add(context.game(), p, at, LogKind.REPORT,
                    "Dominas el sector " + sector.getName(), "Tienes más de la mitad de su poder político: el sector "
                            + "te da puntos en cada turno de trabajo."));
        }
    }

    private Optional<GamePlayer> player(long id) {
        return players.findById(id);
    }
}
