package com.microgames.fallenempire.warfare;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.stereotype.Component;

import com.microgames.fallenempire.fleet.FleetInterception;
import com.microgames.fallenempire.fleet.MapFleet;
import com.microgames.fallenempire.fleet.MapFleetRepository;
import com.microgames.fallenempire.fleet.MapFleetShipRepository;
import com.microgames.fallenempire.game.engine.EmpireLog;
import com.microgames.fallenempire.game.engine.LogKind;
import com.microgames.fallenempire.game.entities.Game;
import com.microgames.fallenempire.map.StarSystem;
import com.microgames.fallenempire.warfare.rules.CombatShip;
import com.microgames.fallenempire.warfare.rules.InterceptionRules;

/**
 * Intercepción de flotas de paso (docs/plan-colonias.md 7.3, {@link InterceptionRules}): la primera flota parada que
 * la detiene (por id) deja la que llega trabada en el sistema y avisa a los dos imperios.
 */
@Component
public class FleetInterceptor implements FleetInterception {

    private final MapFleetRepository fleets;
    private final MapFleetShipRepository ships;
    private final CombatCatalog catalog;
    private final EmpireLog log;

    public FleetInterceptor(MapFleetRepository fleets, MapFleetShipRepository ships, CombatCatalog catalog,
                            EmpireLog log) {
        this.fleets = fleets;
        this.ships = ships;
        this.catalog = catalog;
        this.log = log;
    }

    @Override
    public boolean intercepts(Game game, MapFleet arriving, StarSystem at, long atGameSeconds) {
        List<MapFleet> here = fleets.findByGameIdOrderById(game.getId()).stream()
                .filter(f -> !f.moving() && f.getSystem().getId().equals(at.getId())
                        && !f.getOwner().getId().equals(arriving.getOwner().getId()))
                .toList();
        if (here.isEmpty()) {
            return false;
        }
        Map<String, CombatShip> classes = catalog.load();
        Optional<MapFleet> interceptor = here.stream()
                .filter(f -> InterceptionRules.intercepts(f.getOwner().getId(), f.getStance(), armed(f, classes),
                        arriving.getOwner().getId()))
                .findFirst();
        if (interceptor.isEmpty()) {
            return false;
        }
        MapFleet by = interceptor.get();
        arriving.setEngaged(true);
        log.add(game, arriving.getOwner(), atGameSeconds, LogKind.ALERT, arriving.getName() + " interceptada en "
                + at.getName(), "Una flota hostil la ha detenido de paso. Queda trabada en combate: solo puede "
                + "retirarse a un sistema vecino.");
        log.add(game, by.getOwner(), atGameSeconds, LogKind.ALERT, by.getName() + " intercepta una flota en "
                + at.getName(), "Una flota hostil que pasaba por " + at.getName() + " queda detenida frente a la tuya.");
        return true;
    }

    private boolean armed(MapFleet fleet, Map<String, CombatShip> classes) {
        return ships.findByFleetIdOrderByClassCode(fleet.getId()).stream()
                .anyMatch(s -> s.getCount() > 0 && classes.containsKey(s.getClassCode())
                        && classes.get(s.getClassCode()).armed());
    }
}
