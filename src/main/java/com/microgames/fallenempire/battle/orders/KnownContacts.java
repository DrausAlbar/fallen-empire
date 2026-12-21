package com.microgames.fallenempire.battle.orders;

import com.microgames.fallenempire.battle.mechanics.movement.Movement;
import java.util.Collection;
import java.util.HashSet;
import java.util.Set;

import com.microgames.fallenempire.battle.combat.IntelLevel;
import com.microgames.fallenempire.battle.entities.BattleContact;
import com.microgames.fallenempire.battle.entities.BattleGhost;
import com.microgames.fallenempire.battle.entities.BattleStack;
import com.microgames.fallenempire.battle.entities.BattleVisibility;
import com.microgames.fallenempire.battle.missions.reconnaissance.Reconnaissance;

/**
 * Zonas donde un bando tiene contactos enemigos: los grupos que ve (al menos Reconnaissance.CONTACT_LEVEL), en la zona
 * por la que pasan; los recordados (BattleContact) y los fantasmas (BattleGhost), en la zona donde se vieron por
 * última vez. Es el alcance del reconocimiento. Pura: recibe las filas ya cargadas del bando observador.
 */
public final class KnownContacts {

    private KnownContacts() {
    }

    public static Set<Integer> zones(Collection<BattleVisibility> visible, Collection<BattleContact> remembered,
                                     Collection<BattleGhost> ghosts, int turn) {
        Set<Integer> zones = new HashSet<>();
        for (BattleVisibility v : visible) {
            BattleStack target = v.getTargetStack();
            if (target != null && target.getShipCount() > 0
                    && IntelLevel.reached(v.getIntel(), Reconnaissance.CONTACT_LEVEL)) {
                zones.add(Movement.zoneAt(target, turn));
            }
        }
        for (BattleContact c : remembered) {
            zones.add(c.getLastSeenZone());
        }
        for (BattleGhost g : ghosts) {
            zones.add(g.getLastSeenZone());
        }
        return zones;
    }
}
