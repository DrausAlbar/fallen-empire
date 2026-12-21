package com.microgames.fallenempire.battle.view;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.microgames.fallenempire.battle.dto.BattleView;
import com.microgames.fallenempire.battle.entities.ShipClass;
import com.microgames.fallenempire.battle.entities.ShipSize;

class CardGroupsTest {

    private static BattleView.UnitCard card(String name, int ships) {
        return new BattleView.UnitCard(null, name, "t", ships, 100, 100, null, null, false, true, false, -1, null,
                List.of(), null, null);
    }

    private static void add(Map<CardGroups.GroupKey, List<BattleView.UnitCard>> groups, CardGroups.GroupKey key,
                            BattleView.UnitCard card) {
        groups.computeIfAbsent(key, k -> new ArrayList<>()).add(card);
    }

    @Test
    void groupsGoBySizeThenUnknownClassesThenContactsThenGhosts() {
        ShipClass fighter = ViewFixtures.shipClass(1, "Caza", ShipSize.SMALL, 120, 10, 0);
        ShipClass battleship = ViewFixtures.shipClass(2, "Acorazado", ShipSize.LARGE, 14600, 900, 400);
        Map<CardGroups.GroupKey, List<BattleView.UnitCard>> groups = new HashMap<>();
        add(groups, CardGroups.GHOST_KEY, card("K09", 0));
        add(groups, CardGroups.CONTACT_KEY, card("K07", 0));
        add(groups, CardGroups.classKey(battleship), card("K01", 0));
        add(groups, CardGroups.sizeKey(ShipSize.SMALL), card("K03", 0));
        add(groups, CardGroups.classKey(fighter), card("K02", 0));

        List<String> labels = CardGroups.cardGroups(groups, false).stream().map(BattleView.CardGroup::label).toList();
        assertEquals(List.of("Caza", "Grupo " + ShipSize.SMALL.getLabel(), "Acorazado", "Contactos", "Últimos contactos"),
                labels);
    }

    @Test
    void cardsAreInNaturalNameOrderAndOwnGroupsAddTheirShips() {
        ShipClass cruiser = ViewFixtures.shipClass(3, "Crucero", ShipSize.MEDIUM, 4800, 100, 50);
        Map<CardGroups.GroupKey, List<BattleView.UnitCard>> groups = new HashMap<>();
        add(groups, CardGroups.classKey(cruiser), card("CR-10", 3));
        add(groups, CardGroups.classKey(cruiser), card("CR-2", 4));
        add(groups, CardGroups.classKey(cruiser), card("CR", 1));

        BattleView.CardGroup own = CardGroups.cardGroups(groups, true).get(0);
        assertEquals(List.of("CR", "CR-2", "CR-10"), own.cards().stream().map(BattleView.UnitCard::name).toList());
        assertEquals(8, own.ships());
        assertEquals(0, CardGroups.cardGroups(groups, false).get(0).ships());
    }
}
