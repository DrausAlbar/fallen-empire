package com.microgames.fallenempire.testsupport;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Tabla en memoria para los tests puros (sin Spring ni BD) que pasan por repositorios: filas por identidad, ids nuevos
 * al guardar y un repositorio que entiende guardar, borrar, contar, findAll/findById y las consultas derivadas por
 * nombre de Spring Data (findByCode, findByShipClassId, findFirstBy...OrderBy...Desc, existsBy, countBy), con las
 * propiedades seguidas por sus campos (ShipClassId → shipClass.id). Cualquier otro método falla nombrándolo.
 */
public final class MemoryTable<T> {

    private final String name;
    private final List<T> rows = new ArrayList<>();
    private final long firstId;
    private long nextId;

    public MemoryTable(String name, long firstId) {
        this.name = name;
        this.firstId = firstId;
        this.nextId = firstId;
    }

    public String name() {
        return name;
    }

    /** Filas por id. */
    public List<T> rows() {
        List<T> sorted = new ArrayList<>(rows);
        sorted.sort(Comparator.comparing(r -> (Long) idOf(r), Comparator.nullsFirst(Comparator.naturalOrder())));
        return sorted;
    }

    public T save(T e) {
        if (idOf(e) == null) {
            setId(e, nextId++);
        }
        if (rows.stream().noneMatch(r -> r == e)) {
            rows.add(e);
        }
        return e;
    }

    /**
     * Vuelve a numerar las filas desde el primer id, en el orden dado. Para que un catálogo sembrado tenga siempre los
     * mismos ids aunque el seeder cree algunas filas en un orden que cambia en cada JVM (revisión n.º 6). Solo para
     * filas a las que no apunta ninguna otra por id.
     */
    public void renumber(Comparator<T> order) {
        List<T> sorted = new ArrayList<>(rows);
        sorted.sort(order);
        long id = firstId;
        for (T r : sorted) {
            setId(r, id++);
        }
        nextId = id;
    }

    public void delete(Object e) {
        rows.removeIf(r -> r == e);
    }

    /** El repositorio de esta tabla. */
    public <R> R repository(Class<R> type) {
        Object proxy = Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[] { type }, (self, method, args) -> {
            Object[] a = args == null ? new Object[0] : args;
            if (method.getDeclaringClass() == Object.class) {
                return switch (method.getName()) {
                    case "equals" -> self == a[0];
                    case "hashCode" -> System.identityHashCode(self);
                    default -> "MemoryTable<" + name + ">";
                };
            }
            return answer(type, method, a);
        });
        return type.cast(proxy);
    }

    @SuppressWarnings("unchecked")
    private Object answer(Class<?> type, Method method, Object[] a) {
        String m = method.getName();
        switch (m) {
            case "save", "saveAndFlush":
                return save((T) a[0]);
            case "saveAll", "saveAllAndFlush": {
                List<T> saved = new ArrayList<>();
                ((Iterable<?>) a[0]).forEach(e -> saved.add(save((T) e)));
                return saved;
            }
            case "delete":
                delete(a[0]);
                return null;
            case "deleteAll", "deleteAllInBatch":
                if (a.length == 0) {
                    rows.clear();
                } else {
                    List<Object> gone = new ArrayList<>();
                    ((Iterable<?>) a[0]).forEach(gone::add);
                    gone.forEach(this::delete);
                }
                return null;
            case "count":
                return (long) rows.size();
            case "findAll":
                return rows();
            case "findById":
                return rows.stream().filter(r -> Objects.equals(idOf(r), a[0])).findFirst();
            case "flush":
                return null;
            default:
                if (m.contains("By")) {
                    return derived(method, a);
                }
                throw new UnsupportedOperationException("MemoryTable<" + name + ">: " + type.getSimpleName()
                        + " no sabe responder a " + m);
        }
    }

    /**
     * Consulta derivada por nombre: condiciones unidas con And (igualdad, LessThan[Equal] / GreaterThan[Equal] o
     * StartingWith) y, si lleva, OrderBy de una o varias propiedades (SlotAscIdAsc).
     */
    private Object derived(Method method, Object[] a) {
        String m = method.getName();
        String rest = m.substring(m.indexOf("By") + 2);
        String order = null;
        int ob = rest.indexOf("OrderBy");
        if (ob >= 0) {
            order = rest.substring(ob + 7);
            rest = rest.substring(0, ob);
        }
        List<String> conditions = rest.isEmpty() ? List.of() : List.of(rest.split("And"));
        if (conditions.size() != a.length) {
            throw new UnsupportedOperationException("MemoryTable<" + name + ">: no entiendo " + m);
        }
        List<T> found = new ArrayList<>(rows());
        for (int i = 0; i < conditions.size(); i++) {
            String condition = conditions.get(i);
            Object expected = a[i];
            String op = operator(condition);
            String prop = condition.substring(0, condition.length() - op.length());
            found.removeIf(r -> !matches(property(r, prop), op, expected));
        }
        if (order != null) {
            Comparator<T> all = null;
            for (String part : order.split("(?<=Asc|Desc)(?=[A-Z])")) {
                String prop = part.replaceAll("(Asc|Desc)$", "");
                Comparator<T> cmp = Comparator.comparing(r -> (Comparable<Object>) property(r, prop),
                        Comparator.nullsFirst(Comparator.naturalOrder()));
                cmp = part.endsWith("Desc") ? cmp.reversed() : cmp;
                all = all == null ? cmp : all.thenComparing(cmp);
            }
            found.sort(all);
        }
        Class<?> ret = method.getReturnType();
        if (m.startsWith("exists")) {
            return !found.isEmpty();
        }
        if (m.startsWith("count")) {
            return (long) found.size();
        }
        if (m.startsWith("delete") || m.startsWith("remove")) {
            found.forEach(this::delete);
            return null;
        }
        if (ret == Optional.class) {
            return found.stream().findFirst();
        }
        if (Collection.class.isAssignableFrom(ret) || ret == Iterable.class) {
            return found;
        }
        return found.isEmpty() ? null : found.get(0);
    }

    /** Comparaciones que entiende, además de la igualdad (las más largas primero). */
    private static final List<String> OPERATORS = List.of("LessThanEqual", "GreaterThanEqual", "LessThan",
            "GreaterThan", "StartingWith");

    private static String operator(String condition) {
        return OPERATORS.stream().filter(condition::endsWith).findFirst().orElse("");
    }

    private static boolean matches(Object actual, String op, Object expected) {
        if (op.isEmpty()) {
            return same(actual, expected);
        }
        if (op.equals("StartingWith")) {
            return actual != null && ((String) actual).startsWith((String) expected);
        }
        double x = ((Number) actual).doubleValue();
        double y = ((Number) expected).doubleValue();
        return switch (op) {
            case "LessThanEqual" -> x <= y;
            case "GreaterThanEqual" -> x >= y;
            case "LessThan" -> x < y;
            default -> x > y;
        };
    }

    private static boolean same(Object actual, Object expected) {
        if (actual instanceof Number x && expected instanceof Number y) {
            return x.longValue() == y.longValue() && x.doubleValue() == y.doubleValue();
        }
        return Objects.equals(actual, expected);
    }

    /** Valor de una propiedad en notación de Spring Data: "Code", "ShipClassId" (shipClass.id), "BattleGameId"... */
    static Object property(Object entity, String pascal) {
        if (entity == null) {
            return null;
        }
        Step step = STEPS.computeIfAbsent(entity.getClass(), c -> new ConcurrentHashMap<>())
                .computeIfAbsent(pascal, p -> step(entity.getClass(), p));
        Object v = get(step.field(), entity);
        return step.rest().isEmpty() ? v : property(v, step.rest());
    }

    /** El campo por el que empieza una propiedad y lo que queda por leer dentro de él (vacío: nada). */
    private record Step(Field field, String rest) {
    }

    /** Los pasos ya resueltos, por clase y propiedad: buscarlos en cada lectura hacía lentas las pruebas. */
    private static final Map<Class<?>, Map<String, Step>> STEPS = new ConcurrentHashMap<>();

    private static Step step(Class<?> type, String pascal) {
        String[] words = pascal.split("(?=[A-Z])");
        for (int k = words.length; k >= 1; k--) {
            String fieldName = Character.toLowerCase(words[0].charAt(0)) + words[0].substring(1)
                    + String.join("", java.util.Arrays.copyOfRange(words, 1, k));
            Field f = field(type, fieldName);
            if (f != null) {
                return new Step(f, String.join("", java.util.Arrays.copyOfRange(words, k, words.length)));
            }
        }
        throw new IllegalArgumentException(type.getSimpleName() + " no tiene la propiedad " + pascal);
    }

    private static Field field(Class<?> c, String name) {
        for (Class<?> k = c; k != null && k != Object.class; k = k.getSuperclass()) {
            try {
                Field f = k.getDeclaredField(name);
                f.setAccessible(true);
                return f;
            } catch (NoSuchFieldException e) {
                // sigue por la superclase
            }
        }
        return null;
    }

    private static Object get(Field f, Object o) {
        try {
            return f.get(o);
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
    }

    static Object idOf(Object e) {
        Field f = field(e.getClass(), "id");
        return f == null ? null : get(f, e);
    }

    private static void setId(Object e, long id) {
        Field f = field(e.getClass(), "id");
        try {
            f.set(e, f.getType() == Integer.class || f.getType() == int.class ? (Object) (int) id : (Object) id);
        } catch (IllegalAccessException ex) {
            throw new IllegalStateException(ex);
        }
    }
}
