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

/** Piezas del modelo de inteligencia, cada una por separado, y cómo las junta target(). */
class IntelFormulasTest {

    @Test
    void theRequiredSignatureIsTheConeAtZeroAndDoublesWithTheDistance() {
        double d = IntelFormulas.doublingDistance(IntelFormulas.FREQUENCY_REFERENCE, 1);
        assertEquals(IntelFormulas.RADAR_DOUBLING_DISTANCE, d, 1e-9);
        assertEquals(3000, IntelFormulas.requiredSignature(3000, 0, 4, 1), 1e-9);
        assertEquals(6000, IntelFormulas.requiredSignature(3000, d, 4, 1), 1e-9);
        assertTrue(IntelFormulas.requiredSignature(3000, d, 4, 2) < 6000, "SENSOR_RANGE alarga la distancia");
        assertEquals(0, IntelFormulas.requiredSignature(0, 900, 4, 1));
    }

    @Test
    void moreFrequencyMeansShorterRangeButAHigherCeiling() {
        assertTrue(IntelFormulas.doublingDistance(6, 1) < IntelFormulas.doublingDistance(3, 1));
        assertEquals(65, IntelFormulas.ceiling(3), 1e-9);
        assertEquals(85, IntelFormulas.ceiling(5), 1e-9);
        assertEquals(IntelFormulas.CEILING_MAX, IntelFormulas.ceiling(20), 1e-9);
        assertEquals(0, IntelFormulas.ceiling(0), 1e-9);
    }

    @Test
    void aWiderConeScansFaster() {
        assertEquals(IntelFormulas.RADAR_SPEED, IntelFormulas.radarSpeed(IntelFormulas.CONE_REFERENCE, 1), 1e-12);
        assertTrue(IntelFormulas.radarSpeed(3000, 1) > IntelFormulas.radarSpeed(600, 1));
        assertEquals(IntelFormulas.RADAR_SPEED / 2, IntelFormulas.radarSpeed(IntelFormulas.CONE_REFERENCE, 0.5), 1e-12);
        assertEquals(0, IntelFormulas.radarSpeed(0, 1), 1e-12);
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
    void observeJoinsTheSignalTheSpeedAndTheCeiling() {
        // cono 3000 con potencia ×2: necesita 1500 a distancia 0; el blanco tiene 750 → señal √0,5
        Observation o = IntelFormulas.observe(0, 3000, 2, 3, 1, 750, 1, 5, 0, 1);
        assertEquals(Math.sqrt(0.5), o.signal(), 1e-12);
        assertEquals(IntelFormulas.radarSpeed(3000, 1), o.speed(), 1e-12, "la potencia no cambia la velocidad");
        assertEquals(IntelFormulas.ceiling(3), o.ceiling(), 1e-12);
        assertEquals(o.signal(), o.quality(), 1e-12);
    }

    @Test
    void theGroupSignatureGrowsByOnePointSixWithEachDoublingOfShips() {
        assertEquals(1.0, IntelFormulas.groupFactor(1), 1e-12);
        assertEquals(Math.pow(2, IntelFormulas.GROUP_EXPONENT), IntelFormulas.groupFactor(2), 1e-12);
        assertEquals(IntelFormulas.groupFactor(20) * Math.pow(2, IntelFormulas.GROUP_EXPONENT),
                IntelFormulas.groupFactor(40), 1e-9);
        assertEquals(0, IntelFormulas.groupFactor(0));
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
        Observation one = new Observation(0.6, 0.12, 1, 0);
        Observation forty = new Observation(0.6, 0.12, 40, 0);
        double gain = IntelFormulas.target(List.of(forty)).target() - IntelFormulas.target(List.of(one)).target();
        assertEquals(IntelFormulas.shipsBonus(40) * 0.6, gain, 1e-9);
        assertEquals(IntelFormulas.target(List.of(one)).scanSpeed(),
                IntelFormulas.target(List.of(forty)).scanSpeed(), 1e-12);   // las naves no aceleran
    }

    @Test
    void eachExtraObserverAddsHalfAsMuchAsThePreviousOne() {
        assertEquals(0, IntelFormulas.supportBonus(List.of()), 1e-12);
        assertEquals(3 + 1.5 + 0.75, IntelFormulas.supportBonus(List.of(1.0, 1.0, 1.0)), 1e-12);
        assertEquals(3 * 0.8 + 1.5 * 0.2, IntelFormulas.supportBonus(List.of(0.2, 0.8)), 1e-12);   // el mejor primero
    }

    @Test
    void theBigHideTheSmallUnlessTheFrequencyIsHigh() {
        assertEquals(1, IntelFormulas.clarity(500, 500, 3), 1e-12);                 // el mayor no se enmascara
        assertEquals(100 / 10000.0 * 3 * 1.5, IntelFormulas.clarity(100, 10000, 3), 1e-12);
        assertEquals(1, IntelFormulas.clarity(1000, 10000, 10), 1e-12);             // la frecuencia alta lo rompe
        assertEquals(35, IntelFormulas.maskedTarget(35, 0), 1e-12);                 // por debajo de 40, nada
        assertEquals(40 + 40 * 0.5, IntelFormulas.maskedTarget(80, 0.25), 1e-12);   // lo que pasa de 40 × √claridad
    }

    @Test
    void theZoneBulkOnlyRevealsAContactAndTheHigherWins() {
        IntelTarget zone = IntelTarget.NONE.withTarget(70);
        assertEquals(IntelFormulas.ZONE_CEILING, IntelFormulas.bulk(zone).target(), 1e-12);
        IntelTarget own = IntelTarget.NONE.withTarget(10);
        assertEquals(IntelFormulas.ZONE_CEILING, IntelFormulas.withZone(own, IntelFormulas.bulk(zone)).target(), 1e-12);
        IntelTarget clear = IntelTarget.NONE.withTarget(60);
        assertSame(clear, IntelFormulas.withZone(clear, IntelFormulas.bulk(zone)));
    }

    @Test
    void theTargetIsThePointsTimesTheQualityOfTheBestObserverMinusTheCounterweight() {
        Observation perfect = new Observation(1, 0.12, 1, 0);
        IntelTarget t = IntelFormulas.target(List.of(perfect));
        assertEquals(IntelFormulas.BASE_TARGET - IntelFormulas.COUNTERWEIGHT, t.target(), 1e-9);
        assertEquals(0.12, t.scanSpeed(), 1e-12);

        Observation weak = new Observation(0.5, 0.36, 1, 0);
        IntelTarget both = IntelFormulas.target(List.of(weak, perfect));
        assertEquals(1.0, both.quality(), 1e-12, "el mejor es el de más objetivo, no el más rápido");
        assertEquals(IntelFormulas.SUPPORT_BONUS * 0.5, both.supportBonus(), 1e-12);
    }

    @Test
    void theCeilingOfTheBestObserverCapsTheTarget() {
        Observation lowDetail = new Observation(1.5, 0.12, 40, 0, 1.0, 65);
        assertEquals(65, IntelFormulas.target(List.of(lowDetail)).target(), 1e-12);
        Observation sharper = new Observation(1.5, 0.12, 1, 0, 1.0, 95);
        assertEquals(1, IntelFormulas.target(List.of(lowDetail, sharper)).bestIndex(),
                "el mejor es el que más objetivo da con su techo");
    }

    @Test
    void theTargetSaysWhichObservationWasTheBest() {
        Observation weak = new Observation(0.5, 0.36, 1, 0);
        Observation perfect = new Observation(1, 0.12, 1, 0);
        assertEquals(1, IntelFormulas.target(List.of(weak, perfect)).bestIndex());
        assertEquals(0, IntelFormulas.target(List.of(perfect, weak)).bestIndex());
        assertEquals(IntelFormulas.NO_OBSERVER, IntelFormulas.target(List.of()).bestIndex());
    }

    @Test
    void aWeakDetectionStaysOutOfTheRadarAndTheTargetNeverPassesTheMaximum() {
        assertEquals(0, IntelFormulas.target(List.of(new Observation(0.1, 0.12, 1, 0))).target(), 1e-12);
        assertSame(IntelTarget.NONE, IntelFormulas.target(List.of()));
        assertEquals(100, IntelFormulas.target(List.of(new Observation(1.5, 0.12, 10, 50))).target(), 1e-12);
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
        assertEquals(0.75, new Observation(1, 0.12, 1, 0, 0.75, 100).quality(), 1e-12);
        assertEquals(1.0, new Observation(1, 0.12, 1, 0).quality(), 1e-12);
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
    void theShotPulseJumpsHalfTheWayAndNeverLowers() {
        assertEquals(0, IntelFormulas.volleyEmission(100, 0), 1e-12);
        assertEquals(100, IntelFormulas.volleyEmission(100, 1), 1e-12);
        assertEquals(100 * Math.pow(10, IntelFormulas.GROUP_EXPONENT), IntelFormulas.volleyEmission(100, 10), 1e-9);
        assertEquals(20 + (60 - 20) * IntelFormulas.PULSE_JUMP, IntelFormulas.pulsed(20, 60), 1e-12);
        assertEquals(70, IntelFormulas.pulsed(70, 60), 1e-12);   // si ya sabía más, nada
    }

}
