package com.microgames.fallenempire.diplomacy.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

/** Validación de las órdenes de diplomacia (paso 11). */
class DiplomacyRulesTest {

    private static DiplomacyRules.Situation free() {
        return new DiplomacyRules.Situation(false, true, false, false, false, false, false);
    }

    @Test
    void unTratadoNormalSePropone() {
        assertTrue(DiplomacyRules.propose(TreatyType.TRADE, free(), 0, 0).isEmpty());
    }

    @Test
    void consigoMismoSinLibertadOAliadosNo() {
        assertEquals(List.of(DiplomacyRules.SELF), DiplomacyRules.propose(TreatyType.TRADE,
                new DiplomacyRules.Situation(true, true, false, false, false, false, false), 0, 0));
        assertEquals(List.of(DiplomacyRules.NOT_FREE), DiplomacyRules.propose(TreatyType.TRADE,
                new DiplomacyRules.Situation(false, false, false, false, false, false, false), 0, 0));
        assertEquals(List.of(DiplomacyRules.ALLIED), DiplomacyRules.declareWar(
                new DiplomacyRules.Situation(false, true, true, false, false, false, false)));
    }

    @Test
    void laPazSoloEnGuerraYNadaMasEnGuerra() {
        assertEquals(List.of(DiplomacyRules.NO_WAR), DiplomacyRules.propose(TreatyType.PEACE, free(), 0, 0));
        DiplomacyRules.Situation war = new DiplomacyRules.Situation(false, true, false, false, false, true, false);
        assertTrue(DiplomacyRules.propose(TreatyType.PEACE, war, 0, 0).isEmpty());
        assertEquals(List.of(DiplomacyRules.AT_WAR), DiplomacyRules.propose(TreatyType.PASSAGE, war, 0, 0));
    }

    @Test
    void plazosYTributoDentroDeSusLimites() {
        assertEquals(List.of(DiplomacyRules.NON_AGGRESSION_RANGE), DiplomacyRules.propose(TreatyType.NON_AGGRESSION,
                free(), DiplomacyRules.MAX_NON_AGGRESSION_CYCLES + 1, 0));
        assertEquals(List.of(DiplomacyRules.TRIBUTE_RANGE), DiplomacyRules.propose(TreatyType.VASSALAGE, free(), 0,
                DiplomacyRules.MIN_TRIBUTE_PERCENT - 1));
        assertTrue(DiplomacyRules.propose(TreatyType.VASSALAGE, free(), 0, DiplomacyRules.DEFAULT_TRIBUTE_PERCENT)
                .isEmpty());
    }

    @Test
    void laGuerraNoLaDeclaraUnVasalloNiConTratadosQueLaImpiden() {
        assertTrue(DiplomacyRules.declareWar(free()).isEmpty());
        assertEquals(List.of(DiplomacyRules.VASSAL), DiplomacyRules.declareWar(
                new DiplomacyRules.Situation(false, true, false, true, false, false, false)));
        assertEquals(List.of(DiplomacyRules.BLOCKED_WAR), DiplomacyRules.declareWar(
                new DiplomacyRules.Situation(false, true, false, false, false, false, true)));
        assertEquals(List.of(DiplomacyRules.ALREADY), DiplomacyRules.declareWar(
                new DiplomacyRules.Situation(false, true, false, false, false, true, false)));
    }

    @Test
    void nombreDeAlianza() {
        assertEquals(List.of(DiplomacyRules.NAME), DiplomacyRules.allianceName("  "));
        assertEquals(List.of(DiplomacyRules.NAME), DiplomacyRules.allianceName("x".repeat(41)));
        assertTrue(DiplomacyRules.allianceName("Liga del Norte").isEmpty());
    }

    @Test
    void queTratadosImpidenLaGuerraYCualesSeRompen() {
        assertTrue(TreatyType.NON_AGGRESSION.blocksWar());
        assertTrue(!TreatyType.NON_AGGRESSION.breakable());
        assertTrue(!TreatyType.WAR.proposed());
        assertTrue(TreatyType.PASSAGE.breakable() && !TreatyType.PASSAGE.blocksWar());
    }
}
