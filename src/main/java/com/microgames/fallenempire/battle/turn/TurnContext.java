package com.microgames.fallenempire.battle.turn;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

import com.microgames.fallenempire.battle.combat.CombatState;
import com.microgames.fallenempire.battle.combat.StatResolver;
import com.microgames.fallenempire.battle.combat.TurnReport;
import com.microgames.fallenempire.battle.entities.Battle;
import com.microgames.fallenempire.battle.entities.BattleSide;
import com.microgames.fallenempire.battle.entities.BattleStack;
import com.microgames.fallenempire.battle.entities.BattleZone;
import com.microgames.fallenempire.battle.entities.ShipClassWeapon;
import com.microgames.fallenempire.battle.maneuvers.ManeuverEvent;
import com.microgames.fallenempire.battle.maneuvers.OrderExecutionService.Assignment;
import com.microgames.fallenempire.battle.report.BattleTurnLogData;
import com.microgames.fallenempire.battle.report.RoundReportWriter;
import com.microgames.fallenempire.battle.rules.ZoneGeometry;

/**
 * Lo que se pasan las etapas de un turno (TurnStep), en el orden en que lo rellenan. Lo fijo del turno (batalla,
 * número, azar, bandos, zonas) se toma al empezar; lo demás lo deja cada etapa para las siguientes. Mismo estado + misma
 * semilla = mismo resultado: rng es el único generador del turno, compartido por órdenes y combate.
 */
public final class TurnContext {

    // ---------- Fijo del turno ----------
    final Battle battle;
    final Long battleId;
    final int turn;
    final long turnGameSeconds;
    final Random rng;
    final List<BattleSide> battleSides;
    final List<BattleZone> zoneList;
    final ZoneGeometry geometry = ZoneGeometry.STANDARD;

    // ---------- TacticAndSpeedStep ----------
    /** Los grupos al empezar el turno (antes de las órdenes), con su velocidad y su táctica del turno. */
    List<BattleStack> beforeOrders;
    StatResolver speedStats;

    // ---------- OrderStep ----------
    final List<BattleTurnLogData.OrderLine> orderLines = new ArrayList<>();
    List<Assignment> assignments;

    // ---------- ExecutionStep (y las etapas de después añaden sus sucesos) ----------
    final List<ManeuverEvent> maneuvers = new ArrayList<>();
    /** Los grupos tras las órdenes (divisiones y refuerzos), los que combaten. */
    List<BattleStack> liveStacks;
    /** Naves de cada grupo antes del combate (para el informe: las que le quedan). */
    Map<Long, Integer> shipsBefore;

    // ---------- CombatStep ----------
    CombatState state;
    TurnReport report;
    RoundReportWriter.Snapshot snapshot;
    List<ShipClassWeapon> allLoadouts;

    // ---------- PersistStep ----------
    Set<Long> deadIds;
    /** liveStacks sin los destruidos. */
    List<BattleStack> survivors;

    private TurnContext(Battle battle, List<BattleSide> battleSides, List<BattleZone> zoneList) {
        this.battle = battle;
        this.battleId = battle.getId();
        this.turn = battle.getTurnNumber() + 1;
        this.turnGameSeconds = battle.getNextTurnAtGameSeconds();
        this.rng = new Random(battle.getSeed() * 1_000_003L + turn);
        this.battleSides = battleSides.stream().sorted(Comparator.comparing(BattleSide::getId)).toList();
        this.zoneList = zoneList;
    }

    /** El turno siguiente de la batalla: bandos por id (el orden importa para el azar) y zonas por su eje. */
    public static TurnContext start(Battle battle, List<BattleSide> battleSides, List<BattleZone> zoneList) {
        return new TurnContext(battle, battleSides, zoneList);
    }
}
