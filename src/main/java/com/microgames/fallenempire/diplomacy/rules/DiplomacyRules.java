package com.microgames.fallenempire.diplomacy.rules;

import java.util.ArrayList;
import java.util.List;

import com.microgames.fallenempire.game.rules.ImperialCalendar;

/**
 * Plazos y límites de la diplomacia (docs/plan-colonias.md P14b, borrador) y lo que impide cada orden. Puras.
 */
public final class DiplomacyRules {

    /** La guerra declarada vale tras este aviso. */
    public static final long WAR_NOTICE_SECONDS = ImperialCalendar.JORNADA_SECONDS;
    /** Un tratado roto (o una salida de alianza) deja de valer tras este aviso. */
    public static final long BREAK_NOTICE_SECONDS = ImperialCalendar.JORNADA_SECONDS;
    /** Una propuesta sin respuesta caduca tras este tiempo. */
    public static final long PROPOSAL_TTL_SECONDS = ImperialCalendar.CYCLE_SECONDS;
    public static final int MIN_NON_AGGRESSION_CYCLES = 1;
    public static final int MAX_NON_AGGRESSION_CYCLES = 14;
    public static final int DEFAULT_NON_AGGRESSION_CYCLES = 3;
    public static final int MIN_TRIBUTE_PERCENT = 5;
    public static final int MAX_TRIBUTE_PERCENT = 50;
    public static final int DEFAULT_TRIBUTE_PERCENT = 20;
    public static final int MAX_ALLIANCE_NAME = 40;

    public static final String SELF = "No puedes firmar tratados contigo mismo.";
    public static final String NOT_FREE = "Tu alianza no permite tratados libres: los firma su líder.";
    public static final String ALLIED = "Sois de la misma alianza.";
    public static final String VASSAL = "Un vasallo no puede declarar guerras.";
    public static final String ALREADY = "Ya tenéis ese tratado (o está propuesto).";
    public static final String AT_WAR = "Estáis en guerra: primero hay que firmar la paz.";
    public static final String NO_WAR = "La paz solo se firma estando en guerra.";
    public static final String BLOCKED_WAR = "Tenéis un tratado que impide la guerra: rómpelo antes.";
    public static final String NON_AGGRESSION_RANGE = "La no agresión dura entre " + MIN_NON_AGGRESSION_CYCLES + " y "
            + MAX_NON_AGGRESSION_CYCLES + " ciclos.";
    public static final String TRIBUTE_RANGE = "El tributo va del " + MIN_TRIBUTE_PERCENT + " al " + MAX_TRIBUTE_PERCENT
            + " %.";
    public static final String NOT_BREAKABLE = "Ese tratado no se puede romper.";
    public static final String NAME = "El nombre tiene entre 1 y " + MAX_ALLIANCE_NAME + " caracteres.";

    private DiplomacyRules() {
    }

    /** Lo que sabe una orden de tratado sobre los dos jugadores. */
    public record Situation(boolean self, boolean free, boolean allied, boolean vassal, boolean sameExists,
                            boolean atWar, boolean warBlocked) {
    }

    /** Errores al proponer un tratado (no la guerra). */
    public static List<String> propose(TreatyType type, Situation s, int cycles, int tribute) {
        List<String> out = common(s);
        if (!out.isEmpty()) {
            return out;
        }
        if (s.sameExists()) {
            out.add(ALREADY);
        }
        if (type == TreatyType.PEACE && !s.atWar()) {
            out.add(NO_WAR);
        }
        if (type != TreatyType.PEACE && s.atWar()) {
            out.add(AT_WAR);
        }
        if (type == TreatyType.NON_AGGRESSION
                && (cycles < MIN_NON_AGGRESSION_CYCLES || cycles > MAX_NON_AGGRESSION_CYCLES)) {
            out.add(NON_AGGRESSION_RANGE);
        }
        if (type == TreatyType.VASSALAGE && (tribute < MIN_TRIBUTE_PERCENT || tribute > MAX_TRIBUTE_PERCENT)) {
            out.add(TRIBUTE_RANGE);
        }
        return out;
    }

    /** Errores al declarar la guerra. */
    public static List<String> declareWar(Situation s) {
        List<String> out = common(s);
        if (!out.isEmpty()) {
            return out;
        }
        if (s.vassal()) {
            out.add(VASSAL);
        }
        if (s.atWar()) {
            out.add(ALREADY);
        }
        if (s.warBlocked()) {
            out.add(BLOCKED_WAR);
        }
        return out;
    }

    private static List<String> common(Situation s) {
        List<String> out = new ArrayList<>();
        if (s.self()) {
            out.add(SELF);
        } else if (!s.free()) {
            out.add(NOT_FREE);
        } else if (s.allied()) {
            out.add(ALLIED);
        }
        return out;
    }

    /** Errores al nombrar una alianza. */
    public static List<String> allianceName(String name) {
        return name == null || name.isBlank() || name.trim().length() > MAX_ALLIANCE_NAME ? List.of(NAME) : List.of();
    }
}