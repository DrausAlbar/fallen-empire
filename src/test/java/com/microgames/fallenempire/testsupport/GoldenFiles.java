package com.microgames.fallenempire.testsupport;

import static org.junit.jupiter.api.Assertions.fail;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Huellas de los tests "golden" (reestructuración, fase 0): un volcado a texto de una simulación determinista que se
 * compara con el guardado en src/test/resources/golden/&lt;nombre&gt;.txt.
 *
 * Si falla, dice la primera línea distinta y deja la huella actual en target/golden/&lt;nombre&gt;.actual.txt.
 * Solo si el cambio de resultado es QUERIDO (se ha cambiado una mecánica o una constante) se regenera, borrando el
 * archivo o con -Dgolden.update=true, y se revisa el diff en git. Durante una refactorización nunca se regenera.
 */
public final class GoldenFiles {

    private static final Path EXPECTED_DIR = Path.of("src", "test", "resources", "golden");
    private static final Path ACTUAL_DIR = Path.of("target", "golden");
    private static final Pattern DECIMAL = Pattern.compile("-?\\d+\\.\\d+(?:E-?\\d+)?");

    private GoldenFiles() {
    }

    /** Compara la huella con la guardada; si no existe (o con -Dgolden.update=true) la escribe y falla avisando. */
    public static void check(String name, String actual) {
        Path expectedFile = EXPECTED_DIR.resolve(name + ".txt");
        try {
            if (Boolean.getBoolean("golden.update") || !Files.exists(expectedFile)) {
                Files.createDirectories(expectedFile.getParent());
                Files.writeString(expectedFile, actual, StandardCharsets.UTF_8);
                fail("Huella generada en " + expectedFile + ": revísala (git diff) y vuelve a ejecutar el test.");
            }
            String expected = Files.readString(expectedFile, StandardCharsets.UTF_8).replace("\r\n", "\n");
            if (!expected.equals(actual)) {
                Path actualFile = ACTUAL_DIR.resolve(name + ".actual.txt");
                Files.createDirectories(actualFile.getParent());
                Files.writeString(actualFile, actual, StandardCharsets.UTF_8);
                fail(firstDifference(expected, actual) + "\nHuella actual completa en " + actualFile);
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Número con 6 decimales: reordenar una cuenta (mismo valor salvo el último bit) no da un falso aviso. */
    public static String num(double v) {
        return String.format(Locale.ROOT, "%.6f", v);
    }

    /** Redondea a 6 decimales todos los números con decimales de un texto (los toString de los records). */
    public static String decimals(String text) {
        Matcher m = DECIMAL.matcher(text);
        StringBuilder sb = new StringBuilder();
        while (m.find()) {
            m.appendReplacement(sb, num(Double.parseDouble(m.group())));
        }
        m.appendTail(sb);
        return sb.toString();
    }

    private static String firstDifference(String expected, String actual) {
        String[] e = expected.split("\n", -1);
        String[] a = actual.split("\n", -1);
        for (int i = 0; i < Math.max(e.length, a.length); i++) {
            String el = i < e.length ? e[i] : "<fin>";
            String al = i < a.length ? a[i] : "<fin>";
            if (!el.equals(al)) {
                return "El resultado ha cambiado en la línea " + (i + 1) + ":\n  esperada: " + el + "\n  actual:   " + al;
            }
        }
        return "El resultado ha cambiado";
    }
}
