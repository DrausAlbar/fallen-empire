package com.microgames.fallenempire.colony.rules;

import java.util.Collections;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

import com.microgames.fallenempire.colony.catalog.ReserveKind;
import com.microgames.fallenempire.colony.catalog.StorageSpace;
import com.microgames.fallenempire.economy.catalog.StorageType;

/**
 * Capacidad del almacén de una colonia, compartida con su distrito orbital y sus lunas (docs/almacenes.md). Puro.
 * <ul>
 * <li>{@code pools}: espacio de cada tipo, que el jugador reparte entre sus recursos.</li>
 * <li>{@code general}: espacio que sirve para cualquier tipo cuando el suyo se acaba.</li>
 * <li>{@code own}: depósito propio de cada recurso, el que traen los edificios que lo fabrican o lo gastan. No se
 * reparte ni se puede bajar.</li>
 * <li>{@code reserves} y {@code energyReserve}: las reservas de infraestructura.</li>
 * </ul>
 */
public record Warehouse(Map<StorageType, Long> pools, long general, Map<String, Long> own,
                        Map<ReserveKind, Long> reserves, long energyReserve) {

    /** Lo que suma cada nivel de un edificio por cada recurso que fabrica o extrae. */
    public static final int OUTPUT_PER_LEVEL = 100;
    /** Y por cada recurso que solo gasta. */
    public static final int INPUT_PER_LEVEL = 20;
    /** Los límites se asignan de tantas en tantas unidades. */
    public static final int STEP = 10;
    public static final String WATER_CODE = "RES000";

    public Warehouse {
        pools = Collections.unmodifiableMap(new EnumMap<>(pools));
        own = Collections.unmodifiableMap(new TreeMap<>(own));
        reserves = Collections.unmodifiableMap(new EnumMap<>(reserves));
    }

    public long pool(StorageType type) {
        return pools.getOrDefault(type, 0L);
    }

    public long own(String code) {
        return own.getOrDefault(code, 0L);
    }

    /** Lo que cabe de un recurso en su reserva: su parte, si la comparte con otros; 0 si no tiene. */
    public long reserve(String code) {
        return ReserveKind.of(code).map(k -> reserves.getOrDefault(k, 0L) / k.getCodes().size()).orElse(0L);
    }

    /** Todo lo que cabe, sin las reservas. */
    public long total() {
        return general + pools.values().stream().mapToLong(Long::longValue).sum()
                + own.values().stream().mapToLong(Long::longValue).sum();
    }

    public static Builder builder() {
        return new Builder();
    }

    /** Suma la capacidad de los edificios, uno a uno. */
    public static final class Builder {

        private final Map<StorageType, Long> pools = new EnumMap<>(StorageType.class);
        private final Map<String, Long> own = new TreeMap<>();
        private final Map<ReserveKind, Long> reserves = new EnumMap<>(ReserveKind.class);
        private long general;
        private long energy;

        /** El espacio de un edificio de almacén. */
        public Builder space(StorageSpace space, long amount) {
            switch (space) {
                case GENERAL -> general += amount;
                case ALL_TYPES -> split(amount);
                case ENERGY -> energy += amount;
                case WATER, FOOD, STRATEGIC -> reserves.merge(space.getReserve(), amount, Long::sum);
                default -> pools.merge(space.getType(), amount, Long::sum);
            }
            return this;
        }

        /** A partes iguales entre los tipos; las del agua y la energía son reservas. */
        private void split(long amount) {
            StorageType[] types = StorageType.values();
            for (StorageType t : types) {
                long part = amount / types.length;
                switch (t) {
                    case ENERGY -> energy += part;
                    case WATER -> reserves.merge(ReserveKind.WATER, part, Long::sum);
                    default -> pools.merge(t, part, Long::sum);
                }
            }
        }

        /** Los depósitos de un edificio de producción: cada recurso cuenta una vez; si lo fabrica y lo gasta, el mayor. */
        public Builder production(int level, Set<String> outputs, Set<String> inputs) {
            outputs.forEach(code -> own.merge(code, (long) OUTPUT_PER_LEVEL * level, Long::sum));
            Set<String> only = new HashSet<>(inputs);
            only.removeAll(outputs);
            only.forEach(code -> own.merge(code, (long) INPUT_PER_LEVEL * level, Long::sum));
            return this;
        }

        public Warehouse build() {
            return new Warehouse(pools, general, own, reserves, energy);
        }
    }
}
