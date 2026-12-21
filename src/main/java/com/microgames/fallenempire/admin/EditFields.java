package com.microgames.fallenempire.admin;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Function;

import com.microgames.fallenempire.battle.combat.IntelLevel;
import com.microgames.fallenempire.battle.entities.ShipSize;

/**
 * Campos editables de la herramienta: qué es un campo (Spec: grupo, clave, etiqueta, ayuda, tipo, límites,
 * cómo se lee y cómo se escribe), sus constructores por tipo y las listas de opciones. Las listas de cada ficha
 * están en ShipFields, WeaponFields y EquipmentFields; AdminEditService las lee, valida y guarda.
 */
final class EditFields {

    private EditFields() {
    }

    enum Kind { INT, DECIMAL, TEXT, BOOL, CHOICE }

    /** Campo editable: cómo se lee para el formulario y cómo se interpreta lo enviado (lanza si no es válido). */
    record Spec<T>(String group, String key, String label, String hint, Kind kind, double min, double max,
                   Function<T, String> read, BiConsumer<T, Object> write, List<String[]> choices) {
    }

    /** Número sin formato regional, como lo espera un input de tipo number. */
    static String plain(double v) {
        return BigDecimal.valueOf(v).stripTrailingZeros().toPlainString();
    }

    /** Canales de emisión de un arma al disparar (EmissionType). */
    static List<String[]> emissionChoices() {
        List<String[]> list = new ArrayList<>();
        for (com.microgames.fallenempire.battle.entities.EmissionType t
                : com.microgames.fallenempire.battle.entities.EmissionType.values()) {
            list.add(new String[] { t.name(), t.getLabel() });
        }
        return list;
    }

    /** Niveles de inteligencia que puede pedir un arma (desde Contacto), con su umbral. */
    static List<String[]> intelChoices() {
        List<String[]> list = new ArrayList<>();
        for (IntelLevel l : IntelLevel.values()) {
            if (l != IntelLevel.STEALTH) {
                list.add(new String[] { l.name(), l.display() });
            }
        }
        return list;
    }

    static List<String[]> sizeChoices(boolean nullable) {
        List<String[]> list = new ArrayList<>();
        if (nullable) {
            list.add(new String[] { "", "— Ninguno —" });
        }
        for (ShipSize s : ShipSize.values()) {
            list.add(new String[] { s.name(), s.getLabel() });
        }
        return list;
    }

    interface IntGetter<T> { int get(T t); }
    interface IntSetter<T> { void set(T t, int v); }
    interface DecGetter<T> { double get(T t); }
    interface DecSetter<T> { void set(T t, double v); }
    interface BoolGetter<T> { boolean get(T t); }
    interface BoolSetter<T> { void set(T t, boolean v); }

    static <T> Spec<T> integer(String group, String key, String label, String hint, double min, double max,
                                       IntGetter<T> get, IntSetter<T> set) {
        return new Spec<>(group, key, label, hint, Kind.INT, min, max, t -> String.valueOf(get.get(t)),
                (t, v) -> set.set(t, (int) Math.rint((Double) v)), null);
    }

    static <T> Spec<T> dec(String group, String key, String label, String hint, double min, double max,
                                   DecGetter<T> get, DecSetter<T> set) {
        return new Spec<>(group, key, label, hint, Kind.DECIMAL, min, max, t -> plain(get.get(t)),
                (t, v) -> set.set(t, (Double) v), null);
    }

    static <T> Spec<T> text(String group, String key, String label, String hint,
                                    Function<T, String> get, BiConsumer<T, String> set) {
        return new Spec<>(group, key, label, hint, Kind.TEXT, 0, 0, get, (t, v) -> set.accept(t, (String) v), null);
    }

    static <T> Spec<T> bool(String group, String key, String label, String hint,
                                    BoolGetter<T> get, BoolSetter<T> set) {
        return new Spec<>(group, key, label, hint, Kind.BOOL, 0, 0, t -> get.get(t) ? "true" : "",
                (t, v) -> set.set(t, (Boolean) v), null);
    }

    static <T> Spec<T> choice(String group, String key, String label, String hint, List<String[]> choices,
                                      Function<T, String> get, BiConsumer<T, String> set) {
        return new Spec<>(group, key, label, hint, Kind.CHOICE, 0, 0, get, (t, v) -> set.accept(t, (String) v),
                choices);
    }
}
