package com.microgames.fallenempire.fleet;

import java.util.HashMap;
import java.util.Map;
import java.util.TreeMap;

import org.springframework.stereotype.Component;

import com.microgames.fallenempire.colony.Empire;
import com.microgames.fallenempire.colony.EmpireRepository;
import com.microgames.fallenempire.game.engine.EmpireLog;
import com.microgames.fallenempire.game.engine.LogKind;
import com.microgames.fallenempire.game.engine.PulseContext;
import com.microgames.fallenempire.game.engine.PulseStage;
import com.microgames.fallenempire.game.engine.PulseStep;

/**
 * Mantenimiento de las flotas (docs/plan-colonias.md 5.5): en cada pulso cada imperio paga en créditos el
 * mantenimiento de todas sus naves (el de su clase, {@link ShipCosts}). Los créditos pueden quedar en negativo (deuda):
 * entonces no se puede encargar nada, y el imperio recibe una alerta al entrar en números rojos. Sin azar.
 */
@Component
public class FleetUpkeepStep implements PulseStep {

    private final MapFleetRepository fleets;
    private final MapFleetShipRepository ships;
    private final ShipCosts costs;
    private final EmpireRepository empires;
    private final EmpireLog log;

    public FleetUpkeepStep(MapFleetRepository fleets, MapFleetShipRepository ships, ShipCosts costs,
                           EmpireRepository empires, EmpireLog log) {
        this.fleets = fleets;
        this.ships = ships;
        this.costs = costs;
        this.empires = empires;
        this.log = log;
    }

    @Override
    public PulseStage stage() {
        return PulseStage.POPULATION;
    }

    @Override
    public String code() {
        return "flotas-mantenimiento";
    }

    @Override
    public void run(PulseContext context) {
        Map<String, Double> perClass = new HashMap<>();
        Map<Long, Double> upkeep = new TreeMap<>();
        for (MapFleet f : fleets.findByGameIdOrderById(context.game().getId())) {
            for (MapFleetShip s : ships.findByFleetIdOrderByClassCode(f.getId())) {
                double unit = perClass.computeIfAbsent(s.getClassCode(),
                        code -> costs.of(code).map(ShipCosts.Cost::upkeep).orElse(0.0));
                upkeep.merge(f.getOwner().getId(), unit * s.getCount(), Double::sum);
            }
        }
        upkeep.forEach((playerId, amount) -> empires.findByPlayerId(playerId).ifPresent(e -> pay(context, e, amount)));
    }

    private void pay(PulseContext context, Empire e, double amount) {
        boolean wasSolvent = e.getCredits() >= 0;
        e.addCredits(-amount);
        if (wasSolvent && e.getCredits() < 0) {
            log.add(context.game(), e.getPlayer(), context.atGameSeconds(), LogKind.ALERT, "Créditos en negativo",
                    "El mantenimiento de las flotas supera lo que tienes: no podrás encargar obras ni naves hasta "
                            + "volver a tener créditos.");
        }
    }
}