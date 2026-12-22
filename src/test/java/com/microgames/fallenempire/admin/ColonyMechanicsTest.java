package com.microgames.fallenempire.admin;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

import com.microgames.fallenempire.factions.rules.FactionBehaviors;
import com.microgames.fallenempire.game.rules.ColonyModule;
import com.microgames.fallenempire.victory.rules.VictoryConditions;
import com.microgames.fallenempire.warfare.rules.BattleResolvers;
import com.microgames.fallenempire.warfare.rules.ProtectionPolicies;
import com.microgames.fallenempire.warfare.rules.SiegeObjectives;

/** Sección "Modo colonias" de la pestaña Mecánicas: una ficha por familia, con cada pieza de su registro. */
class ColonyMechanicsTest {

    private final AdminCatalogService catalog = new AdminCatalogService(null, null, null, null, null);

    @Test
    void everyRegisteredModuleIsDescribed() {
        Set<String> shown = new HashSet<>();
        for (AdminView.Section s : catalog.colonyMechanics()) {
            s.rules().forEach(r -> shown.add(s.id() + ":" + r.value()));
        }
        check(shown, "col-victoria", VictoryConditions.REGISTRY.all());
        check(shown, "col-combate", BattleResolvers.REGISTRY.all());
        check(shown, "col-proteccion", ProtectionPolicies.REGISTRY.all());
        check(shown, "col-asedio", SiegeObjectives.REGISTRY.all());
        check(shown, "col-facciones", FactionBehaviors.REGISTRY.all());
    }

    @Test
    void pendingModulesSayTheirStep() {
        AdminView.Section battles = catalog.colonyMechanics().stream()
                .filter(s -> s.id().equals("col-combate")).findFirst().orElseThrow();
        AdminView.Rule tactical = battles.rules().stream()
                .filter(r -> r.value().equals(BattleResolvers.TACTICAL)).findFirst().orElseThrow();
        assertTrue(tactical.note().endsWith("Llega en el paso 17 del plan."), tactical.note());
        AdminView.Rule automatic = battles.rules().stream()
                .filter(r -> r.value().equals(BattleResolvers.AUTOMATIC)).findFirst().orElseThrow();
        assertTrue(automatic.note().endsWith("Funciona."), automatic.note());
    }

    @Test
    void anchorsDoNotClashWithTheBattleOnes() {
        List<String> ids = Stream.concat(catalog.mechanics().stream(), catalog.colonyMechanics().stream())
                .map(AdminView.Section::id).toList();
        assertEquals(ids.size(), new HashSet<>(ids).size(), ids.toString());
        assertFalse(catalog.colonyMechanics().isEmpty());
    }

    private static void check(Set<String> shown, String section, List<? extends ColonyModule> modules) {
        for (ColonyModule m : modules) {
            assertTrue(shown.contains(section + ":" + m.code()), section + " no muestra " + m.code());
        }
    }
}