package com.microgames.fallenempire.battle.view;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

import com.microgames.fallenempire.battle.combat.StatResolver;
import com.microgames.fallenempire.battle.dto.BattleView;
import com.microgames.fallenempire.battle.entities.Battle;
import com.microgames.fallenempire.battle.entities.BattleAcquisition;
import com.microgames.fallenempire.battle.entities.BattleContact;
import com.microgames.fallenempire.battle.entities.BattleGhost;
import com.microgames.fallenempire.battle.entities.BattleOrder;
import com.microgames.fallenempire.battle.entities.BattleSide;
import com.microgames.fallenempire.battle.entities.BattleStack;
import com.microgames.fallenempire.battle.entities.BattleZone;
import com.microgames.fallenempire.game.entities.Game;

/**
 * Lo que se ha leído de la batalla para montar la vista de un bando (o del espectador): bandos, grupos, órdenes de la
 * próxima UT, inteligencia de cada lado, contactos recordados, fijaciones y zonas con su nombre visto por quien mira.
 * Las piezas de la vista lo leen; nadie lo cambia.
 */
public record ViewScene(Game game, Battle battle, BattleSide ownSide, BattleSide enemySide, boolean spectator,
                        int turn, boolean active, boolean canOrder,
                        List<BattleStack> ownStacks, List<BattleStack> enemyStacks, Set<Long> enemyIds,
                        StatResolver speedStats, Map<Long, BattleOrder> given, Map<Long, String> reinforcedBy,
                        Map<Long, Double> infoByStack, Map<Long, Long> gathererByStack,
                        Map<Long, List<BattleView.SignalView>> signalsByStack, Map<Long, BattleContact> contactByStack,
                        List<BattleGhost> ghostList, Map<Long, Double> enemyInfoByStack,
                        Function<Long, String> enemyName, Map<Long, List<BattleAcquisition>> aimsByStack,
                        List<BattleZone> zoneList, Map<Integer, String> zoneNames, EnemyCards.EnemyContext enemyCtx) {

    /** Última UT resuelta (la vista muestra la que viene). */
    public int lastResolved() {
        return turn - 1;
    }
}
