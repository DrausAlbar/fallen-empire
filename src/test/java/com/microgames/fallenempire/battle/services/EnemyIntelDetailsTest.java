package com.microgames.fallenempire.battle.services;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import com.microgames.fallenempire.battle.combat.IntelLevel;
import com.microgames.fallenempire.battle.entities.BattleStack;
import com.microgames.fallenempire.battle.entities.IntelChannel;
import com.microgames.fallenempire.battle.entities.SensorMode;
import com.microgames.fallenempire.battle.missions.reconnaissance.Reconnaissance;
import com.microgames.fallenempire.battle.view.EnemyCards;

/** Lo que muestra cada nivel con los sensores en dos canales, y el modo del reconocimiento que pide el jugador. */
class EnemyIntelDetailsTest {

    private static BattleStack enemy() {
        BattleStack e = new BattleStack();
        ReflectionTestUtils.setField(e, "id", 7L);
        e.setZoneIndex(4);
        e.setSensorMode(SensorMode.ACTIVE);
        return e;
    }

    private static final EnemyCards.EnemyContext CTX = new EnemyCards.EnemyContext(
            Map.of(7L, IntelChannel.THERMAL), Map.of(4, "Tierra de nadie"));

    @Test
    void eachLevelAddsItsDetail() {
        BattleStack e = enemy();
        assertEquals(List.of("detectado por térmica"),
                EnemyCards.enemyIntelDetails(e, IntelLevel.CONTACT, 1, CTX));
        assertEquals(List.of("detectado por térmica", "radar encendido"),
                EnemyCards.enemyIntelDetails(e, IntelLevel.POSITIONING, 1, CTX));
        List<String> analyzing = EnemyCards.enemyIntelDetails(e, IntelLevel.ANALYZING, 1, CTX);
        assertEquals(3, analyzing.size(), "parado: posición, sin rumbo");
        assertTrue(analyzing.get(2).startsWith("posición ") && analyzing.get(2).endsWith("(Tierra de nadie)"));
        e.setSensorMode(SensorMode.PASSIVE);
        assertEquals("radar apagado", EnemyCards.enemyIntelDetails(e, IntelLevel.POSITIONING, 1, CTX).get(1));
    }

    @Test
    void theReconModeIsPassiveUnlessActiveIsAsked() {
        assertEquals(SensorMode.ACTIVE, BattleOrderService.reconStationMode("ACTIVE"));
        assertEquals(Reconnaissance.DEFAULT_STATION_MODE, BattleOrderService.reconStationMode(null));
        assertEquals(Reconnaissance.DEFAULT_STATION_MODE, BattleOrderService.reconStationMode("LISTENING"));
    }
}
