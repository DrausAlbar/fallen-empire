package com.microgames.fallenempire.diplomacy.rules;

import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Cómo están dos jugadores en un momento (docs/plan-colonias.md P14b), de los tratados en vigor y las alianzas. Los
 * miembros de una alianza sin tratados libres cuentan con los tratados de su líder. Sin tratado son neutrales. Puras.
 */
public final class Relations {

    /** Un tratado en vigor entre dos jugadores ({@code a} es el protector en el protectorado). */
    public record Link(long a, long b, TreatyType type) {
    }

    private record Pair(long lo, long hi) {
    }

    private final Map<Pair, Set<TreatyType>> links = new HashMap<>();
    private final Map<Long, Long> protectorOf = new HashMap<>();
    private final Map<Long, Long> allianceOf;
    private final Map<Long, Long> effective;
    private final boolean freeForAll;

    /**
     * @param inForce   tratados en vigor
     * @param allianceOf alianza de cada jugador que está en una (con su salida aún sin cumplir)
     * @param effective quién firma por cada jugador (su líder si su alianza no tiene tratados libres)
     */
    public Relations(Collection<Link> inForce, Map<Long, Long> allianceOf, Map<Long, Long> effective) {
        this(inForce, allianceOf, effective, false);
    }

    private Relations(Collection<Link> inForce, Map<Long, Long> allianceOf, Map<Long, Long> effective,
                      boolean freeForAll) {
        this.allianceOf = Map.copyOf(allianceOf);
        this.effective = Map.copyOf(effective);
        this.freeForAll = freeForAll;
        for (Link l : inForce) {
            links.computeIfAbsent(key(l.a(), l.b()), k -> new HashSet<>()).add(l.type());
            if (l.type() == TreatyType.VASSALAGE) {
                protectorOf.put(l.b(), l.a());
            }
        }
    }

    /** Todos contra todos (como antes de la diplomacia): todos los jugadores distintos están en guerra. */
    public static Relations freeForAll() {
        return new Relations(java.util.List.of(), Map.of(), Map.of(), true);
    }

    /** Nadie firmó nada: todos neutrales. */
    public static Relations none() {
        return new Relations(java.util.List.of(), Map.of(), Map.of());
    }

    public long effective(long player) {
        return effective.getOrDefault(player, player);
    }

    public Long allianceOf(long player) {
        return allianceOf.get(player);
    }

    /** Si son el mismo jugador o de la misma alianza. */
    public boolean allied(long a, long b) {
        if (a == b) {
            return true;
        }
        Long x = allianceOf.get(a);
        return x != null && Objects.equals(x, allianceOf.get(b));
    }

    /** Si hay en vigor ese tratado entre quienes firman por ellos. */
    public boolean has(long a, long b, TreatyType type) {
        long ea = effective(a);
        long eb = effective(b);
        return ea != eb && links.getOrDefault(key(ea, eb), Set.of()).contains(type);
    }

    /** Si se combaten: en guerra y no aliados. */
    public boolean hostile(long a, long b) {
        if (allied(a, b)) {
            return false;
        }
        return freeForAll || has(a, b, TreatyType.WAR);
    }

    /** Si {@code viewer} ve lo que ve {@code other}: aliados o intercambio de visión. */
    public boolean sharesVision(long viewer, long other) {
        return viewer != other && (allied(viewer, other) || has(viewer, other, TreatyType.VISION));
    }

    /** Si una flota de {@code owner} puede detenerse en un sistema que controla {@code controller} (o nadie). */
    public boolean mayStop(long owner, Long controller) {
        return controller == null || allied(owner, controller) || has(owner, controller, TreatyType.PASSAGE)
                || hostile(owner, controller);
    }

    /** El protector de un vasallo, o null. */
    public Long protectorOf(long vassal) {
        return protectorOf.get(effective(vassal));
    }

    private static Pair key(long a, long b) {
        return new Pair(Math.min(a, b), Math.max(a, b));
    }
}