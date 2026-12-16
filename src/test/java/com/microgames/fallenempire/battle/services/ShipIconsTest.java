package com.microgames.fallenempire.battle.services;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

import com.microgames.fallenempire.battle.entities.ShipClass;
import com.microgames.fallenempire.battle.entities.ShipSize;

class ShipIconsTest {

    private static ShipClass shipClass(String code, ShipSize size) {
        ShipClass c = new ShipClass();
        c.setCode(code);
        c.setSize(size);
        return c;
    }

    @Test
    void iconNamesComeFromTheClassCodeAndTheSize() {
        ShipClass fighter = shipClass("LIGHT_FIGHTER", ShipSize.SMALL);
        assertEquals("insignia-light-fighter", ShipIcons.insignia(fighter));
        assertEquals("silueta-light-fighter", ShipIcons.silhouette(fighter));
        assertEquals("contacto-small", ShipIcons.contact(fighter));
        assertEquals("contacto-large", ShipIcons.contact(shipClass("CAPITAL", ShipSize.LARGE)));
    }
}
