package com.microgames.fallenempire.colony;

import java.util.Map;
import java.util.stream.Collectors;

/** El aviso de lo que se perderá al devolver mercancías a un almacén en el que no caben ({@link ColonyStore#lost}). Puro. */
public final class StorageLoss {

    private StorageLoss() {
    }

    /** "Se perderán 40 de Metal y…", o vacío si cabe todo. {@code names}: el nombre de cada recurso. */
    public static String text(Map<String, Double> lost, Map<String, String> names) {
        return lost.isEmpty() ? "" : "No cabe todo en el almacén. Se perderán: " + lost.entrySet().stream()
                .map(e -> (long) Math.ceil(e.getValue()) + " de " + names.getOrDefault(e.getKey(), e.getKey()))
                .collect(Collectors.joining(", ")) + ". ¿Cancelar igualmente?";
    }
}
