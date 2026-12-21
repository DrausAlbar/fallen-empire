package com.microgames.fallenempire.battle.services;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.microgames.fallenempire.battle.dto.BattleView;

/** Contactos de la tarjeta grande: los que recolecta cada grupo y los que comparte. */
class SensorContactsTest {

    private static final BattleView.Exposure LEVEL = new BattleView.Exposure("Contacto", "contact", 1, "fa-eye-slash");

    private static BattleView.SensorContact contact(long id, String name) {
        return new BattleView.SensorContact(id, name, 50, LEVEL, null, false, false, java.util.List.of());
    }

    private static BattleView.SensorPanel panel(List<BattleView.SensorContact> contacts) {
        return new BattleView.SensorPanel("Sensor", "PASSIVE", List.of(), "NORMAL", List.of(), "WIDE", List.of(), 65, "Analizando", 100, 0, 0, 0, contacts);
    }

    @Test
    void cadaGrupoRecolectaLosContactosDeLosQueEsElMejorObservador() {
        List<BattleView.SensorContact> side = List.of(contact(20L, "K01"), contact(21L, "K02"), contact(22L, "K03"));
        Map<Long, Long> gatherers = Map.of(20L, 1L, 21L, 2L);   // K03: nadie lo recolecta

        BattleView.SensorPanel first = panel(BattleViewService.forStack(side, 1L, 22L, gatherers));
        assertEquals(List.of("K01"), first.gathering().stream().map(BattleView.SensorContact::name).toList());
        assertEquals(List.of("K02", "K03"), first.sharing().stream().map(BattleView.SensorContact::name).toList());
        assertEquals(List.of(false, false, true), first.contacts().stream().map(BattleView.SensorContact::priority).toList());

        BattleView.SensorPanel second = panel(BattleViewService.forStack(side, 2L, null, gatherers));
        assertEquals(List.of("K02"), second.gathering().stream().map(BattleView.SensorContact::name).toList());
    }
}
