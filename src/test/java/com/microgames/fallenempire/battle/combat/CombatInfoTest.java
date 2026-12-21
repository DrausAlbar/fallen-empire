package com.microgames.fallenempire.battle.combat;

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
import com.microgames.fallenempire.battle.entities.IntelChannel;
import com.microgames.fallenempire.battle.entities.BattleActiveModifier;
import com.microgames.fallenempire.battle.entities.BattleSide;
import com.microgames.fallenempire.battle.entities.BattleStack;
import com.microgames.fallenempire.battle.entities.BattleVisibility;
import com.microgames.fallenempire.battle.entities.ModifierOperation;
import com.microgames.fallenempire.battle.entities.ModifierSource;
import com.microgames.fallenempire.battle.entities.SensorSweep;
import com.microgames.fallenempire.battle.entities.ModifierStat;
import com.microgames.fallenempire.battle.entities.SensorMode;
import com.microgames.fallenempire.battle.entities.ShipClass;
import com.microgames.fallenempire.battle.entities.ShipSize;
import com.microgames.fallenempire.battle.entities.SideRole;
import com.microgames.fallenempire.battle.entities.StackStatus;
import com.microgames.fallenempire.battle.mechanics.intel.IntelPhase;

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
    void theSignalFallsWithTheDistanceAndTheFocusedSweepSeesFarther() {
        BattleStack enemy = stack(20L, defender, cruiser, 4, 5);
        BattleStack nearObserver = stack(10L, attacker, cruiser, 3, 5);
        BattleStack farObserver = stack(10L, attacker, cruiser, 0, 5);
        IntelFormulas.IntelTarget near = expected(nearObserver, enemy);
        IntelFormulas.IntelTarget far = expected(farObserver, enemy);
        assertTrue(near.signal() > far.signal());
        assertTrue(near.target() > far.target());
        assertTrue(far.signal() < 1, "lejos, la señal resta");

        farObserver.setSensorSweep(SensorSweep.FOCUSED);
        IntelFormulas.IntelTarget focused = expected(farObserver, enemy);
        assertTrue(focused.target() > far.target(), "enfocado ve más lejos");
        assertTrue(focused.scanSpeed() < far.scanSpeed() * SensorSweep.FOCUSED.speedFactor() * 2.01,
                "pero barre más despacio (la señal sube como mucho ×2)");
        assertEquals(focused.target() * focused.scanSpeed(), intelAfterOneTick(farObserver, enemy), 1e-9);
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
        IntelFormulas.IntelTarget none = IntelFormulas.target(List.of(new IntelFormulas.Observation(0.1, 0.12, 1, 0)));
        assertEquals(0, none.target(), 1e-12);
        assertNull(IntelPhase.gatherer(List.of(stack(10L, attacker, cruiser, 0, 5)), none));
        assertNull(IntelPhase.gatherer(List.of(), IntelFormulas.IntelTarget.NONE));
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
    void aBigGroupInTheZoneHidesASmallOne() {
        BattleStack observer = stack(10L, attacker, cruiser, 4, 5);   // de cerca: lo ve por encima de Posicionando
        BattleStack enemy = stack(20L, defender, cruiser, 4, 20);
        double alone = intelAfterOneTick(observer, enemy);

        ShipClass giant = sized(shipClass(4L, "GIANT", 300, 0, 0, 4000, 30, 0.5), ShipSize.LARGE);
        BattleStack escort = stack(21L, defender, giant, 4, 5);     // un grupo enorme en la misma zona
        CombatState st = state(List.of(observer, enemy, escort), new ArrayList<>(), List.of());
        engine.resolve(st, cat, new FixedRandom());

        assertTrue(row(st, attacker, enemy).getIntel() < alone, "el grande esconde al pequeño");
    }

    @Test
    void beingTogetherRevealsAContactOfTheWholeZone() {
        BattleStack observer = stack(10L, attacker, cruiser, 0, 5);
        ShipClass tiny = sized(shipClass(5L, "TINY", 300, 0, 0, 1, 30, 0.5), ShipSize.SMALL);
        BattleStack enemy = stack(20L, defender, tiny, 8, 1);
        assertEquals(0, intelAfterOneTick(observer, enemy), 1e-9, "solo y lejos, fuera del radar");

        BattleStack crowd = stack(21L, defender, sized(shipClass(4L, "GIANT", 300, 0, 0, 4000, 30, 0.5),
                ShipSize.LARGE), 8, 20);
        CombatState st = state(List.of(observer, enemy, crowd), new ArrayList<>(), List.of());
        engine.resolve(st, cat, new FixedRandom());
        double intel = row(st, attacker, enemy).getIntel();
        assertTrue(intel > 0, "el bulto de su zona lo delata");
        assertTrue(intel <= IntelFormulas.ZONE_CEILING, "pero solo hasta Contacto");
    }

    @Test
    void theSensorEmissionMakesTheEmitterEasierToSee() {
        cruiser.setSensorElectronicSensitivity(10);   // el sensor pasivo del observador oye radares
        BattleStack observer = stack(10L, attacker, cruiser, 2, 5);
        BattleStack enemy = stack(20L, defender, cruiser, 4, 5);
        enemy.setSensorMode(SensorMode.PASSIVE);
        double silent = intelAfterOneTick(observer, enemy);

        ShipClass loud = sized(shipClass(3L, "LOUD", 300, 0, 0, 40, 30, 0.5), ShipSize.MEDIUM);
        loud.setSensorEmission(50);
        BattleStack emitter = stack(20L, defender, loud, 4, 5);
        emitter.setSensorMode(SensorMode.ACTIVE);
        assertTrue(intelAfterOneTick(observer, emitter) > silent, "su radar lo delata al pasivo enemigo");
    }

    @Test
    void inPassiveTheRadarIsOffAndOnlyEmissionsAreHeard() {
        ShipClass hot = sized(shipClass(3L, "HOT", 300, 0, 0, 40, 30, 0.5), ShipSize.MEDIUM);
        hot.setThermalEmission(500);
        BattleStack enemy = stack(20L, defender, hot, 4, 5);
        BattleStack active = stack(10L, attacker, cruiser, 2, 5);
        double withActive = intelAfterOneTick(active, enemy);

        BattleStack deaf = stack(10L, attacker, cruiser, 2, 5);
        deaf.setSensorMode(SensorMode.PASSIVE);
        assertEquals(0, intelAfterOneTick(deaf, enemy), 1e-9, "sin radar ni oído no se gana nada");

        cruiser.setSensorThermalSensitivity(100);   // ahora oye motores
        BattleStack listening = stack(10L, attacker, cruiser, 2, 5);
        listening.setSensorMode(SensorMode.PASSIVE);
        double heard = intelAfterOneTick(listening, enemy);
        assertTrue(heard > 0, "el pasivo oye el calor de sus motores");
        assertTrue(heard < withActive, "escuchar es más lento que barrer");
    }

    @Test
    void theRowRemembersTheChannelThatDetectsTheGroup() {
        assertEquals(IntelChannel.RADAR, IntelPhase.leadChannel(50, 30, 40));
        assertEquals(IntelChannel.ELECTRONIC, IntelPhase.leadChannel(0, 42, 30));
        assertEquals(IntelChannel.THERMAL, IntelPhase.leadChannel(10, 20, 62));

        BattleStack observer = stack(10L, attacker, cruiser, 2, 5);
        BattleStack enemy = stack(20L, defender, cruiser, 4, 5);
        CombatState st = state(List.of(observer, enemy), new ArrayList<>(), List.of());
        engine.resolve(st, cat, new FixedRandom());
        assertEquals(IntelChannel.RADAR, row(st, attacker, enemy).getDetectedBy());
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
        double groupSig = target.getShipClass().getSignature() * IntelFormulas.groupFactor(target.getShipCount());
        int distance = Math.abs(CENTERS[observer.getZoneIndex()] - CENTERS[target.getZoneIndex()]);
        IntelFormulas.Observation o = SensorProfile.of(observer.getShipClass()).observe(1.0, observer.getSensorSweep(), 1.0,
                distance, 1.0, groupSig, observer.getShipCount(), 0, 1.0);
        return IntelFormulas.target(List.of(o));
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
