package com.microgames.fallenempire.map.catalog;

import java.util.ArrayList;
import java.util.List;

/**
 * Distritos del planeta natal escritos en la plantilla de galaxia ({@link GalaxyTemplate#getHomeDistricts}), sin base
 * de datos. Formato: un distrito por trozo separado por {@code ;}, y en cada uno
 * {@code terreno/zonas/yacimientos}: código del terreno, su clima y sus características separados por comas (el clima, el
 * primero) y sus yacimientos separados por comas, cada uno {@code recurso} o {@code recurso:riqueza} (sin riqueza, la del
 * natal). El primer yacimiento va en el primer cupo, el segundo en el segundo… Ejemplo:
 * {@code TER04/ZON01,ZON04/RES000,RES000:RIQ4;TER01/ZON02/}.
 */
public final class HomeLayout {

    public static final String DISTRICT_SEPARATOR = ";";
    public static final String FIELD_SEPARATOR = "/";
    public static final String RICHNESS_SEPARATOR = ":";
    static final int FIELDS = 3;

    /** Un yacimiento del natal: recurso y nivel de riqueza (vacío = el del natal). */
    public record Deposit(String resource, String richness) {
    }

    /** Un distrito del natal: terreno, clima y características y sus yacimientos, por cupo. */
    public record Entry(String kind, List<String> zones, List<Deposit> deposits) {
    }

    private HomeLayout() {
    }

    /** Los distritos escritos (los trozos mal formados se saltan: los avisa {@link #problems}). */
    public static List<Entry> parse(String text) {
        List<Entry> out = new ArrayList<>();
        for (String part : parts(text)) {
            String[] f = fields(part);
            if (f != null) {
                out.add(new Entry(f[0], DistrictKind.codes(f[1]), deposits(f[2])));
            }
        }
        return out;
    }

    /** Lo que está mal escrito o nombra fichas que no existen (vacío si está bien o no hay plantilla). */
    public static List<String> problems(PlaceCatalog c, String text) {
        List<String> out = new ArrayList<>();
        for (String part : parts(text)) {
            String[] f = fields(part);
            if (f == null) {
                out.add("distrito mal escrito: \"" + part + "\" (terreno/zonas/yacimientos)");
                continue;
            }
            check(out, c.exists(PlaceKind.DISTRICT, f[0]), "terreno", f[0]);
            DistrictKind.codes(f[1]).forEach(z -> check(out, c.exists(PlaceKind.ZONE, z), "clima o característica", z));
            List<Deposit> deposits = deposits(f[2]);
            for (Deposit d : deposits) {
                check(out, c.exists(PlaceKind.RESOURCE, d.resource()), "recurso", d.resource());
                if (!d.richness().isEmpty()) {
                    check(out, c.exists(PlaceKind.RICHNESS, d.richness()), "nivel de riqueza", d.richness());
                }
            }
            if (c.exists(PlaceKind.DISTRICT, f[0])
                    && deposits.size() > DistrictRules.slots(c, f[0], DistrictKind.codes(f[1]))) {
                out.add("más yacimientos que cupos: \"" + part + "\"");
            }
        }
        return out;
    }

    /** Si algún distrito no se puede leer (p. ej. con el formato de un yacimiento por distrito, de cuatro campos). */
    public static boolean malformed(String text) {
        return parts(text).stream().anyMatch(p -> fields(p) == null);
    }

    // ---------- Piezas ----------

    private static List<String> parts(String text) {
        if (text == null || text.isBlank()) {
            return List.of();
        }
        List<String> out = new ArrayList<>();
        for (String p : text.split(DISTRICT_SEPARATOR)) {
            if (!p.isBlank()) {
                out.add(p.trim());
            }
        }
        return out;
    }

    private static List<Deposit> deposits(String csv) {
        return DistrictKind.codes(csv).stream().map(d -> d.split(RICHNESS_SEPARATOR, 2))
                .map(d -> new Deposit(d[0].trim(), d.length > 1 ? d[1].trim() : "")).toList();
    }

    /** Los tres campos (los que faltan al final, vacíos), o null si sobran o falta el terreno. */
    private static String[] fields(String part) {
        String[] raw = part.split(FIELD_SEPARATOR, -1);
        if (raw.length > FIELDS) {
            return null;
        }
        String[] f = new String[FIELDS];
        for (int i = 0; i < FIELDS; i++) {
            f[i] = i < raw.length ? raw[i].trim() : "";
        }
        return f[0].isEmpty() ? null : f;
    }

    private static void check(List<String> out, boolean ok, String what, String code) {
        if (!ok) {
            out.add("código desconocido (" + what + "): " + code);
        }
    }
}
