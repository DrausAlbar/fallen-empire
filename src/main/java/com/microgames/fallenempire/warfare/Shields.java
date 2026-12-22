package com.microgames.fallenempire.warfare;

import java.util.Set;
import java.util.TreeSet;

import org.springframework.stereotype.Component;

import com.microgames.fallenempire.colony.Empire;
import com.microgames.fallenempire.colony.EmpireRepository;
import com.microgames.fallenempire.game.entities.Game;
import com.microgames.fallenempire.warfare.rules.ProtectionPolicy;
import com.microgames.fallenempire.warfare.rules.ShieldRules;

/** Los imperios protegidos de una partida en un instante (paso 7.6, {@link ShieldRules}), por id de jugador. */
@Component
public class Shields {

    private final EmpireRepository empires;

    public Shields(EmpireRepository empires) {
        this.empires = empires;
    }

    public static boolean peace(Game game, long now) {
        return ShieldRules.peace(SiegeOrders.protection(game), now, game.getColony().getPeaceCycles());
    }

    /** Ids de jugador ({@code GamePlayer}) de los imperios protegidos. */
    public Set<Long> shielded(Game game, long now) {
        ProtectionPolicy policy = SiegeOrders.protection(game);
        int peace = game.getColony().getPeaceCycles();
        Set<Long> out = new TreeSet<>();
        for (Empire e : empires.findByGameIdOrderById(game.getId())) {
            if (ShieldRules.shielded(policy, now, peace, e.getProtectedUntilGameSeconds())) {
                out.add(e.getPlayer().getId());
            }
        }
        return out;
    }
}