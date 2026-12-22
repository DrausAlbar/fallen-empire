package com.microgames.fallenempire.game.rules;

import static com.microgames.fallenempire.battle.core.doc.DocText.rule;

import java.util.List;

import com.microgames.fallenempire.battle.core.doc.DocRule;
import com.microgames.fallenempire.battle.core.doc.DocSection;
import com.microgames.fallenempire.battle.core.doc.DocText;

/**
 * Ficha de la pestaña Mecánicas para una familia de piezas intercambiables: una fila por pieza del registro, con su
 * código, lo que hace y si ya funciona o en qué paso del plan llega. La usan las fichas de cada familia.
 */
public final class ModuleRegistryDoc {

    private ModuleRegistryDoc() {
    }

    public static DocSection section(String id, String icon, String title, String text,
                                     ModuleRegistry<? extends ColonyModule> registry) {
        return DocText.section(id, icon, title, text, rules(registry), null);
    }

    static List<DocRule> rules(ModuleRegistry<? extends ColonyModule> registry) {
        return registry.all().stream()
                .map(m -> rule(m.name(), m.code(), m.description() + " " + status(m)))
                .toList();
    }

    /** "Funciona." o "Llega en el paso N del plan." */
    static String status(ColonyModule m) {
        return m.ready() ? "Funciona." : "Llega en el paso " + m.pendingStep() + " del plan.";
    }
}