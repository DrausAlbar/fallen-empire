package com.microgames.fallenempire.battle.combat;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import com.microgames.fallenempire.battle.entities.BattleAcquisition;
import com.microgames.fallenempire.battle.entities.BattleActiveModifier;
import com.microgames.fallenempire.battle.entities.BattleSide;
import com.microgames.fallenempire.battle.entities.BattleStack;
import com.microgames.fallenempire.battle.entities.BattleVisibility;
import com.microgames.fallenempire.battle.entities.SideRole;
import com.microgames.fallenempire.battle.maneuvers.StackManeuvers;
import com.microgames.fallenempire.battle.objective.ObjectiveSettings;

/**
 * Estado de una batalla durante la resolución de UN turno. El motor modifica estas entidades directamente;
 * el servicio guarda después lo que haya cambiado, las filas nuevas (visibilidades y adquisiciones)
 * y borra los grupos destruidos.
 */
public final class CombatState {

    private final int turn;
    private final int strategyEveryTurns;
    private final List<BattleSide> sides;
    private final List<BattleStack> stacks;
    private final List<BattleVisibility> visibilities;
    private final List<BattleAcquisition> acquisitions;
    private final List<BattleAcquisition> droppedAcquisitions = new ArrayList<>();
    private final List<BattleActiveModifier> modifiers;
    private final List<BattleStack> destroyed = new ArrayList<>();
    private final ObjectiveSettings objective;

    /** Con el objetivo de la Partida normal (las pruebas). */
    public CombatState(int turn, int strategyEveryTurns, List<BattleSide> sides, List<BattleStack> stacks,
                       List<BattleVisibility> visibilities, List<BattleAcquisition> acquisitions,
                       List<BattleActiveModifier> modifiers) {
        this(turn, strategyEveryTurns, sides, stacks, visibilities, acquisitions, modifiers,
                ObjectiveSettings.standard());
    }

    /**
     * @param turn número del turno que se resuelve (empieza en 1)
     * @param sides exactamente dos: atacante y defensor
     * @param objective reglas del objetivo de la batalla (de su tipo de partida)
     */
    public CombatState(int turn, int strategyEveryTurns, List<BattleSide> sides, List<BattleStack> stacks,
                       List<BattleVisibility> visibilities, List<BattleAcquisition> acquisitions,
                       List<BattleActiveModifier> modifiers, ObjectiveSettings objective) {
        this.objective = objective;
        if (sides.size() != 2) {
            throw new IllegalArgumentException("Una batalla tiene exactamente dos bandos");
        }
        this.turn = turn;
        this.strategyEveryTurns = strategyEveryTurns;
        this.sides = List.copyOf(sides);
        this.stacks = new ArrayList<>(stacks);
        this.visibilities = new ArrayList<>(visibilities);
        this.acquisitions = new ArrayList<>(acquisitions);
        this.modifiers = List.copyOf(modifiers);
    }

    public int turn() { return turn; }
    public int strategyEveryTurns() { return strategyEveryTurns; }
    public List<BattleSide> sides() { return sides; }
    public List<BattleActiveModifier> modifiers() { return modifiers; }
    public ObjectiveSettings objective() { return objective; }

    /** Listas vivas: el motor añade filas nuevas y el servicio las guarda. */
    public List<BattleVisibility> visibilities() { return visibilities; }
    public List<BattleAcquisition> acquisitions() { return acquisitions; }
    /** Fijaciones soltadas este turno (el blanco dejó de seguirse): hay que borrarlas. */
    public List<BattleAcquisition> droppedAcquisitions() { return droppedAcquisitions; }

    public List<BattleStack> destroyedStacks() { return destroyed; }

    public BattleSide attacker() { return byRole(SideRole.ATTACKER); }
    public BattleSide defender() { return byRole(SideRole.DEFENDER); }

    private BattleSide byRole(SideRole role) {
        return sides.stream().filter(s -> s.getSideRole() == role).findFirst()
                .orElseThrow(() -> new IllegalStateException("Falta el bando " + role));
    }

    public BattleSide enemyOf(BattleSide side) {
        return sides.get(0).getId().equals(side.getId()) ? sides.get(1) : sides.get(0);
    }

    /** Grupos vivos de un bando, ordenados por id para que el resultado sea reproducible. */
    public List<BattleStack> stacksOf(BattleSide side) {
        return stacks.stream()
                .filter(s -> s.getSide().getId().equals(side.getId()))
                .sorted(Comparator.comparing(BattleStack::getId))
                .toList();
    }

    /** Zona en la que cuenta el grupo este turno: la guardada o, si viaja, la que está cruzando. */
    public int zoneOf(BattleStack stack) {
        return StackManeuvers.zoneAt(stack, turn);
    }

    /** Posición del grupo en el eje este turno (unidades, 0-3000), también a mitad de viaje. */
    public int positionOf(BattleStack stack) {
        return StackManeuvers.positionAt(stack, turn);
    }

    public List<BattleStack> allStacks() {
        return stacks.stream().sorted(Comparator.comparing(BattleStack::getId)).toList();
    }

    void destroy(BattleStack stack) {
        stacks.remove(stack);
        destroyed.add(stack);
    }
}
