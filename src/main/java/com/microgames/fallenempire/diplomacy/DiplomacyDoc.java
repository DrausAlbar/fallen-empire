package com.microgames.fallenempire.diplomacy;

import static com.microgames.fallenempire.battle.core.doc.DocText.rule;
import static com.microgames.fallenempire.battle.core.doc.DocText.section;

import java.util.ArrayList;
import java.util.List;

import com.microgames.fallenempire.battle.core.doc.DocRule;
import com.microgames.fallenempire.battle.core.doc.DocSection;
import com.microgames.fallenempire.diplomacy.rules.DiplomacyRules;
import com.microgames.fallenempire.diplomacy.rules.TreatyType;
import com.microgames.fallenempire.game.rules.ImperialCalendar;

/** Ficha de la pestaña Mecánicas (modo colonias): diplomacia entre jugadores, tratados y alianzas (paso 11). */
public final class DiplomacyDoc {

    private DiplomacyDoc() {
    }

    public static DocSection doc() {
        List<DocRule> rules = new ArrayList<>(List.of(
                rule("Sin tratados", "neutrales",
                        "Las flotas se cruzan sin combatir y nadie puede asediar a otro. Solo combaten los imperios en "
                                + "guerra."),
                rule("Guerra", "aviso de " + ImperialCalendar.duration(DiplomacyRules.WAR_NOTICE_SECONDS),
                        "Se declara en la pantalla de diplomacia y se anuncia a todos; empieza pasado el aviso. "
                                + "Arrastra a los defensores del atacado: su alianza, su defensa mutua y su protector "
                                + "(salvo quien tenga un tratado con el atacante que impida la guerra). Declarar una "
                                + "guerra quita la protección de novato. Termina con un tratado de paz."),
                rule("Romper un tratado", "aviso de " + ImperialCalendar.duration(DiplomacyRules.BREAK_NOTICE_SECONDS),
                        "Por cuenta propia, avisando a todos; deja de valer pasado el aviso. La no agresión no se "
                                + "rompe: dura lo pactado (" + DiplomacyRules.MIN_NON_AGGRESSION_CYCLES + "–"
                                + DiplomacyRules.MAX_NON_AGGRESSION_CYCLES + " ciclos)."),
                rule("Propuestas", "caducan en " + ImperialCalendar.duration(DiplomacyRules.PROPOSAL_TTL_SECONDS),
                        "Las acepta o rechaza el otro jugador; quien propone la puede retirar."),
                rule("Protectorado", "tributo " + DiplomacyRules.MIN_TRIBUTE_PERCENT + "–"
                                + DiplomacyRules.MAX_TRIBUTE_PERCENT + " % de los impuestos",
                        "El vasallo paga en cada turno de trabajo esa parte de sus impuestos al protector, que lo "
                                + "defiende; el "
                                + "vasallo no puede declarar guerras."),
                rule("Alianza", "grupo de jugadores con líder",
                        "Sus miembros no se combaten, comparten visión, pasan libremente, se defienden y ganan juntos "
                                + "(sus puntos se suman). Con tratados libres cada miembro firma con quien quiera; si "
                                + "no, el líder firma por todos. Salir tarda "
                                + ImperialCalendar.duration(DiplomacyRules.BREAK_NOTICE_SECONDS)
                                + "; si se va el líder, lo es el miembro más antiguo."),
                rule("Bloques de alianzas", "pendiente (11c)", "Coalición, Federación, Hegemonía y Pacto de comercio.")));
        for (TreatyType t : TreatyType.values()) {
            rules.add(rule("Tratado: " + t.getLabel(), t.breakable() ? "se puede romper" : "no se rompe",
                    t.getDescription()));
        }
        return section("col-diplomacia", "fa-handshake", "Diplomacia",
                "Cada jugador gestiona sus tratados y su alianza en la pantalla de diplomacia. La etapa de diplomacia "
                        + "del turno de trabajo hace caducar las propuestas, termina los tratados avisados y "
                        + "anuncia las guerras "
                        + "cuando empiezan.",
                rules, List.of());
    }
}