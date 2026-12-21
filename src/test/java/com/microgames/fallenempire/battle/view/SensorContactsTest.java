package com.microgames.fallenempire.battle.view;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.microgames.fallenempire.battle.dto.Exposure;
import com.microgames.fallenempire.battle.dto.SensorContact;
import com.microgames.fallenempire.battle.dto.SensorPanel;

/** Contactos de la tarjeta grande: los que recolecta cada grupo y los que comparte. */
class SensorContactsTest {

    private static final Exposure LEVEL = new Exposure("Contacto", "contact", 1, "fa-eye-slash");

    private static SensorContact contact(long id, String name) {
        return new SensorContact(id, name, 50, LEVEL, null, false, false, java.util.List.of());
    }

    private static SensorPanel panel(List<SensorContact> contacts) {
        return new SensorPanel("Sensor", "PASSIVE", List.of(), "NORMAL", List.of(), "WIDE", List.of(), 65, "Analizando", 100, 0, 0, 0, contacts);
    }

    @Test
    void cadaGrupoRecolectaLosContactosDeLosQueEsElMejorObservador() {
        List<SensorContact> side = List.of(contact(20L, "K01"), contact(21L, "K02"), contact(22L, "K03"));
        Map<Long, Long> gatherers = Map.of(20L, 1L, 21L, 2L);   // K03: nadie lo recolecta

        SensorPanel first = panel(EnemyCards.forStack(side, 1L, 22L, gatherers));
        assertEquals(List.of("K01"), first.gathering().stream().map(SensorContact::name).toList());
        assertEquals(List.of("K02", "K03"), first.sharing().stream().map(SensorContact::name).toList());
        assertEquals(List.of(false, false, true), first.contacts().stream().map(SensorContact::priority).toList());

        SensorPanel second = panel(EnemyCards.forStack(side, 2L, null, gatherers));
        assertEquals(List.of("K02"), second.gathering().stream().map(SensorContact::name).toList());
    }
}
