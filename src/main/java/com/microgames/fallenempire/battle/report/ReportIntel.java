package com.microgames.fallenempire.battle.report;

import com.microgames.fallenempire.battle.combat.IntelLevel;
import com.microgames.fallenempire.battle.entities.SideRole;

/**
 * Lo que un bando sabe de un grupo para el informe: de los propios, todo; de los enemigos, según la inteligencia que
 * tiene de ellos (IntelLevel). Cada regla en su función.
 */
final class ReportIntel {

    /** Nombre de un grupo enemigo del que no hay ni contacto. */
    static final String UNKNOWN = "Desconocido";
    /** Clase de un grupo cuya clase no se conoce. */
    static final String UNKNOWN_CLASS = "Clase desconocida";

    private ReportIntel() {
    }

    static boolean own(ReportStack s, SideRole viewer) {
        return s.role() == viewer;
    }

    /** Se sabe que el grupo existe (y se le ve caer): desde Contacto. */
    static boolean seen(ReportStack s, SideRole viewer) {
        return own(s, viewer) || IntelLevel.reached(s.seenByEnemy(), IntelLevel.CONTACT);
    }

    /** Se conoce su clase: desde Escaneando. */
    static boolean classKnown(ReportStack s, SideRole viewer) {
        return own(s, viewer) || IntelLevel.reached(s.seenByEnemy(), IntelLevel.SCANNING);
    }

    /** Se conocen sus naves exactas, su casco y su escudo: desde Evaluando. */
    static boolean statusKnown(ReportStack s, SideRole viewer) {
        return own(s, viewer) || IntelLevel.reached(s.seenByEnemy(), IntelLevel.EVALUATING);
    }

    /** Cómo lo nombra quien lee: propio por su nombre, enemigo por su indicativo (o "Desconocido"). */
    static String label(ReportStack s, SideRole viewer) {
        if (own(s, viewer)) {
            return s.name();
        }
        return seen(s, viewer) ? s.callsign() : UNKNOWN;
    }

    /** Su clase si se conoce; si no, null. */
    static String knownClass(ReportStack s, SideRole viewer) {
        return classKnown(s, viewer) ? s.className() : null;
    }
}
