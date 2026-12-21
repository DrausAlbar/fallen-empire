package com.microgames.fallenempire.battle.view;

import java.util.List;

import com.microgames.fallenempire.battle.dto.SensorModeOption;
import com.microgames.fallenempire.battle.dto.TacticOption;
import com.microgames.fallenempire.battle.dto.TacticView;
import com.microgames.fallenempire.battle.entities.BattleStack;
import com.microgames.fallenempire.battle.entities.SensorMode;
import com.microgames.fallenempire.battle.entities.Tactic;

/** Controles del grupo propio en la tarjeta grande: modos de los sensores y tácticas de su clase. */
public final class GroupControls {

    private GroupControls() {
    }

    /** Modos de los sensores que se pueden elegir, en el orden de la tabla. */
    public static final List<SensorModeOption> SENSOR_MODES = java.util.Arrays.stream(SensorMode.values())
            .map(m ->new SensorModeOption(m.name(), m.getLabel(), m.getDescription())).toList();

    /** Táctica del grupo para la tarjeta grande. Sin ninguna asignada todavía, la de por defecto de su clase. */
    public static TacticView tacticView(BattleStack s, int turn, List<Tactic> ofClass) {
        Tactic active = s.getActiveTactic();
        Tactic pending = s.getPendingTactic();
        if (active == null && pending == null) {
            active = ofClass.stream().filter(Tactic::isDefaultTactic).findFirst().orElse(null);
        }
        Long activeId = active == null ? null : active.getId();
        Long pendingId = pending == null ? null : pending.getId();
        List<TacticOption> options = ofClass.stream()
                .map(t -> new TacticOption(t.getId(), t.getName(), t.getDescription(), t.getActivationTicks(),
                        t.getId().equals(activeId), t.getId().equals(pendingId)))
                .toList();
        int left = pending == null || s.getTacticReadyAtTurn() == null ? 0 : Math.max(0, s.getTacticReadyAtTurn() - turn);
        return new TacticView(active == null ? null : active.getName(),
                active == null ? null : active.getDescription(), pending == null ? null : pending.getName(), left,
                options);
    }
}
