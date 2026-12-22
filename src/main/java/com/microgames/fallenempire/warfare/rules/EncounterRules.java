package com.microgames.fallenempire.warfare.rules;

import java.util.Collection;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.Collectors;

/**
 * Encuentros (docs/plan-colonias.md 7.1): hay encuentro en un sistema cuando están paradas en él flotas de dueños
 * hostiles entre sí. Hasta la diplomacia (fase 11) todos los imperios son hostiles; la protección imperial no impide
 * combatir. Una flota que solo pasa por un sistema no se encuentra con nadie, salvo que la intercepten
 * ({@link InterceptionRules}).
 */
public final class EncounterRules {

    private EncounterRules() {
    }

    /** Una flota parada: dónde está y de quién es. */
    public record Presence(long systemId, long ownerId) {
    }

    /** Si dos imperios son hostiles sin diplomacia (todos los distintos). */
    public static boolean hostile(long ownerA, long ownerB) {
        return Hostility.ALL.hostile(ownerA, ownerB);
    }

    /** Sistemas con encuentro y los dueños presentes en cada uno, en orden. */
    public static Map<Long, Set<Long>> encounters(Collection<Presence> presences) {
        return encounters(presences, Hostility.ALL);
    }

    /** Sistemas con encuentro y, en cada uno, los dueños que tienen allí algún hostil (sin los neutrales). */
    public static Map<Long, Set<Long>> encounters(Collection<Presence> presences, Hostility hostility) {
        Map<Long, Set<Long>> owners = new TreeMap<>();
        for (Presence p : presences) {
            owners.computeIfAbsent(p.systemId(), k -> new TreeSet<>()).add(p.ownerId());
        }
        Map<Long, Set<Long>> out = new TreeMap<>();
        owners.forEach((system, present) -> {
            Set<Long> fighting = new TreeSet<>();
            for (long a : present) {
                for (long b : present) {
                    if (hostility.hostile(a, b)) {
                        fighting.add(a);
                    }
                }
            }
            if (!fighting.isEmpty()) {
                out.put(system, fighting);
            }
        });
        return out;
    }

    /** Los dueños como texto guardable: "3,7". */
    public static String format(Set<Long> owners) {
        return owners.stream().map(String::valueOf).collect(Collectors.joining(","));
    }
}