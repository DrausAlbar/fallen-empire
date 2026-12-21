package com.microgames.fallenempire.battle.objective;

import java.util.List;

import com.microgames.fallenempire.battle.core.ObjectiveSettings;
import com.microgames.fallenempire.battle.entities.BattleGoal;
import com.microgames.fallenempire.battle.entities.BattleZone;
import com.microgames.fallenempire.battle.entities.SideRole;
import com.microgames.fallenempire.battle.rules.ZoneNames;

/**
 * Textos del objetivo de la batalla para cada bando: los usan la vista (cabecera) y el informe de la ronda. Puro.
 */
public final class ObjectiveTexts {

    private ObjectiveTexts() {
    }

    /** Nombre de la zona del objetivo para el bando que mira ("Tierra de nadie"); null si no hay objetivo. */
    public static String zoneName(ObjectiveSettings rules, List<BattleZone> zones, SideRole viewer) {
        if (rules == null || !rules.isEnabled()) {
            return null;
        }
        return zones.stream().filter(z -> z.getAxisIndex() == rules.getZone()).findFirst()
                .map(z -> ZoneNames.forViewer(z.getName(), z.getAxisIndex(), viewer))
                .orElse("Zona " + rules.getZone());
    }

    /** Objetivo de la batalla, debajo del tipo: con objetivo, controlar su zona; si no, el de la meta. */
    public static String text(BattleGoal goal, String objectiveZone) {
        return objectiveZone == null ? goal.getObjective()
                : "Controlar " + objectiveZone + " hasta agotar la moral enemiga, o destruir su flota";
    }
}
