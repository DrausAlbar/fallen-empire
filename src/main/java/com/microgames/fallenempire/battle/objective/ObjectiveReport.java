package com.microgames.fallenempire.battle.objective;

import com.microgames.fallenempire.battle.entities.SideRole;

/**
 * El objetivo en un tick: su zona, la firma parada de cada bando en ella, quién va por delante y quién la controla,
 * quién la ha tomado en este tick (null si nadie), quién ha perdido moral (null si nadie) y cuánta, y la moral de
 * cada bando.
 */
public record ObjectiveReport(int zone, double attackerSignature, double defenderSignature, SideRole leader,
                              SideRole holder, SideRole capturedBy, SideRole moraleLoser, double moraleLost,
                              double attackerMorale, double defenderMorale) {

    public double moraleOf(SideRole role) {
        return role == SideRole.ATTACKER ? attackerMorale : defenderMorale;
    }
}
