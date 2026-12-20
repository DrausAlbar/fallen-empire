package com.microgames.fallenempire.battle.combat;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.microgames.fallenempire.battle.combat.IntelFormulas.IntelTarget;
import com.microgames.fallenempire.battle.combat.IntelFormulas.Observation;
import com.microgames.fallenempire.battle.entities.ShipSize;

/** Piezas del modelo de inteligencia, cada una por separado, y cómo las junta target(). */
class IntelFormulasTest {

    @Test
    void theTuningIsOneAtTheOptimumAndFallsWithItsOwnToleranceOnEachSide() {
        assertEquals(1.0, IntelFormulas.tuning(5, 5, 1, 3), 1e-12);
        assertEquals(Math.exp(-0.5), IntelFormulas.tuning(4, 5, 1, 3), 1e-12);
        assertEquals(Math.exp(-0.5), IntelFormulas.tuning(8, 5, 1, 3), 1e-12);
    }

    @Test
    void theFocusIsBestAtItsDistanceAndFallsFasterBeyondIt() {
        assertEquals(1.0, IntelFormulas.focusMatch(900, 900, 1), 1e-12);
        double nearer = IntelFormulas.focusMatch(300, 900, 1);
        double farther = IntelFormulas.focusMatch(1500, 900, 1);
        assertTrue(nearer > farther, "600 por delante del foco se ve mejor que 600 más allá");
        assertTrue(IntelFormulas.focusMatch(1500, 900, 1.3) > farther, "SENSOR_RANGE ensancha la tolerancia");
    }

    @Test
    void theRequiredSignatureIsTheAmplitudeAtTheFocusAndDoublesWithTheDistance() {
        double d = IntelFormulas.SIGNAL_DOUBLING_DISTANCE;
        assertEquals(4800, IntelFormulas.requiredSignature(4800, 900, 900, 1), 1e-9);
        assertEquals(9600, IntelFormulas.requiredSignature(4800, 900 + d, 900, 1), 1e-9);
        assertEquals(2400, IntelFormulas.requiredSignature(4800, 900 - d, 900, 1), 1e-9);
        assertTrue(IntelFormulas.requiredSignature(4800, 900 + d, 900, 2) < 9600, "SENSOR_RANGE alarga la distancia");
        assertEquals(0, IntelFormulas.requiredSignature(0, 900, 900, 1));
    }

    @Test
    void theSignalIsAPositiveOrNegativeMultiplierWithACap() {
        assertEquals(1.0, IntelFormulas.signal(4800, 4800), 1e-12);
        assertEquals(Math.sqrt(2), IntelFormulas.signal(9600, 4800), 1e-12);
        assertEquals(Math.sqrt(0.5), IntelFormulas.signal(2400, 4800), 1e-12);
        assertEquals(IntelFormulas.SIGNAL_MAX, IntelFormulas.signal(1e9, 4800), 1e-12);
        assertEquals(0, IntelFormulas.signal(0, 4800));
    }

    @Test
    void observeJoinsTheFocusAndTheSignal() {
        IntelFormulas.Observation o = IntelFormulas.observe(900, 900, 4800, 1, 2400, 3, 5, 0, 1);
        assertEquals(1.0, o.focus(), 1e-12);
        assertEquals(Math.sqrt(0.5), o.signal(), 1e-12);
        assertEquals(o.focus() * o.signal(), o.quality(), 1e-12);
    }

    @Test
    void theGroupSignatureGrowsWithTheSquareRootOfItsShips() {
        assertEquals(1.0, IntelFormulas.groupSignatureFactor(ShipSize.SMALL, 10), 1e-12);
        assertEquals(2.0, IntelFormulas.groupSignatureFactor(ShipSize.SMALL, 40), 1e-12);
        assertEquals(1.0, IntelFormulas.groupSignatureFactor(ShipSize.MEDIUM, 5), 1e-12);
        assertEquals(1.0, IntelFormulas.groupSignatureFactor(ShipSize.LARGE, 2), 1e-12);
        assertEquals(0, IntelFormulas.groupSignatureFactor(ShipSize.SMALL, 0));
    }

    @Test
    void theShipsBonusStartsAtZeroAndGrowsLogarithmicallyWithoutCap() {
        assertEquals(0, IntelFormulas.shipsBonus(1), 1e-12);
        assertEquals(0, IntelFormulas.shipsBonus(0), 1e-12);   // sin naves, como una
        assertEquals(6.3, IntelFormulas.shipsBonus(5), 0.05);
        assertEquals(9.0, IntelFormulas.shipsBonus(10), 0.05);
        assertEquals(14.5, IntelFormulas.shipsBonus(40), 0.05);
        assertTrue(IntelFormulas.shipsBonus(100) > IntelFormulas.shipsBonus(40));   // sin techo
    }

    @Test
    void eachDoublingOfShipsAddsTheSameBonus() {
        double step = IntelFormulas.SHIPS_BONUS_FACTOR * Math.log(2);
        assertEquals(step, IntelFormulas.shipsBonus(2) - IntelFormulas.shipsBonus(1), 1e-9);
        assertEquals(step, IntelFormulas.shipsBonus(40) - IntelFormulas.shipsBonus(20), 1e-9);
    }

    @Test
    void theShipsBonusShareIsOneWithTheReferenceShipsAndCanPassIt() {
        assertEquals(1.0, IntelFormulas.shipsBonusShare(IntelFormulas.SHIPS_BONUS_REFERENCE), 1e-12);
        assertEquals(0, IntelFormulas.shipsBonusShare(1), 1e-12);
        assertTrue(IntelFormulas.shipsBonusShare(40) > 1.0);
    }

    @Test
    void aBiggerObserverGroupRaisesTheTargetByItsBonusTimesQuality() {
        Observation one = new Observation(1.0, 0.6, 3, 1, 0);
        Observation forty = new Observation(1.0, 0.6, 3, 40, 0);
        double gain = IntelFormulas.target(List.of(forty), 0).target() - IntelFormulas.target(List.of(one), 0).target();
        assertEquals(IntelFormulas.shipsBonus(40) * 0.6, gain, 1e-9);
        assertEquals(IntelFormulas.target(List.of(one), 0).scanSpeed(),
                IntelFormulas.target(List.of(forty), 0).scanSpeed(), 1e-12);   // las naves no aceleran
    }

    @Test
    void eachExtraObserverAddsHalfAsMuchAsThePreviousOne() {
        assertEquals(0, IntelFormulas.supportBonus(List.of()), 1e-12);
        assertEquals(3 + 1.5 + 0.75, IntelFormulas.supportBonus(List.of(1.0, 1.0, 1.0)), 1e-12);
        assertEquals(3 * 0.8 + 1.5 * 0.2, IntelFormulas.supportBonus(List.of(0.2, 0.8)), 1e-12);   // el mejor primero
    }

    @Test
    void theActivityGrowsTowardsItsMaximum() {
        assertEquals(0, IntelFormulas.activityBonus(0), 1e-12);
        assertEquals(IntelFormulas.ACTIVITY_TARGET_BONUS * (1 - Math.exp(-1)),
                IntelFormulas.activityBonus(IntelFormulas.ACTIVITY_SCALE), 1e-9);
        assertTrue(IntelFormulas.activitySpeedFactor(1e9) <= 1 + IntelFormulas.ACTIVITY_SPEED_BONUS + 1e-12);
    }

    @Test
    void theTargetIsThePointsTimesTheQualityOfTheBestObserverMinusTheCounterweight() {
        Observation perfect = new Observation(1, 1, 3, 1, 0);
        IntelTarget t = IntelFormulas.target(List.of(perfect), 0);
        assertEquals(IntelFormulas.BASE_TARGET - IntelFormulas.COUNTERWEIGHT, t.target(), 1e-9);
        assertEquals(3 * IntelFormulas.FREQUENCY_SCALE, t.scanSpeed(), 1e-12);

        Observation weak = new Observation(0.5, 1, 9, 1, 0);
        IntelTarget both = IntelFormulas.target(List.of(weak, perfect), 0);
        assertEquals(1.0, both.quality(), 1e-12, "el mejor es el de más puntos, no el más rápido");
        assertEquals(IntelFormulas.SUPPORT_BONUS * 0.5, both.supportBonus(), 1e-12);
    }

    @Test
    void theTargetSaysWhichObservationWasTheBest() {
        Observation weak = new Observation(0.5, 1, 9, 1, 0);
        Observation perfect = new Observation(1, 1, 3, 1, 0);
        assertEquals(1, IntelFormulas.target(List.of(weak, perfect), 0).bestIndex());
        assertEquals(0, IntelFormulas.target(List.of(perfect, weak), 0).bestIndex());
        assertEquals(IntelFormulas.NO_OBSERVER, IntelFormulas.target(List.of(), 0).bestIndex());
    }

    @Test
    void aWeakDetectionStaysOutOfTheRadarAndTheTargetNeverPassesTheMaximum() {
        assertEquals(0, IntelFormulas.target(List.of(new Observation(0.1, 1, 3, 1, 0)), 0).target(), 1e-12);
        assertSame(IntelTarget.NONE, IntelFormulas.target(List.of(), 0));
        assertEquals(100, IntelFormulas.target(List.of(new Observation(1, 1.5, 3, 10, 50)), 1e9).target(), 1e-12);
    }

    @Test
    void theStepRisesAtTheObserverSpeedAndFallsAtTheDecayRate() {
        assertEquals(10, IntelFormulas.step(0, 50, 0.2, 1), 1e-12);
        double rate = IntelFormulas.DECAY_RATE + IntelFormulas.DECAY_LOST_RATE * (1 - 20 / 50.0);
        assertEquals(50 - rate * 30, IntelFormulas.step(50, 20, 0.9, 1), 1e-12);
        assertEquals(50 - 2 * rate * 30, IntelFormulas.step(50, 20, 0.9, 2), 1e-12);
        assertEquals(100, IntelFormulas.step(100, 100, 1, 1), 1e-12);
    }

    @Test
    void theLossIsFasterTheMoreOfTheGainIsLostButNeverReachesTheTargetAtOnce() {
        assertEquals(IntelFormulas.DECAY_RATE, IntelFormulas.lossRate(50, 50, 1), 1e-12);
        assertEquals(IntelFormulas.DECAY_RATE + IntelFormulas.DECAY_LOST_RATE, IntelFormulas.lossRate(50, 0, 1), 1e-12);
        assertTrue(IntelFormulas.lossRate(50, 25, 1) < IntelFormulas.lossRate(50, 0, 1));
        assertEquals(IntelFormulas.MAX_DECAY_RATE, IntelFormulas.lossRate(50, 0, 10), 1e-12);
        assertTrue(IntelFormulas.step(95, 0, 1, 10) > 0, "ni con mucha pérdida llega a 0 en un tick");
    }

    @Test
    void thePassiveModeLowersTheQuality() {
        assertEquals(0.75, new Observation(1, 1, 3, 1, 0, 0.75).quality(), 1e-12);
        assertEquals(1.0, new Observation(1, 1, 3, 1, 0).quality(), 1e-12);
    }

    @Test
    void theShownRangesAlwaysContainTheRealValueAndNarrowWithTheIntel() {
        assertNull(IntelFormulas.countRange(10, 50, 0.5));
        assertArrayEquals(new int[] { 10, 10 }, IntelFormulas.countRange(10, 90, 0.3));
        for (double u : new double[] { 0, 0.3, 1 }) {
            int[] r = IntelFormulas.countRange(10, 60, u);
            assertTrue(r[0] <= 10 && r[1] >= 10);
        }
        assertNull(IntelFormulas.signatureRange(4800, 10, 0.5));
        assertEquals(IntelFormulas.SIGNATURE_ERROR_AT_CONTACT, IntelFormulas.signatureError(20), 1e-12);
        assertEquals(0, IntelFormulas.signatureError(40), 1e-12);
    }

    @Test
    void theLevelsFollowTheThresholds() {
        assertEquals(IntelLevel.STEALTH, IntelLevel.of(19.9));
        assertEquals(IntelLevel.CONTACT, IntelLevel.of(20));
        assertEquals(IntelLevel.POSITIONING, IntelLevel.of(40));
        assertEquals(IntelLevel.ANALYZING, IntelLevel.of(60));
        assertEquals(IntelLevel.SCANNING, IntelLevel.of(80));
        assertEquals(IntelLevel.EVALUATING, IntelLevel.of(90));
        assertEquals(IntelLevel.COMPLETE, IntelLevel.of(95));
    }

    @Test
    void eachShotClosesPartOfTheGapToTheRevealCap() {
        // 1 disparo al 10 %: de 0 a 6 (10 % de 60)
        assertEquals(6.0, IntelFormulas.revealed(0, 60, 10, 1), 1e-9);
        // 2 disparos: 60 × (1 − 0,9²) = 11,4
        assertEquals(11.4, IntelFormulas.revealed(0, 60, 10, 2), 1e-9);
        // satura: muchos disparos se acercan al tope sin pasarlo
        double many = IntelFormulas.revealed(0, 60, 10, 200);
        assertTrue(many < 60 && many > 59.99);
        // si ya sabía más que el tope, no cambia
        assertEquals(70.0, IntelFormulas.revealed(70, 60, 10, 5), 1e-9);
        assertEquals(20.0, IntelFormulas.revealed(20, 60, 10, 0), 1e-9);
    }
}
