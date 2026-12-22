package com.microgames.fallenempire.strategic.rules;

import java.util.Comparator;
import java.util.List;
import java.util.function.ToLongFunction;

/** Orden de ejecución de los eventos: por instante y, a igual instante, por id (el que se programó antes). */
public final class EventOrder {

    private EventOrder() {
    }

    public static <T> List<T> sorted(List<T> events, ToLongFunction<T> at, ToLongFunction<T> id) {
        return events.stream().sorted(Comparator.comparingLong(at).thenComparingLong(id)).toList();
    }
}