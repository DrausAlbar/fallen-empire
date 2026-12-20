package com.microgames.fallenempire.battle.combat;

import static com.microgames.fallenempire.battle.combat.CombatFixtures.TEST_SENSOR_AMPLITUDE;
import static com.microgames.fallenempire.battle.combat.CombatFixtures.TEST_SENSOR_FOCUS;
import static com.microgames.fallenempire.battle.combat.CombatFixtures.catalog;
import static com.microgames.fallenempire.battle.combat.CombatFixtures.shipClass;
import static com.microgames.fallenempire.battle.combat.CombatFixtures.side;
import static com.microgames.fallenempire.battle.combat.CombatFixtures.stack;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.microgames.fallenempire.battle.combat.CombatFixtures.FixedRandom;
import com.microgames.fallenempire.battle.entities.BattleActiveModifier;
import com.microgames.fallenempire.battle.entities.BattleSide;
import com.microgames.fallenempire.battle.entities.BattleStack;
import com.microgames.fallenempire.battle.entities.BattleVisibility;
import com.microgames.fallenempire.battle.entities.ModifierOperation;
import com.microgames.fallenempire.battle.entities.ModifierSource;
import com.microgames.fallenempire.battle.entities.ModifierStat;
import com.microgames.fallenempire.battle.entities.SensorMode;
import com.microgames.fallenempire.battle.entities.ShipClass;
import com.microgames.fallenempire.battle.entities.ShipSize;
import com.microgames.fallenempire.battle.entities.SideRole;
import com.microgames.fallenempire.battle.entities.StackStatus;

/**
 * Inteligencia de cada bando sobre los grupos enemigos en el motor: empieza en 0, sube hacia su objetivo a la velocidad
 * del mejor observador y, fuera del radar, cae al ritmo de pérdida. Sin armas: solo cuenta el paso de inteligencia.
 */
class CombatInfoTest {

    private final CombatEngine engine = new CombatEngine();
    private final CombatCatalog cat = catalog(List.of());

    private final BattleSide attacker = side(1L, SideRole.ATTACKER);
    private final BattleSide defender = side(2L, SideRole.DEFENDER);

    // casco, escudo, blindaje, firma (×120), sensores (frecuencia ×10), adquisición
    private final ShipClass cruiser = sized(shipClass(2L, "CRUISER", 300, 0, 0, 40, 30, 0.5), ShipSize.MEDIUM);

    /** Centros de las zonas en el eje (anchos 250, 400, 300, 300, 500, 300, 300, 400, 250). */
    private static final int[] CENTERS = { 125, 450, 800, 1100, 1500, 1900, 2200, 2550, 2875 };

    @Test
    void theIntelStartsAtZeroAndMovesTowardsTheTargetAtTheObserverSpeed() {
        BattleStack observer = stack(10L, attacker, cruiser, 3, 5);
        BattleStack enemy = stack(20L, defender, cruiser, 4, 5);
        IntelFormulas.IntelTarget goal = expected(observer, enemy);
        assertTrue(goal.target() > 0 && goal.target() < 100);

        CombatState st = state(List.of(observer, enemy), new ArrayList<>(), List.of());
        engine.resolve(st, cat, new FixedRandom());
        assertEquals(goal.scanSpeed() * goal.target(), row(st, attacker, enemy).getIntel(), 1e-9);

        for (int t = 2; t <= 400; t++) {
            CombatState next = state(List.of(observer, enemy), st.visibilities(), List.of(), t);
            engine.resolve(next, cat, new FixedRandom());
            st = next;
        }
        assertEquals(goal.target(), row(st, attacker, enemy).getIntel(), 0.01);   // se queda en el objetivo
    }

    @Test
    void outOfTheRadarTheIntelFallsAtTheDecayRate() {
        BattleStack moving = stack(10L, attacker, cruiser, 3, 5);
        moving.setStatus(StackStatus.IN_TRANSIT);                    // en tránsito no observa: objetivo 0
        BattleStack enemy = stack(20L, defender, cruiser, 4, 5);

        CombatState st = state(List.of(moving, enemy), rows(attacker, enemy, 50), List.of());
        engine.resolve(st, cat, new FixedRandom());

        assertEquals(50 * (1 - IntelFormulas.DECAY_RATE - IntelFormulas.DECAY_LOST_RATE), row(st, attacker, enemy).getIntel(),
                1e-9);   // pierde toda la ganancia: el ritmo más alto, pero no llega a 0 de golpe
    }

    @Test
    void infoLossSpeedsUpTheFall() {
        BattleStack moving = stack(10L, attacker, cruiser, 3, 5);
        moving.setStatus(StackStatus.IN_TRANSIT);
        BattleStack enemy = stack(20L, defender, cruiser, 4, 5);
        BattleActiveModifier loss = modifier(defender, enemy, ModifierStat.INFO_LOSS, ModifierOperation.MULTIPLY, 2);

        CombatState st = state(List.of(moving, enemy), rows(attacker, enemy, 50), List.of(loss));
        engine.resolve(st, cat, new FixedRandom());

        assertEquals(50 * (1 - 2 * (IntelFormulas.DECAY_RATE + IntelFormulas.DECAY_LOST_RATE)),
                row(st, attacker, enemy).getIntel(), 1e-9);
    }

    @Test
    void theFocusAndTheSignalDecideHowWellTheSensorSeesAtEachDistance() {
        BattleStack enemy = stack(20L, defender, cruiser, 4, 5);
        // foco 900: a 2 zonas (700) casi en el foco; a 1 zona (400) el foco baja, pero la señal sube (necesita menos
        // firma de cerca); a 6 zonas (2075) el foco y la señal caen
        IntelFormulas.IntelTarget near = expected(stack(10L, attacker, cruiser, 3, 5), enemy);
        IntelFormulas.IntelTarget focused = expected(stack(10L, attacker, cruiser, 2, 5), enemy);
        IntelFormulas.IntelTarget far = expected(stack(10L, attacker, cruiser, 0, 5), enemy);
        assertTrue(focused.focus() > near.focus());
        assertTrue(near.signal() > focused.signal());
        assertTrue(focused.target() > far.target() && near.target() > far.target());
        assertTrue(far.signal() < 1, "lejos, la señal resta");
    }

    @Test
    void moreShipsInTheBestObserverRaiseTheTarget() {
        BattleStack enemy = stack(20L, defender, cruiser, 4, 5);
        double lone = intelAfterOneTick(stack(10L, attacker, cruiser, 2, 1), enemy);
        double five = intelAfterOneTick(stack(10L, attacker, cruiser, 2, 5), enemy);
        assertTrue(five > lone, five + " > " + lone);
    }

    @Test
    void theRowRemembersWhichGroupGathersTheIntel() {
        BattleStack enemy = stack(20L, defender, cruiser, 4, 5);
        BattleStack far = stack(10L, attacker, cruiser, 0, 5);
        BattleStack focused = stack(11L, attacker, cruiser, 2, 5);
        CombatState st = state(List.of(far, focused, enemy), new ArrayList<>(), List.of());
        engine.resolve(st, cat, new FixedRandom());
        assertEquals(11L, row(st, attacker, enemy).getBestObserverId(), "recolecta el que mejor lo ve");
    }

    @Test
    void nobodyGathersWhenTheBestObserverGivesNoIntel() {
        IntelFormulas.IntelTarget none = IntelFormulas.target(List.of(new IntelFormulas.Observation(0.1, 1, 3, 1, 0)), 0);
        assertEquals(0, none.target(), 1e-12);
        assertNull(CombatEngine.gatherer(List.of(stack(10L, attacker, cruiser, 0, 5)), none));
        assertNull(CombatEngine.gatherer(List.of(), IntelFormulas.IntelTarget.NONE));
    }

    @Test
    void aSecondObserverAddsALittle() {
        BattleStack enemy = stack(20L, defender, cruiser, 4, 5);
        BattleStack first = stack(10L, attacker, cruiser, 2, 5);
        BattleStack second = stack(11L, attacker, cruiser, 2, 5);

        double alone = intelAfterOneTick(first, enemy);
        CombatState st = state(List.of(first, second, enemy), new ArrayList<>(), List.of());
        engine.resolve(st, cat, new FixedRandom());
        double both = row(st, attacker, enemy).getIntel();

        assertTrue(both > alone);
        IntelFormulas.IntelTarget solo = expected(first, enemy);
        double maxGain = IntelFormulas.SUPPORT_BONUS * solo.quality() * solo.scanSpeed();
        assertTrue(both - alone <= maxGain + 1e-9, "como mucho +3 puntos de objetivo × calidad");
    }

    @Test
    void theMissionPointsRaiseTheTarget() {
        BattleStack observer = stack(10L, attacker, cruiser, 2, 5);
        BattleStack enemy = stack(20L, defender, cruiser, 4, 5);
        double normal = intelAfterOneTick(observer, enemy);

        BattleActiveModifier recon = modifier(attacker, observer, ModifierStat.INTEL_TARGET, ModifierOperation.ADD, 20);
        CombatState st = state(List.of(observer, enemy), new ArrayList<>(), List.of(recon));
        engine.resolve(st, cat, new FixedRandom());

        assertTrue(row(st, attacker, enemy).getIntel() > normal);
    }

    @Test
    void theActivityOfACrowdedZoneHelpsToSeeEveryoneInIt() {
        BattleStack observer = stack(10L, attacker, cruiser, 2, 5);
        BattleStack enemy = stack(20L, defender, cruiser, 4, 5);
        double quiet = intelAfterOneTick(observer, enemy);

        BattleStack crowd = stack(21L, defender, cruiser, 4, 30);     // otro grupo grande en la misma zona
        CombatState st = state(List.of(observer, enemy, crowd), new ArrayList<>(), List.of());
        engine.resolve(st, cat, new FixedRandom());

        assertTrue(row(st, attacker, enemy).getIntel() > quiet);
    }

    @Test
    void theSensorEmissionMakesTheEmitterEasierToSee() {
        BattleStack observer = stack(10L, attacker, cruiser, 2, 5);
        BattleStack enemy = stack(20L, defender, cruiser, 4, 5);
        double silent = intelAfterOneTick(observer, enemy);

        ShipClass loud = sized(shipClass(3L, "LOUD", 300, 0, 0, 40, 30, 0.5), ShipSize.MEDIUM);
        loud.setSensorEmission(50);
        BattleStack emitter = stack(20L, defender, loud, 4, 5);
        assertTrue(intelAfterOneTick(observer, emitter) > silent);
    }

    @Test
    void passiveSensorsSeeWorseAtTheSameSpeedAndDoNotRaiseTheSignature() {
        BattleStack enemy = stack(20L, defender, cruiser, 4, 5);
        BattleStack active = stack(10L, attacker, cruiser, 2, 5);
        double withActive = intelAfterOneTick(active, enemy);

        BattleStack passive = stack(10L, attacker, cruiser, 2, 5);
        passive.setSensorMode(SensorMode.PASSIVE);
        double withPassive = intelAfterOneTick(passive, enemy);
        IntelFormulas.IntelTarget goal = expected(active, enemy);
        assertEquals(goal.scanSpeed()   // el modo no cambia la frecuencia (sin potencia propia, p = 1 en los dos)
                * (goal.points() * goal.quality() * SensorMode.PASSIVE.quality() - IntelFormulas.COUNTERWEIGHT),
                withPassive, 1e-9);
        assertTrue(withPassive < withActive);

        // quien tiene los sensores activos y emisión se ve mejor que con los pasivos
        ShipClass loud = sized(shipClass(3L, "LOUD", 300, 0, 0, 40, 30, 0.5), ShipSize.MEDIUM);
        loud.setSensorEmission(50);
        BattleStack emitting = stack(20L, defender, loud, 4, 5);
        BattleStack listening = stack(20L, defender, loud, 4, 5);
        listening.setSensorMode(SensorMode.PASSIVE);
        assertTrue(intelAfterOneTick(active, emitting) > intelAfterOneTick(active, listening));
    }

    @Test
    void aBetterConfiguredSensorTakesSeveralTicksToReachPositioning() {
        BattleStack observer = stack(10L, attacker, cruiser, 2, 5);
        BattleStack enemy = stack(20L, defender, cruiser, 4, 5);
        CombatState st = state(List.of(observer, enemy), rows(attacker, enemy, 0), List.of());
        int ticks = 0;
        while (row(st, attacker, enemy).getIntel() < IntelLevel.POSITIONING.threshold() && ticks < 100) {
            ticks++;
            CombatState next = state(List.of(observer, enemy), st.visibilities(), List.of(), ticks);
            engine.resolve(next, cat, new FixedRandom());
            st = next;
        }
        assertTrue(ticks >= 3 && ticks <= 12, "llega a Posicionando en " + ticks + " ticks");
    }

    // ---------- Ayudas ----------

    /** Objetivo calculado a mano con las piezas de IntelFormulas (sin modificadores ni emisión). */
    private IntelFormulas.IntelTarget expected(BattleStack observer, BattleStack target) {
        double groupSig = target.getShipClass().getSignature()
                * IntelFormulas.groupSignatureFactor(target.getShipClass().getSize(), target.getShipCount());
        int distance = Math.abs(CENTERS[observer.getZoneIndex()] - CENTERS[target.getZoneIndex()]);
        IntelFormulas.Observation o = IntelFormulas.observe(distance, TEST_SENSOR_FOCUS, TEST_SENSOR_AMPLITUDE, 1.0,
                groupSig, observer.getShipClass().getSensorFrequency(), observer.getShipCount(), 0, 1.0);
        double activity = observer.getZoneIndex() == target.getZoneIndex() ? groupSig * 2 : groupSig;
        return IntelFormulas.target(List.of(o), activity);
    }

    private double intelAfterOneTick(BattleStack observer, BattleStack enemy) {
        CombatState st = state(List.of(observer, enemy), new ArrayList<>(), List.of());
        engine.resolve(st, cat, new FixedRandom());
        return row(st, attacker, enemy).getIntel();
    }

    private CombatState state(List<BattleStack> stacks, List<BattleVisibility> rows,
                              List<BattleActiveModifier> modifiers) {
        return state(stacks, rows, modifiers, 1);
    }

    private CombatState state(List<BattleStack> stacks, List<BattleVisibility> rows,
                              List<BattleActiveModifier> modifiers, int turn) {
        return new CombatState(turn, 4, List.of(attacker, defender), stacks, rows, new ArrayList<>(), modifiers);
    }

    private static List<BattleVisibility> rows(BattleSide observer, BattleStack target, double intel) {
        BattleVisibility v = new BattleVisibility();
        v.setObserverSide(observer);
        v.setTargetStack(target);
        v.setIntel(intel);
        return new ArrayList<>(List.of(v));
    }

    private static BattleActiveModifier modifier(BattleSide side, BattleStack stack, ModifierStat stat,
                                                 ModifierOperation op, double amount) {
        BattleActiveModifier m = new BattleActiveModifier();
        m.setSide(side);
        m.setStack(stack);
        m.setModifierSource(ModifierSource.ORDER);
        m.setSourceCode("TEST");
        m.setStat(stat);
        m.setOperation(op);
        m.setAmount(amount);
        m.setExpiresAtTurn(9999);
        return m;
    }

    private static ShipClass sized(ShipClass c, ShipSize size) {
        c.setSize(size);
        return c;
    }

    private static BattleVisibility row(CombatState st, BattleSide observer, BattleStack target) {
        return st.visibilities().stream()
                .filter(v -> v.getObserverSide() == observer && v.getTargetStack() == target)
                .findFirst().orElseThrow();
    }

}
