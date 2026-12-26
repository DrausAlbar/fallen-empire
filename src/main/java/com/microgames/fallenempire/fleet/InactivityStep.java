package com.microgames.fallenempire.fleet;

import java.time.Instant;

import org.springframework.stereotype.Component;

import com.microgames.fallenempire.colony.Empire;
import com.microgames.fallenempire.colony.EmpireRepository;
import com.microgames.fallenempire.fleet.rules.InactivityRules;
import com.microgames.fallenempire.game.engine.EmpireLog;
import com.microgames.fallenempire.game.engine.LogKind;
import com.microgames.fallenempire.game.engine.PulseContext;
import com.microgames.fallenempire.game.engine.PulseStage;
import com.microgames.fallenempire.game.engine.PulseStep;
import com.microgames.fallenempire.game.entities.Game;
import com.microgames.fallenempire.game.entities.GamePlayer;

/**
 * Inactividad en el pulso (paso 9.4, {@link InactivityRules}): marca inactivos a los imperios cuyo dueño no abre la
 * partida y pone sus flotas en postura defensiva (las de logística siguen en Evitar el combate). Cuando vuelve, deja de
 * estar inactivo.
 */
@Component
public class InactivityStep implements PulseStep {

    private final EmpireRepository empires;
    private final MapFleetRepository fleets;
    private final EmpireLog log;

    public InactivityStep(EmpireRepository empires, MapFleetRepository fleets, EmpireLog log) {
        this.empires = empires;
        this.fleets = fleets;
        this.log = log;
    }

    @Override
    public PulseStage stage() {
        return PulseStage.LOGISTICS;
    }

    @Override
    public String code() {
        return "inactividad";
    }

    @Override
    public void run(PulseContext context) {
        Game game = context.game();
        long now = context.atGameSeconds();
        for (Empire e : empires.findByGameIdOrderById(game.getId())) {
            GamePlayer p = e.getPlayer();
            Instant seen = p.getLastSeenAt() != null ? p.getLastSeenAt() : p.getJoinedAt();
            long seenAt = InactivityRules.gameSecondsAt(game.getClockGameSeconds(), game.getClockRealAt(),
                    game.getSpeedFactor(), seen);
            boolean inactive = InactivityRules.inactive(now, seenAt);
            if (inactive && !e.isInactive()) {
                e.setInactive(true);
                for (MapFleet f : fleets.findByOwnerIdOrderById(p.getId())) {
                    if (!f.busy()) {
                        f.setStance(InactivityRules.DEFENSIVE);
                    }
                }
                log.add(game, p, now, LogKind.ALERT, "Dominio inactivo",
                        "Llevas " + InactivityRules.INACTIVE_AFTER_CYCLES + " ciclos sin entrar: tus flotas pasan a "
                                + InactivityRules.DEFENSIVE.getLabel() + ".");
            } else if (!inactive && e.isInactive()) {
                e.setInactive(false);
                log.add(game, p, now, LogKind.REPORT, "Has vuelto", "Tu Dominio vuelve a estar activo. Revisa las "
                        + "posturas de tus flotas.");
            }
        }
    }
}