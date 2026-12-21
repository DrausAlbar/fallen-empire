package com.microgames.fallenempire.testsupport;

import java.lang.reflect.Proxy;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;

/**
 * Repositorio en memoria para los tests puros (sin Spring ni BD): un proxy de la interfaz que responde a los métodos
 * dados por nombre (con sus argumentos) y falla, nombrándolo, con cualquier otro. Así un test que pasa por un servicio
 * con repositorios declara exactamente las consultas que usa.
 *
 * <pre>
 * BattleZoneRepository zones = FakeRepository.of(BattleZoneRepository.class)
 *         .on("findAllByOrderByAxisIndex", args -> zoneList)
 *         .build();
 * </pre>
 */
public final class FakeRepository<T> {

    private final Class<T> type;
    private final Map<String, Function<Object[], Object>> answers = new HashMap<>();

    private FakeRepository(Class<T> type) {
        this.type = type;
    }

    public static <T> FakeRepository<T> of(Class<T> type) {
        return new FakeRepository<>(type);
    }

    /** Respuesta del método (por nombre: las sobrecargas comparten respuesta). */
    public FakeRepository<T> on(String method, Function<Object[], Object> answer) {
        answers.put(method, answer);
        return this;
    }

    /** Un repositorio sin consultas: cualquier llamada falla. */
    public static <T> T empty(Class<T> type) {
        return of(type).build();
    }

    public T build() {
        Object proxy = Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[] { type }, (self, method, args) -> {
            String name = method.getName();
            if (method.getDeclaringClass() == Object.class) {
                return switch (name) {
                    case "equals" -> self == args[0];
                    case "hashCode" -> System.identityHashCode(self);
                    default -> "FakeRepository<" + type.getSimpleName() + ">";
                };
            }
            Function<Object[], Object> answer = answers.get(name);
            if (answer == null) {
                throw new UnsupportedOperationException(
                        "FakeRepository<" + type.getSimpleName() + ">: falta la respuesta de " + name);
            }
            return answer.apply(args == null ? new Object[0] : args);
        });
        return type.cast(proxy);
    }
}
