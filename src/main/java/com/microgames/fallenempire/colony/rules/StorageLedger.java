package com.microgames.fallenempire.colony.rules;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Function;

import com.microgames.fallenempire.economy.catalog.StorageType;

/**
 * Las cuentas de un almacén ({@link Warehouse}): qué cabe de cada recurso y cómo se reparte el espacio. Puro: cambia las
 * {@link StoredLine} que le dan.
 * <ul>
 * <li>De un recurso cabe su límite: el depósito propio que le dan sus edificios más lo que le ha asignado el jugador (de
 * {@value Warehouse#STEP} en {@value Warehouse#STEP}). Nada se asigna ni crece solo.</li>
 * <li>Lo asignado sale del espacio de su tipo y, si se acaba, del general.</li>
 * <li>Los recursos con reserva de infraestructura la llenan antes que el almacén hasta su objetivo ({@link ReserveGoal}), y
 * otra vez con lo que ya no cabe en él.</li>
 * <li>Una compra en camino bloquea su sitio en el almacén ({@link #block}) hasta que llega ({@link #deliver}).</li>
 * </ul>
 */
public final class StorageLedger {

    private static final double EPSILON = 1e-6;

    private final Warehouse warehouse;
    private final Function<String, StorageType> types;
    private final Map<String, Double> goals;
    private final Function<String, StoredLine> creator;
    private final Map<String, StoredLine> lines = new TreeMap<>();

    /** {@code types}: el tipo de cada recurso; {@code goals}: las unidades que van a su reserva antes que al almacén;
     * {@code creator}: la línea nueva de un recurso que aún no tiene. */
    public StorageLedger(Warehouse warehouse, Function<String, StorageType> types, Map<String, Double> goals,
                         Collection<? extends StoredLine> lines, Function<String, StoredLine> creator) {
        this.warehouse = warehouse;
        this.types = types;
        this.goals = Map.copyOf(goals);
        this.creator = creator;
        lines.forEach(l -> this.lines.put(l.getResourceCode(), l));
    }

    public Warehouse warehouse() {
        return warehouse;
    }

    public List<StoredLine> lines() {
        return new ArrayList<>(lines.values());
    }

    // ---------- Lectura ----------

    /** Lo que hay en el almacén, sin la reserva. */
    public double amount(String code) {
        StoredLine l = lines.get(code);
        return l == null ? 0 : l.getAmount();
    }

    /** Lo que hay en la reserva de infraestructura. */
    public double reserved(String code) {
        StoredLine l = lines.get(code);
        return l == null ? 0 : l.getReserved();
    }

    /** El sitio bloqueado por lo comprado que está en camino. */
    public double blocked(String code) {
        StoredLine l = lines.get(code);
        return l == null ? 0 : l.getBlocked();
    }

    /** Todo lo guardado, sin las reservas. */
    public double stored() {
        return lines.values().stream().mapToDouble(StoredLine::getAmount).sum();
    }

    /** Lo que cabe en el almacén: su depósito y lo asignado. */
    public long limit(String code) {
        return warehouse.own(code) + assigned(code);
    }

    private int assigned(String code) {
        StoredLine l = lines.get(code);
        return l == null ? 0 : l.getAssigned();
    }

    /** Espacio de ese tipo ya repartido; puede pasar de su capacidad si usa el general. */
    public long used(StorageType type) {
        return lines.values().stream().filter(l -> types.apply(l.getResourceCode()) == type)
                .mapToLong(StoredLine::getAssigned).sum();
    }

    /** Espacio general repartido entre los tipos a los que no les basta el suyo. */
    public long generalUsed() {
        long out = 0;
        for (StorageType t : StorageType.values()) {
            out += Math.max(0, used(t) - warehouse.pool(t));
        }
        return out;
    }

    /** Espacio de ese tipo sin repartir, sin contar el general. */
    public long unassigned(StorageType type) {
        return Math.max(0, warehouse.pool(type) - used(type));
    }

    /** Espacio general sin repartir. */
    public long unassignedGeneral() {
        return Math.max(0, warehouse.general() - generalUsed());
    }

    /** Lo que aún cabe en el almacén, sin contar lo bloqueado. */
    public double shelfRoom(String code) {
        return Math.max(0, limit(code) - amount(code) - blocked(code));
    }

    /** Lo que aún cabe en la reserva. */
    public double reserveRoom(String code) {
        return Math.max(0, warehouse.reserve(code) - reserved(code));
    }

    /** Lo que falta para que la reserva llegue a su objetivo: se llena antes que el almacén. */
    public double missingToGoal(String code) {
        return Math.min(reserveRoom(code), Math.max(0, goals.getOrDefault(code, 0.0) - reserved(code)));
    }

    /** Lo que se puede guardar ahora de un recurso, entre el almacén y la reserva. */
    public double room(String code) {
        return shelfRoom(code) + reserveRoom(code);
    }

    // ---------- Guardar y sacar ----------

    /** Guarda lo que quepa (la reserva hasta su objetivo, el almacén y el resto de la reserva) y devuelve lo guardado. */
    public double store(String code, double amount) {
        double first = reserve(code, Math.min(amount, missingToGoal(code)));
        double shelved = shelve(code, amount - first);
        return first + shelved + reserve(code, Math.min(amount - first - shelved, reserveRoom(code)));
    }

    /** Guarda en el almacén, sin pasar por la reserva; devuelve lo guardado. */
    public double shelve(String code, double amount) {
        double accepted = Math.min(amount, shelfRoom(code));
        if (accepted <= 0) {
            return 0;
        }
        StoredLine l = line(code);
        l.setAmount(l.getAmount() + accepted);
        return accepted;
    }

    /** Bloquea sitio del almacén para una mercancía que está en camino; dice si cabía entera. */
    public boolean block(String code, double amount) {
        if (amount <= 0 || amount > shelfRoom(code) + EPSILON) {
            return false;
        }
        StoredLine l = line(code);
        l.setBlocked(l.getBlocked() + amount);
        return true;
    }

    /** Llega lo que tenía el sitio bloqueado: entra entero en el almacén, aunque su límite haya bajado. */
    public void deliver(String code, double amount) {
        StoredLine l = line(code);
        l.setBlocked(Math.max(0, l.getBlocked() - amount));
        l.setAmount(l.getAmount() + amount);
    }

    private double reserve(String code, double amount) {
        if (amount <= 0) {
            return 0;
        }
        StoredLine l = line(code);
        l.setReserved(l.getReserved() + amount);
        return amount;
    }

    /** Saca del almacén hasta esa cantidad y devuelve lo sacado. */
    public double takeUpTo(String code, double amount) {
        StoredLine l = lines.get(code);
        if (l == null) {
            return 0;
        }
        double taken = Math.max(0, Math.min(amount, l.getAmount()));
        l.setAmount(l.getAmount() - taken);
        return taken;
    }

    /** Lo mismo y, si no llega, de la reserva. */
    public double takeWithReserve(String code, double amount) {
        double taken = takeUpTo(code, amount);
        StoredLine l = lines.get(code);
        if (l == null) {
            return taken;
        }
        double rest = Math.max(0, Math.min(amount - taken, l.getReserved()));
        l.setReserved(l.getReserved() - rest);
        return taken + rest;
    }

    /** Lo que no cabría de cada mercancía si llegaran todas juntas (en orden). No cambia nada. */
    public Map<String, Double> lost(Map<String, Double> goods) {
        StorageLedger trial = new StorageLedger(warehouse, types, goals, lines.values().stream().map(Copy::new).toList(),
                Copy::new);
        Map<String, Double> out = new LinkedHashMap<>();
        goods.forEach((code, q) -> {
            double lost = q - trial.store(code, q);
            if (lost > EPSILON) {
                out.put(code, lost);
            }
        });
        return out;
    }

    // ---------- Reparto ----------

    /** Sube el límite de un recurso hasta {@code amount} (menos si no hay tanto espacio sin repartir). Dice si ha cambiado. */
    public boolean increase(String code, int amount) {
        long added = Math.min(amount, assignable(code));
        if (added <= 0) {
            return false;
        }
        StoredLine l = line(code);
        l.setAssigned((int) (l.getAssigned() + added));
        return true;
    }

    /** Baja su límite hasta {@code amount}, sin quedar por debajo de lo guardado y lo bloqueado. Dice si ha cambiado. */
    public boolean decrease(String code, int amount) {
        long removed = Math.min(amount, releasable(code));
        if (removed <= 0) {
            return false;
        }
        StoredLine l = lines.get(code);
        l.setAssigned((int) (l.getAssigned() - removed));
        return true;
    }

    /** Reparte a partes iguales entre esos recursos el espacio de su tipo que queda libre (no el general); dice si había. */
    public boolean share(StorageType type, List<String> codes) {
        long steps = unassigned(type) / Warehouse.STEP;
        if (codes.isEmpty() || steps <= 0) {
            return false;
        }
        long each = steps / codes.size();
        long extra = steps % codes.size();
        for (int i = 0; i < codes.size(); i++) {
            long mine = each + (i < extra ? 1 : 0);
            if (mine > 0) {
                StoredLine l = line(codes.get(i));
                l.setAssigned((int) (l.getAssigned() + mine * Warehouse.STEP));
            }
        }
        return true;
    }

    /** Lo que se le puede asignar ahora: lo libre de su tipo y del general. */
    public long assignable(String code) {
        return floor(unassigned(types.apply(code)) + unassignedGeneral());
    }

    /** Lo que se puede quitar de lo asignado sin quedar por debajo de lo guardado y lo bloqueado. */
    public long releasable(String code) {
        StoredLine l = lines.get(code);
        return l == null ? 0
                : Math.max(0, l.getAssigned() - ceil(Math.max(0, l.getAmount() + l.getBlocked() - warehouse.own(code))));
    }

    /** La línea del recurso, nueva si aún no tenía. */
    public StoredLine line(String code) {
        return lines.computeIfAbsent(code, creator);
    }

    private static long floor(long v) {
        return v / Warehouse.STEP * Warehouse.STEP;
    }

    private static long ceil(double v) {
        return (long) Math.ceil((v - EPSILON) / Warehouse.STEP) * Warehouse.STEP;
    }

    /** Una línea suelta, para hacer cuentas sin tocar las de verdad. */
    private static final class Copy implements StoredLine {

        private final String code;
        private double amount;
        private double reserved;
        private double blocked;
        private int assigned;

        Copy(String code) {
            this.code = code;
        }

        Copy(StoredLine l) {
            this(l.getResourceCode());
            amount = l.getAmount();
            reserved = l.getReserved();
            blocked = l.getBlocked();
            assigned = l.getAssigned();
        }

        @Override
        public String getResourceCode() { return code; }
        @Override
        public double getAmount() { return amount; }
        @Override
        public void setAmount(double amount) { this.amount = amount; }
        @Override
        public double getReserved() { return reserved; }
        @Override
        public void setReserved(double reserved) { this.reserved = reserved; }
        @Override
        public double getBlocked() { return blocked; }
        @Override
        public void setBlocked(double blocked) { this.blocked = blocked; }
        @Override
        public int getAssigned() { return assigned; }
        @Override
        public void setAssigned(int assigned) { this.assigned = assigned; }
    }
}
