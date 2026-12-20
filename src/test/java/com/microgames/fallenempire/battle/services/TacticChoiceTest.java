package com.microgames.fallenempire.battle.services;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.lang.reflect.Field;

import org.junit.jupiter.api.Test;

import com.microgames.fallenempire.battle.entities.BattleStack;
import com.microgames.fallenempire.battle.entities.ShipClass;
import com.microgames.fallenempire.battle.entities.Tactic;

/** Elegir una táctica: cancela la activa y la nueva se activa tras sus ticks de activación. */
class TacticChoiceTest {

    private final BattleTacticService service = new BattleTacticService(null, null);

    @Test
    void choosingAnotherTacticCancelsTheActiveOneAndStartsTheCountdown() {
        ShipClass cruiser = withId(new ShipClass(), 1L);
        Tactic standard = tactic(10L, cruiser, 12);
        Tactic other = tactic(11L, cruiser, 20);
        BattleStack s = new BattleStack();
        s.setShipClass(cruiser);
        s.setActiveTactic(standard);

        assertNull(service.choose(s, other, 100));
        assertNull(s.getActiveTactic());                   // la anterior se cancela al elegir
        assertEquals(other, s.getPendingTactic());
        assertEquals(120, s.getTacticReadyAtTurn());

        assertNull(service.choose(s, other, 105));         // volver a elegirla no reinicia la cuenta
        assertEquals(120, s.getTacticReadyAtTurn());
    }

    @Test
    void aTacticOfAnotherClassIsRejected() {
        ShipClass cruiser = withId(new ShipClass(), 1L);
        ShipClass fighter = withId(new ShipClass(), 2L);
        BattleStack s = new BattleStack();
        s.setShipClass(cruiser);
        assertNotNull(service.choose(s, tactic(12L, fighter, 12), 1));
        assertNull(s.getPendingTactic());
    }

    private static Tactic tactic(long id, ShipClass c, int ticks) {
        Tactic t = withId(new Tactic(), id);
        t.setShipClass(c);
        t.setActivationTicks(ticks);
        return t;
    }

    private static <T> T withId(T entity, long id) {
        try {
            Field f = entity.getClass().getDeclaredField("id");
            f.setAccessible(true);
            f.set(entity, id);
            return entity;
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }
}
