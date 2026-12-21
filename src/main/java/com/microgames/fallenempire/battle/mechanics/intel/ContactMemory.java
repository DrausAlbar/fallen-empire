package com.microgames.fallenempire.battle.mechanics.intel;

import com.microgames.fallenempire.battle.entities.BattleContact;
import com.microgames.fallenempire.battle.entities.BattleGhost;
import com.microgames.fallenempire.battle.entities.BattleStack;
import com.microgames.fallenempire.battle.combat.IntelLevel;

/**
 * Herencia de información: qué se queda de lo que se supo de un grupo enemigo cuando su información baja (umbrales de
 * IntelLevel).
 * <ul>
 *   <li>Se mantiene (sigue siendo cierto): el tamaño, desde Posicionando (40), y la clase, desde Escaneando (80).</li>
 *   <li>Se conserva como último dato, con su antigüedad, durante STALE_TURNS: el número de naves visto desde Analizando
 *       (60) y el casco y el escudo vistos desde Evaluando (90). Pasado ese tiempo se borran (expire).</li>
 *   <li>Se pierde: el enfriamiento de sus armas (Completado, 95), que solo vale en el momento.</li>
 * </ul>
 * Bajo Contacto (20) el grupo es furtivo y no sale en el mapa; si ya se le vio, queda su último contacto en la zona donde
 * se le vio durante GHOST_TURNS. Si reaparece mientras tanto, el último contacto se queda en el mapa (toGhost) y el
 * grupo sale con un indicativo nuevo y sin memoria (forget): el observador no sabe que es el mismo. Puro: sin
 * repositorios.
 */
public final class ContactMemory {

    /** UT que se mantiene en el mapa el último contacto de un grupo que se ha vuelto furtivo. */
    public static final int GHOST_TURNS = 15;
    /** UT que se conserva un último dato (número de naves, casco y escudo) desde que se vio. */
    public static final int STALE_TURNS = 15;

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
        c.setLastSeenTurn(turn);
        c.setLastSeenZone(zone);
        if (IntelLevel.reached(info, IntelLevel.POSITIONING)) {
            c.setSize(target.getShipClass().getSize());
        }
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

    // ---------- Caducidad de los últimos datos ----------

    /** Si un último dato visto en seenTurn sigue valiendo en now (no han pasado más de STALE_TURNS). */
    public static boolean fresh(Integer seenTurn, int now) {
        return seenTurn != null && now - seenTurn <= STALE_TURNS;
    }

    /** Borra los últimos datos caducados (naves; casco y escudo). Devuelve true si ha borrado algo. */
    public static boolean expire(BattleContact c, int now) {
        boolean changed = false;
        if (c.getCountTurn() != null && !fresh(c.getCountTurn(), now)) {
            clearCount(c);
            changed = true;
        }
        if (c.getStatusTurn() != null && !fresh(c.getStatusTurn(), now)) {
            clearStatus(c);
            changed = true;
        }
        return changed;
    }

    // ---------- Último contacto (fantasma) ----------

    /** Si un último contacto visto en lastSeenTurn sigue en el mapa en now. 0 = nunca visto. */
    public static boolean ghostAlive(int lastSeenTurn, int now) {
        return lastSeenTurn > 0 && now - lastSeenTurn <= GHOST_TURNS;
    }

    /**
     * Si el último contacto se muestra en el mapa: el grupo es furtivo (o ya no existe) y no hace más de GHOST_TURNS
     * que se le vio. lastResolvedTurn es el último turno resuelto.
     */
    public static boolean showsGhost(BattleContact c, boolean stackVisible, int lastResolvedTurn) {
        return !stackVisible && ghostAlive(c.getLastSeenTurn(), lastResolvedTurn);
    }

    /** Si el grupo vuelve a verse en turn tras haber sido furtivo al menos un turno (ya se le había visto antes). */
    public static boolean reappears(BattleContact c, int turn) {
        return c.getLastSeenTurn() > 0 && turn - c.getLastSeenTurn() > 1;
    }

    /** El último contacto del grupo como fantasma suelto, para que siga en el mapa aunque el grupo reaparezca. */
    public static BattleGhost toGhost(BattleContact c) {
        BattleGhost g = new BattleGhost();
        g.setObserverSide(c.getObserverSide());
        g.setTargetStackId(c.getTargetStackId());
        g.setAlias(c.getAlias());
        g.setSize(c.getSize());
        g.setKnownClass(c.getKnownClass());
        g.setLastSeenTurn(c.getLastSeenTurn());
        g.setLastSeenZone(c.getLastSeenZone());
        g.setCountSeen(c.getCountSeen());
        g.setCountInfo(c.getCountInfo());
        g.setCountTurn(c.getCountTurn());
        return g;
    }

    /** El grupo reaparece como un contacto nuevo: otro indicativo y nada de lo que se sabía. */
    public static void forget(BattleContact c) {
        c.setAlias(c.getAlias() + 1);
        c.setSize(null);
        c.setKnownClass(null);
        clearCount(c);
        clearStatus(c);
    }

    /** Copia el contacto para un grupo nuevo (la parte que se separa sabe lo mismo que el grupo del que sale). */
    public static void copy(BattleContact from, BattleContact to) {
        to.setAlias(from.getAlias());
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

    private static void clearCount(BattleContact c) {
        c.setCountSeen(null);
        c.setCountInfo(null);
        c.setCountTurn(null);
    }

    private static void clearStatus(BattleContact c) {
        c.setHullPercent(null);
        c.setShieldPercent(null);
        c.setStatusTurn(null);
    }

    private static int percent(double value, double max) {
        if (max <= 0) {
            return 100;
        }
        return (int) Math.max(0, Math.min(100, Math.round(value / max * 100)));
    }
}
