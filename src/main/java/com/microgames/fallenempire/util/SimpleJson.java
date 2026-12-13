package com.microgames.fallenempire.util;

import java.lang.reflect.RecordComponent;
import java.util.Map;

/**
 * Escritor de JSON mínimo para el informe de turno: números, textos, booleanos, enums, listas, mapas y records.
 * Evita depender de la versión de Jackson del proyecto. Solo escribe; no lee JSON.
 */
public final class SimpleJson {

    private SimpleJson() {
    }

    public static String toJson(Object value) {
        StringBuilder sb = new StringBuilder();
        write(sb, value);
        return sb.toString();
    }

    private static void write(StringBuilder sb, Object v) {
        if (v == null) {
            sb.append("null");
        } else if (v instanceof String || v instanceof Character) {
            quote(sb, v.toString());
        } else if (v instanceof Boolean) {
            sb.append(v);
        } else if (v instanceof Number n) {
            boolean notFinite = (v instanceof Double d && (d.isNaN() || d.isInfinite()))
                    || (v instanceof Float f && (f.isNaN() || f.isInfinite()));
            sb.append(notFinite ? "null" : n.toString());
        } else if (v instanceof Enum<?> e) {
            quote(sb, e.name());
        } else if (v instanceof Map<?, ?> m) {
            sb.append('{');
            boolean first = true;
            for (Map.Entry<?, ?> entry : m.entrySet()) {
                if (!first) {
                    sb.append(',');
                }
                first = false;
                quote(sb, String.valueOf(entry.getKey()));
                sb.append(':');
                write(sb, entry.getValue());
            }
            sb.append('}');
        } else if (v instanceof Iterable<?> it) {
            sb.append('[');
            boolean first = true;
            for (Object item : it) {
                if (!first) {
                    sb.append(',');
                }
                first = false;
                write(sb, item);
            }
            sb.append(']');
        } else if (v.getClass().isRecord()) {
            writeRecord(sb, v);
        } else {
            quote(sb, v.toString());
        }
    }

    private static void writeRecord(StringBuilder sb, Object record) {
        RecordComponent[] components = record.getClass().getRecordComponents();
        sb.append('{');
        for (int i = 0; i < components.length; i++) {
            if (i > 0) {
                sb.append(',');
            }
            quote(sb, components[i].getName());
            sb.append(':');
            try {
                var accessor = components[i].getAccessor();
                try {
                    accessor.setAccessible(true);
                } catch (RuntimeException ignored) {
                    // si no se puede abrir, se intenta igualmente con el acceso normal
                }
                write(sb, accessor.invoke(record));
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException("No se pudo serializar " + record.getClass().getName(), e);
            }
        }
        sb.append('}');
    }

    private static void quote(StringBuilder sb, String s) {
        sb.append('"');
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '"' -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                default -> {
                    if (c < 0x20) {
                        sb.append(String.format("\\u%04x", (int) c));
                    } else {
                        sb.append(c);
                    }
                }
            }
        }
        sb.append('"');
    }
}
