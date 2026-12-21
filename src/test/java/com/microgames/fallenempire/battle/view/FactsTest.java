package com.microgames.fallenempire.battle.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;

import com.microgames.fallenempire.battle.dto.BattleView;
import com.microgames.fallenempire.battle.entities.ModifierOperation;
import com.microgames.fallenempire.battle.entities.ModifierStat;
import com.microgames.fallenempire.battle.entities.OrderBehavior;
import com.microgames.fallenempire.battle.entities.OrderType;
import com.microgames.fallenempire.battle.entities.OrderTypeModifier;

class FactsTest {

    private static Map<String, String> byLabel(List<BattleView.Fact> facts) {
        return facts.stream().collect(Collectors.toMap(BattleView.Fact::label, BattleView.Fact::value, (a, b) -> a + " | " + b));
    }

    @Test
    void anOrderShowsItsDestinationCooldownAndModifiers() {
        OrderType advance = ViewFixtures.order(2, "Avance");
        advance.setBehavior(OrderBehavior.STANDARD);
        advance.setZoneOffset(2);
        OrderTypeModifier damage = new OrderTypeModifier();
        damage.setStat(ModifierStat.DAMAGE);
        damage.setOperation(ModifierOperation.MULTIPLY);
        damage.setAmount(1.2);
        damage.setOnStation(true);

        Map<String, String> facts = byLabel(Facts.orderFacts(advance, t -> List.of(damage)));
        assertEquals("grupo entero", facts.get("Naves"));
        assertEquals("2 zonas adelante", facts.get("Destino"));
        assertEquals("ninguno", facts.get("Enfriamiento"));
        assertEquals("×1,2 (en destino)", facts.get("Daño"));
    }

    @Test
    void missionsHaveTheirOwnFactsAndDoNotAskForModifiers() {
        OrderType bombing = ViewFixtures.order(8, "Bombardeo");
        bombing.setBehavior(OrderBehavior.BOMBING);
        List<BattleView.Fact> facts = Facts.orderFacts(bombing, t -> {
            throw new AssertionError("el bombardeo no lee modificadores");
        });
        assertTrue(byLabel(facts).containsKey("Si lo detectan"));
    }
}
