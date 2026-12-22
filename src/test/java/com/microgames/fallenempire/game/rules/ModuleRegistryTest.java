package com.microgames.fallenempire.game.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

class ModuleRegistryTest {

    private record Piece(String code, String name, String description, String pendingStep) implements ColonyModule {
    }

    @Test
    void findsByCodeAndKeepsTheOrder() {
        ModuleRegistry<Piece> r = new ModuleRegistry<>(List.of(
                new Piece("B", "Be", "-", null), new Piece("A", "A", "-", "7.2")));
        assertEquals(List.of("B", "A"), r.all().stream().map(Piece::code).toList());
        assertEquals("Be", r.find("B").orElseThrow().name());
        assertTrue(r.find("C").isEmpty());
    }

    @Test
    void readyAreThoseWithoutPendingStep() {
        ModuleRegistry<Piece> r = new ModuleRegistry<>(List.of(
                new Piece("B", "Be", "-", null), new Piece("A", "A", "-", "7.2")));
        assertEquals(List.of("B"), r.ready().stream().map(Piece::code).toList());
    }

    @Test
    void rejectsRepeatedOrBlankCodes() {
        assertThrows(IllegalArgumentException.class, () -> new ModuleRegistry<>(List.of(
                new Piece("A", "1", "-", null), new Piece("A", "2", "-", null))));
        assertThrows(IllegalArgumentException.class, () -> new ModuleRegistry<>(List.of(
                new Piece(" ", "1", "-", null))));
    }
}