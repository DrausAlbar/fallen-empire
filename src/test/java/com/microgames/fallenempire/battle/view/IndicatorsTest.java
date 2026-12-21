package com.microgames.fallenempire.battle.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;

import com.microgames.fallenempire.battle.entities.Battle;
import com.microgames.fallenempire.battle.entities.BattleEndReason;
import com.microgames.fallenempire.battle.entities.BattleSide;
import com.microgames.fallenempire.battle.entities.BattleStack;
import com.microgames.fallenempire.battle.entities.BattleStatus;
import com.microgames.fallenempire.battle.entities.ShipClass;
import com.microgames.fallenempire.battle.entities.ShipSize;
import com.microgames.fallenempire.battle.entities.SideRole;

class IndicatorsTest {

    private static final ShipClass CRUISER = ViewFixtures.shipClass(1, "Crucero", ShipSize.MEDIUM, 4800, 100, 50);
    private static final BattleSide ATTACKER = ViewFixtures.side(1, SideRole.ATTACKER);
    private static final BattleSide DEFENDER = ViewFixtures.side(2, SideRole.DEFENDER);

    /** Escena con lo que leen los indicadores; el resto, vacío. */
    private static ViewScene scene(Battle battle, boolean spectator, List<BattleStack> own, List<BattleStack> enemies,
                                   Map<Long, Double> info) {
        return new ViewScene(null, battle, ATTACKER, DEFENDER, spectator, 1,
                battle.getStatus() == BattleStatus.ACTIVE, false, own, enemies, Set.of(), null, Map.of(), Map.of(),
                info, Map.of(), Map.of(), Map.of(), List.of(), Map.of(), null, Map.of(), List.of(), Map.of(), null);
    }

    @Test
    void countsOwnShipsAndEnemyGroupsSeenFromAnalyzing() {
        List<BattleStack> own = List.of(ViewFixtures.stack(10, "CR-1", ATTACKER, CRUISER, 4),
                ViewFixtures.stack(11, "CR-2", ATTACKER, CRUISER, 3));
        List<BattleStack> enemies = List.of(ViewFixtures.stack(20, "E1", DEFENDER, CRUISER, 2),
                ViewFixtures.stack(21, "E2", DEFENDER, CRUISER, 2), ViewFixtures.stack(22, "E3", DEFENDER, CRUISER, 2));
        Indicators ind = Indicators.of(scene(new Battle(), false, own, enemies, Map.of(20L, 100.0, 21L, 1.0)));
        assertEquals(7, ind.ownShips());
        assertEquals(1, ind.detectedGroups());
        assertEquals(1, ind.undetected());   // E3, sin calcular; E2 está calculado pero sin llegar a Analizando
        assertNull(ind.resultLabel());
        assertNull(ind.endReasonLabel());
    }

    @Test
    void anEndedBattleSaysWhoWonAndWhy() {
        Battle battle = new Battle();
        battle.setStatus(BattleStatus.FINISHED);
        battle.setWinnerRole(SideRole.DEFENDER);
        battle.setEndReason(BattleEndReason.ANNIHILATION);
        Indicators player = Indicators.of(scene(battle, false, List.of(), List.of(), Map.of()));
        assertEquals("Derrota", player.resultLabel());
        assertEquals("Aniquilación", player.endReasonLabel());
        assertEquals("Gana el defensor", Indicators.of(scene(battle, true, List.of(), List.of(), Map.of())).resultLabel());
        battle.setWinnerRole(null);
        assertEquals("Empate", Indicators.of(scene(battle, false, List.of(), List.of(), Map.of())).resultLabel());
    }
}
