package com.microgames.fallenempire.battle.services;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.microgames.fallenempire.battle.dto.BattleView;
import com.microgames.fallenempire.battle.entities.BattleVisibility;
import com.microgames.fallenempire.battle.entities.IntelChannel;

/** Fuentes de señal de un contacto: la señal bruta de cada canal y la que manda. */
class SignalViewsTest {

    @Test
    void eachChannelShowsItsRawSignalAndTheLeadIsMarked() {
        BattleVisibility v = new BattleVisibility();
        v.setRadarSignal(0.5);
        v.setThermalSignal(1.836);
        v.setDetectedBy(IntelChannel.THERMAL);

        List<BattleView.SignalView> s = SignalViews.of(v);

        assertEquals(5, s.size());
        assertEquals("×0,50", s.get(0).value());
        assertTrue(s.get(0).heard());
        assertFalse(s.get(0).lead());
        assertEquals("—", s.get(1).value(), "electrónica: sin señal");
        assertFalse(s.get(1).heard());
        assertEquals("×1,84", s.get(2).value());
        assertTrue(s.get(2).lead(), "la térmica da el objetivo");
    }
}
