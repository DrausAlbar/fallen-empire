package com.microgames.fallenempire.battle.combat;

import com.microgames.fallenempire.battle.entities.BattleContact;
import com.microgames.fallenempire.battle.entities.BattleStack;

/**
 * Herencia de información: qué se queda de lo que se supo de un grupo enemigo cuando su información baja.
 * <ul>
 *   <li>Se mantiene (sigue siendo cierto): el tamaño, desde que deja de ser furtivo (15), y la clase, desde que se le
 *       fija la posición (30).</li>
 *   <li>Se conserva como último dato, con su antigüedad: el número de naves visto con la posición fijada (30) y el casco y
 *       el escudo vistos con su estado (75).</li>
 *   <li>Se pierde: el enfriamiento de sus armas (información completa, 90), que solo vale en el momento.</li>
 * </ul>
 * Bajo Contacto el grupo es furtivo y no sale en el mapa; si ya se le vio, queda su último contacto en la zona donde se le
 * vio, durante GHOST_TURNS turnos. Puro: sin repositorios.
 */
public final class ContactMemory {

    /** Turnos que se mantiene en el mapa el último contacto de un grupo que se ha vuelto furtivo. */
    public static final int GHOST_TURNS = 20;

    private ContactMemory() {
    }

    /** Si el grupo sale en el mapa con esa información (si no, es furtivo). */
    public static boolean visible(double info) {
        return IntelLevel.reached(info, IntelLevel.CONTACT);
    }

    /**
     * Apunta lo que el observador sabe ahora del grupo. Devuelve false (sin tocar nada) si el grupo es furtivo: el
     * contacto se queda con lo último que se supo.
     */
    public static boolean record(BattleContact c, BattleStack target, double info, int zone, int turn) {
        if (!visible(info)) {
            return false;
        }
        c.setSize(target.getShipClass().getSize());
        c.setLastSeenTurn(turn);
        c.setLastSeenZone(zone);
        if (IntelLevel.reached(info, IntelLevel.SCANNING)) {
            c.setKnownClass(target.getShipClass());
        }
        if (IntelLevel.reached(info, IntelLevel.ANALYZING)) {
            c.setCountSeen(target.getShipCount());
            c.setCountInfo(info);
            c.setCountTurn(turn);
        }
        if (IntelLevel.reached(info, IntelLevel.EVALUATING)) {
            c.setHullPercent(percent(target.getHullPool(),
                    (double) target.getShipCount() * target.getShipClass().getHull()));
            c.setShieldPercent(percent(target.getShieldPool(),
                    (double) target.getShipCount() * target.getShipClass().getShield()));
            c.setStatusTurn(turn);
        }
        return true;
    }

    /**
     * Si el último contacto se muestra en el mapa: el grupo es furtivo (o ya no existe) y no hace más de GHOST_TURNS
     * turnos que se le vio. lastResolvedTurn es el último turno resuelto.
     */
    public static boolean showsGhost(BattleContact c, boolean stackVisible, int lastResolvedTurn) {
        return !stackVisible && c.getLastSeenTurn() > 0 && lastResolvedTurn - c.getLastSeenTurn() <= GHOST_TURNS;
    }

    /** Copia el contacto para un grupo nuevo (la parte que se separa sabe lo mismo que el grupo del que sale). */
    public static void copy(BattleContact from, BattleContact to) {
        to.setSize(from.getSize());
        to.setKnownClass(from.getKnownClass());
        to.setLastSeenTurn(from.getLastSeenTurn());
        to.setLastSeenZone(from.getLastSeenZone());
        to.setCountSeen(from.getCountSeen());
        to.setCountInfo(from.getCountInfo());
        to.setCountTurn(from.getCountTurn());
        to.setHullPercent(from.getHullPercent());
        to.setShieldPercent(from.getShieldPercent());
        to.setStatusTurn(from.getStatusTurn());
    }

    private static int percent(double value, double max) {
        if (max <= 0) {
            return 100;
        }
        return (int) Math.max(0, Math.min(100, Math.round(value / max * 100)));
    }
}
