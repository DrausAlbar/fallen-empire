package com.microgames.fallenempire.testsupport;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.Collection;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Volcado de una entidad en una línea para las huellas: campos simples en orden de declaración (de la clase a sus
 * superclases), relaciones por su id ("ShipClass#3"), colecciones con sus elementos ordenados y números redondeados.
 */
public final class EntityDump {

    private EntityDump() {
    }

    public static String row(Object entity) {
        StringBuilder sb = new StringBuilder();
        for (Class<?> c = entity.getClass(); c != null && c != Object.class; c = c.getSuperclass()) {
            for (Field f : c.getDeclaredFields()) {
                if (Modifier.isStatic(f.getModifiers()) || f.getName().equals("id")) {
                    continue;
                }
                f.setAccessible(true);
                Object v;
                try {
                    v = f.get(entity);
                } catch (IllegalAccessException e) {
                    throw new IllegalStateException(e);
                }
                sb.append(sb.isEmpty() ? "" : " ").append(f.getName()).append('=').append(value(v));
            }
        }
        return sb.toString();
    }

    public static String value(Object v) {
        if (v == null) {
            return "null";
        }
        if (v instanceof Collection<?> c) {
            return c.stream().map(EntityDump::value).sorted().collect(Collectors.joining(",", "[", "]"));
        }
        if (v instanceof Map<?, ?> m) {
            return m.entrySet().stream().map(e -> value(e.getKey()) + ":" + value(e.getValue())).sorted()
                    .collect(Collectors.joining(",", "{", "}"));
        }
        if (v instanceof Double d) {
            return GoldenFiles.num(d);
        }
        if (v instanceof Float f) {
            return GoldenFiles.num(f.doubleValue());
        }
        if (v.getClass().getPackageName().endsWith(".entities") && !v.getClass().isEnum()) {
            Object id = MemoryTable.idOf(v);
            if (id != null || hasId(v)) {
                return v.getClass().getSimpleName() + "#" + id;
            }
        }
        if (!v.getClass().isEnum() && !v.getClass().getName().startsWith("java.") && inheritsObjectToString(v)) {
            return "{" + row(v).replaceAll(" (?=[a-zA-Z0-9]+=)", ";") + "}";   // embebido sin toString: campo a campo
        }
        return GoldenFiles.decimals(String.valueOf(v));
    }

    private static boolean hasId(Object v) {
        for (Class<?> c = v.getClass(); c != null && c != Object.class; c = c.getSuperclass()) {
            try {
                c.getDeclaredField("id");
                return true;
            } catch (NoSuchFieldException e) {
                // sigue
            }
        }
        return false;
    }

    private static boolean inheritsObjectToString(Object v) {
        try {
            return v.getClass().getMethod("toString").getDeclaringClass() == Object.class;
        } catch (NoSuchMethodException e) {
            return true;
        }
    }
}
