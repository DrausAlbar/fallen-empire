package com.microgames.fallenempire.battle.objective;

import java.util.List;

import com.microgames.fallenempire.battle.combat.CombatState;
import com.microgames.fallenempire.battle.core.ObjectiveSettings;
import com.microgames.fallenempire.battle.entities.BattleSide;
import com.microgames.fallenempire.battle.entities.SideRole;

/**
 * Junta las piezas del objetivo en un tick, tras el combate (los destruidos ya no cuentan), con las reglas de la
 * batalla (CombatState.objective, que vienen de su tipo de partida): firma de cada bando en la zona (ZoneControl),
 * toma del control (Capture) y pérdida de moral al cerrar la ronda (MoraleDrain). El fin por moral lo decide
 * BattleEnd con Morale.broken. Puro: modifica solo los bandos del estado.
 */
public final class ObjectiveControl {

    private ObjectiveControl() {
    }

    /** null si la batalla no tiene objetivo. */
    public static ObjectiveReport resolve(CombatState st) {
        ObjectiveSettings rules = st.objective();
        if (rules == null || !rules.isEnabled()) {
            return null;
        }
        int zone = rules.getZone();
        double attackerSignature = ZoneControl.signature(st, st.attacker(), zone);
        double defenderSignature = ZoneControl.signature(st, st.defender(), zone);
        SideRole leader = ZoneControl.leader(attackerSignature, defenderSignature);

        List<BattleSide> sides = List.of(st.attacker(), st.defender());
        SideRole capturedBy = Capture.update(sides, leader, st.turn(), rules.getCaptureTicks());
        BattleSide loser = MoraleDrain.apply(sides, st.turn(), rules.getMoraleLossPerRound());

        SideRole holder = sides.stream().filter(BattleSide::isObjectiveHeld).map(BattleSide::getSideRole)
                .findFirst().orElse(null);
        return new ObjectiveReport(zone, attackerSignature, defenderSignature, leader, holder, capturedBy,
                loser == null ? null : loser.getSideRole(),
                loser == null ? 0 : rules.getMoraleLossPerRound(),
                st.attacker().getMorale(), st.defender().getMorale());
    }
}
