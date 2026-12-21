package com.microgames.fallenempire;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * Reglas de dependencia entre paquetes (docs/reestructuracion.md, sección 3), comprobadas leyendo los import de
 * src/main/java. Casero, sin dependencias nuevas. Si una regla falla, el mensaje dice qué archivo importa qué: o se
 * mueve la pieza a su sitio, o (si la regla ya no vale) se cambia aquí y en el plan.
 */
class ArchitectureTest {

    private static final String ROOT = "com.microgames.fallenempire.";
    private static final String BATTLE = ROOT + "battle.";
    private static final Path MAIN = Path.of("src", "main", "java");
    private static final Pattern IMPORT = Pattern.compile("^import\\s+(?:static\\s+)?([\\w.]+)\\s*;", Pattern.MULTILINE);

    /** Las capas puras: fórmulas, fases y reglas, sin base de datos, sin vista ni orquestadores. */
    private static final List<String> PURE = List.of("combat", "mechanics", "missions", "objective", "rules");

    /** Lo que una capa pura nunca importa. */
    private static final List<String> FORBIDDEN_IN_PURE = List.of(
            BATTLE + "repository", BATTLE + "services", BATTLE + "turn", BATTLE + "view", BATTLE + "report",
            BATTLE + "dto", BATTLE + "maneuvers", BATTLE + "orders", BATTLE + "config", ROOT + "admin",
            ROOT + "controllers", ROOT + "game", "org.springframework.data", "org.springframework.transaction",
            "jakarta.persistence");

    /**
     * Nivel de cada mecánica: una mecánica solo importa las de su nivel o de uno más bajo. Movimiento y propulsión
     * comparten nivel (la marcha y los postquemadores se consultan entre sí); la munición (cargador y reserva) está
     * abajo porque la usan misiles, disparo y servicio. Una carpeta nueva en mechanics/ necesita
     * su nivel aquí.
     */
    private static final Map<String, Integer> MECHANIC_LEVEL = Map.ofEntries(
            Map.entry("sensors", 0), Map.entry("ammo", 0),
            Map.entry("movement", 1), Map.entry("propulsion", 1),
            Map.entry("signature", 2),
            Map.entry("intel", 3),
            Map.entry("engagement", 4),
            Map.entry("tracking", 5),
            Map.entry("missiles", 6),
            Map.entry("gunnery", 7),
            Map.entry("damage", 8),
            Map.entry("command", 9), Map.entry("service", 9));

    /** Paquetes de misiones que las mecánicas pueden consultar: la interfaz y el registro, y las reglas comunes. */
    private static final Set<String> MISSIONS_FOR_MECHANICS = Set.of(BATTLE + "missions", BATTLE + "missions.common");

    /** Vista, informe, administración: solo leen; solo los usan ellos mismos y quien los monta o los sirve. */
    private static final List<String> READ_ONLY = List.of(BATTLE + "view", BATTLE + "dto", BATTLE + "report",
            ROOT + "admin");

    private static final List<String> READ_ONLY_CONSUMERS = List.of(BATTLE + "view", BATTLE + "dto",
            BATTLE + "report", ROOT + "admin", BATTLE + "services", BATTLE + "turn", ROOT + "controllers");

    /** Un archivo fuente: ruta, paquete e imports. */
    private record Source(String file, String pkg, List<String> imports) {

        /**
         * Ficha de la pestaña Mecánicas (*Doc): solo lee constantes para escribir su texto, así que puede citar las
         * de cualquier mecánica o misión; a cambio, solo la usa la herramienta (docsOnlyUsedByTheTool).
         */
        boolean isDoc() {
            return file.endsWith("Doc.java");
        }
    }

    private static List<Source> sources;

    @BeforeAll
    static void readSources() throws IOException {
        sources = new ArrayList<>();
        try (Stream<Path> files = Files.walk(MAIN)) {
            for (Path f : files.filter(p -> p.toString().endsWith(".java")).sorted().toList()) {
                String text = Files.readString(f, StandardCharsets.UTF_8);
                String pkg = MAIN.relativize(f.getParent()).toString().replace('\\', '.').replace('/', '.');
                List<String> imports = new ArrayList<>();
                Matcher m = IMPORT.matcher(text);
                while (m.find()) {
                    imports.add(m.group(1));
                }
                sources.add(new Source(MAIN.relativize(f).toString().replace('\\', '/'), pkg, imports));
            }
        }
        assertTrue(sources.size() > 100, "no se encontraron las fuentes en " + MAIN.toAbsolutePath());
    }

    @Test
    void pureLayersDoNotUseDatabaseViewsOrOrchestrators() {
        List<String> broken = new ArrayList<>();
        for (Source s : sources) {
            if (!inAny(s.pkg(), PURE.stream().map(p -> BATTLE + p).toList())) {
                continue;
            }
            for (String imp : s.imports()) {
                if (inAny(imp, FORBIDDEN_IN_PURE)) {
                    broken.add(s.file() + " → " + imp);
                }
            }
        }
        assertNone("Una capa pura importa base de datos, vista u orquestadores", broken);
    }

    @Test
    void mechanicsOnlyUseLowerMechanics() {
        List<String> broken = new ArrayList<>();
        for (Source s : sources) {
            String from = mechanic(s.pkg());
            if (from == null || s.isDoc()) {
                continue;
            }
            Integer fromLevel = MECHANIC_LEVEL.get(from);
            if (fromLevel == null) {
                broken.add(s.file() + ": la mecánica '" + from + "' no tiene nivel en MECHANIC_LEVEL");
                continue;
            }
            for (String imp : s.imports()) {
                String to = mechanic(imp);
                if (to == null || to.equals(from)) {
                    continue;
                }
                Integer toLevel = MECHANIC_LEVEL.get(to);
                if (toLevel == null || toLevel > fromLevel) {
                    broken.add(s.file() + " (" + from + ", nivel " + fromLevel + ") → " + imp + " (" + to
                            + ", nivel " + toLevel + ")");
                }
            }
        }
        assertNone("Una mecánica importa otra de nivel más alto", broken);
    }

    @Test
    void mechanicsAskMissionsOnlyThroughTheInterface() {
        List<String> broken = new ArrayList<>();
        for (Source s : sources) {
            if (mechanic(s.pkg()) == null) {
                continue;
            }
            for (String imp : s.imports()) {
                if (imp.startsWith(BATTLE + "missions.") && !MISSIONS_FOR_MECHANICS.contains(packageOf(imp))) {
                    broken.add(s.file() + " → " + imp);
                }
            }
        }
        assertNone("Una mecánica nombra una misión concreta (usar Mission / MissionRegistry)", broken);
    }

    @Test
    void concreteMissionsDoNotUseEachOther() {
        List<String> broken = new ArrayList<>();
        for (Source s : sources) {
            String from = concreteMission(s.pkg());
            if (from == null || s.isDoc()) {
                continue;
            }
            for (String imp : s.imports()) {
                String to = concreteMission(packageOf(imp));
                if (to != null && !to.equals(from)) {
                    broken.add(s.file() + " → " + imp);
                }
            }
        }
        assertNone("Una misión importa otra misión", broken);
    }

    /**
     * Las piezas comunes de las misiones (battle.missions y battle.missions.common) preguntan a la interfaz Mission;
     * solo MissionRegistry nombra las misiones concretas (su lista).
     */
    @Test
    void commonMissionCodeAsksTheInterface() {
        List<String> broken = new ArrayList<>();
        for (Source s : sources) {
            boolean common = s.pkg().equals(BATTLE + "missions") || s.pkg().equals(BATTLE + "missions.common");
            if (!common || s.file().endsWith("MissionRegistry.java")) {
                continue;
            }
            for (String imp : s.imports()) {
                if (concreteMission(packageOf(imp)) != null) {
                    broken.add(s.file() + " → " + imp);
                }
            }
        }
        assertNone("El código común de misiones nombra una misión concreta (usar Mission / MissionRegistry)", broken);
    }

    @Test
    void readOnlyLayersAreOnlyUsedByTheirAssemblers() {
        List<String> broken = new ArrayList<>();
        for (Source s : sources) {
            if (inAny(s.pkg(), READ_ONLY_CONSUMERS)) {
                continue;
            }
            for (String imp : s.imports()) {
                if (inAny(imp, READ_ONLY)) {
                    broken.add(s.file() + " → " + imp);
                }
            }
        }
        assertNone("Alguien que no monta la vista ni el informe depende de ellos", broken);
    }

    @Test
    void docsOnlyUsedByTheTool() {
        Set<String> docs = new TreeSet<>();
        for (Source s : sources) {
            if (s.isDoc()) {
                docs.add(s.pkg() + "." + s.file().substring(s.file().lastIndexOf('/') + 1).replace(".java", ""));
            }
        }
        List<String> broken = new ArrayList<>();
        for (Source s : sources) {
            if (s.pkg().startsWith(ROOT + "admin") || s.isDoc()) {
                continue;
            }
            for (String imp : s.imports()) {
                if (docs.contains(imp)) {
                    broken.add(s.file() + " → " + imp);
                }
            }
        }
        assertTrue(docs.size() > 10, "no se encontraron las fichas *Doc");
        assertNone("Una ficha de mecánica (*Doc) la usa alguien que no es la herramienta", broken);
    }

    // ---------- Piezas ----------

    /** La mecánica de un paquete o import (battle.mechanics.<mecánica>...), o null. */
    private static String mechanic(String name) {
        String prefix = BATTLE + "mechanics.";
        if (!name.startsWith(prefix)) {
            return null;
        }
        String rest = name.substring(prefix.length());
        int dot = rest.indexOf('.');
        return dot < 0 ? rest : rest.substring(0, dot);
    }

    /** La misión concreta de un paquete (battle.missions.<misión>, salvo common), o null. */
    private static String concreteMission(String pkg) {
        String prefix = BATTLE + "missions.";
        if (!pkg.startsWith(prefix)) {
            return null;
        }
        String rest = pkg.substring(prefix.length());
        String mission = rest.contains(".") ? rest.substring(0, rest.indexOf('.')) : rest;
        return mission.equals("common") ? null : mission;
    }

    /** Paquete de un import: los segmentos hasta el primero que empieza por mayúscula (la clase). */
    private static String packageOf(String imp) {
        StringBuilder pkg = new StringBuilder();
        for (String part : imp.split("\\.")) {
            if (!part.isEmpty() && Character.isUpperCase(part.charAt(0))) {
                break;
            }
            if (!pkg.isEmpty()) {
                pkg.append('.');
            }
            pkg.append(part);
        }
        return pkg.toString();
    }

    /** El nombre está en alguno de los paquetes (él mismo o un subpaquete). */
    private static boolean inAny(String name, List<String> packages) {
        for (String p : packages) {
            if (name.equals(p) || name.startsWith(p + ".")) {
                return true;
            }
        }
        return false;
    }

    private static void assertNone(String rule, List<String> broken) {
        Set<String> sorted = new TreeSet<>(broken);
        assertEquals(0, sorted.size(), rule + ":\n  " + String.join("\n  ", sorted));
    }
}
