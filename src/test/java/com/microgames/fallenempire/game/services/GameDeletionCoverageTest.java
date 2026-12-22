package com.microgames.fallenempire.game.services;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

/**
 * Toda tabla de los paquetes que cuelgan de una partida (los del modo colonias y el motor; sin los catálogos) se borra
 * con la partida:
 * GameDeletionService tiene que nombrarla (CLAUDE.md). Lee las fuentes, como ArchitectureTest.
 */
class GameDeletionCoverageTest {

    private static final Path ROOT = Path.of("src", "main", "java", "com", "microgames", "fallenempire");
    private static final List<String> GAME_PACKAGES = List.of("map", "colony", "strategic", "game/engine", "vision",
            "fleet", "logistics", "warfare", "factions", "diplomacy", "trade", "research", "victory");
    private static final Pattern TABLE = Pattern.compile("@Table\\(name\\s*=\\s*\"(fe_\\w+)\"");

    @Test
    void cadaTablaDeUnaPartidaSeBorraConElla() throws IOException {
        String deletion = Files.readString(ROOT.resolve("game/services/GameDeletionService.java"),
                StandardCharsets.UTF_8);
        TreeSet<String> tables = new TreeSet<>();
        for (String pkg : GAME_PACKAGES) {
            Path dir = ROOT.resolve(pkg);
            if (!Files.isDirectory(dir)) {
                continue;
            }
            try (Stream<Path> files = Files.walk(dir)) {
                for (Path f : files.filter(p -> p.toString().endsWith(".java")).toList()) {
                    if (dir.relativize(f).toString().replace('\\', '/').startsWith("catalog/")) {
                        continue;
                    }
                    Matcher m = TABLE.matcher(Files.readString(f, StandardCharsets.UTF_8));
                    while (m.find()) {
                        tables.add(m.group(1));
                    }
                }
            }
        }
        assertTrue(tables.size() >= 9, "no se encontraron las entidades: " + tables);
        List<String> missing = tables.stream().filter(t -> !deletion.contains(t + " ")).toList();
        assertEquals(List.of(), missing, "tablas que GameDeletionService no borra");
    }
}
