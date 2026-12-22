package com.microgames.fallenempire.warfare;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.stereotype.Component;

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
import com.microgames.fallenempire.warfare.rules.EncounterRules;

/**
 * Etapa de encuentros del pulso (docs/plan-colonias.md 7.1): abre un encuentro donde haya flotas hostiles paradas en el
 * mismo sistema y lo cierra cuando ya no; avisa a cada imperio en su registro. El combate de cada encuentro llega con
 * 7.2. Sin azar.
 */
@Component
public class EncounterStep implements PulseStep {

    private final MapFleetRepository fleets;
    private final EncounterRepository encounters;
    private final EmpireLog log;
    private final GamePlayerRepository gamePlayers;

    public EncounterStep(MapFleetRepository fleets, EncounterRepository encounters, EmpireLog log,
                         GamePlayerRepository gamePlayers) {
        this.gamePlayers = gamePlayers;
        this.fleets = fleets;
        this.encounters = encounters;
        this.log = log;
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
        List<EncounterRules.Presence> presences = new ArrayList<>();
        Map<Long, StarSystem> systems = new HashMap<>();
        Map<Long, GamePlayer> players = new HashMap<>();
        for (MapFleet f : fleets.findByGameIdOrderById(context.game().getId())) {
            if (!f.moving()) {
                presences.add(new EncounterRules.Presence(f.getSystem().getId(), f.getOwner().getId()));
                systems.put(f.getSystem().getId(), f.getSystem());
                players.put(f.getOwner().getId(), f.getOwner());
            }
        }
        Map<Long, Set<Long>> now = EncounterRules.encounters(presences);
        Map<Long, Encounter> open = new HashMap<>();
        for (Encounter e : encounters.findByGameIdOrderById(context.game().getId())) {
            if (e.open()) {
                open.put(e.getSystem().getId(), e);
            }
        }
        long at = context.atGameSeconds();
        for (Map.Entry<Long, Set<Long>> e : now.entrySet()) {
            Encounter current = open.remove(e.getKey());
            String owners = EncounterRules.format(e.getValue());
            if (current == null) {
                StarSystem system = systems.get(e.getKey());
                encounters.save(new Encounter(context.game(), system, at, owners));
                for (long owner : e.getValue()) {
                    log.add(context.game(), players.get(owner), at, LogKind.ALERT, "Flotas hostiles en " + system.getName(),
                            "Tus flotas y flotas ajenas coinciden en " + system.getName() + ".");
                }
            } else {
                current.setOwners(owners);
            }
        }
        for (Encounter ended : open.values()) {
            ended.end(at);
            for (long owner : ended.ownerIds()) {
                GamePlayer p = players.containsKey(owner) ? players.get(owner)
                        : gamePlayers.findById(owner).orElse(null);
                if (p != null) {
                    log.add(context.game(), p, at, LogKind.REPORT, "Fin del encuentro en " + ended.getSystem().getName(),
                            "Ya no hay flotas hostiles frente a las tuyas en " + ended.getSystem().getName() + ".");
                }
            }
        }
    }
}