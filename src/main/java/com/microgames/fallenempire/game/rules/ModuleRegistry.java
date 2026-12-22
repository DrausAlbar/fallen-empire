package com.microgames.fallenempire.game.rules;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Registro de una familia de piezas intercambiables: la lista fija, en orden, sin Spring (como el registro de
 * misiones de la batalla). Para añadir una pieza: su clase y una línea en la lista de su familia.
 */
public final class ModuleRegistry<T extends ColonyModule> {

    private final List<T> all;

    public ModuleRegistry(List<T> modules) {
        Set<String> codes = new HashSet<>();
        for (T m : modules) {
            if (m.code() == null || m.code().isBlank() || !codes.add(m.code())) {
                throw new IllegalArgumentException("Código vacío o repetido en el registro: " + m.code());
            }
        }
        this.all = List.copyOf(modules);
    }

    /** Todas, en el orden del registro. */
    public List<T> all() {
        return all;
    }

    /** La pieza con ese código. */
    public Optional<T> find(String code) {
        return all.stream().filter(m -> m.code().equals(code)).findFirst();
    }

    /** Las que ya funcionan en las partidas. */
    public List<T> ready() {
        return all.stream().filter(ColonyModule::ready).toList();
    }
}