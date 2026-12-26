package com.microgames.fallenempire.colony.rules;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Los trabajadores de una colonia, por grupos. La población crece habitante a habitante, pero solo trabaja por grupos
 * enteros de {@link #GROUP_SIZE}: 1327 habitantes son 13 grupos. Cada edificio tiene unos espacios de trabajo (por
 * nivel) y en cada espacio cabe un grupo; los grupos que no caben o no se asignan están sin trabajo.
 * <p>
 * El reparto ({@link #assign}) no se guarda: se calcula cada vez con la población y lo que haya fijado el jugador.
 * Primero, los edificios con los grupos fijados; después, los automáticos: los que dan energía se llenan antes y los
 * demás reciben un grupo cada uno, vuelta tras vuelta. Pura.
 *
 * @param groups   grupos de población de la colonia
 * @param assigned grupos asignados a cada edificio, por id
 * @param spaces   espacios de trabajo de cada edificio, por id
 */
public record Workforce(int groups, Map<Long, Integer> assigned, Map<Long, Integer> spaces) {

    /** Habitantes de un grupo de población. */
    public static final int GROUP_SIZE = 100;

    public static final String NOT_A_WORKPLACE = "Ese edificio no tiene espacios de trabajo.";
    public static final String NO_GROUPS_LEFT = "No quedan grupos de población: los demás ya están fijados en otros "
            + "edificios.";

    /**
     * Un edificio con espacios de trabajo; {@code wanted}: los grupos que ha fijado el jugador, o {@code null} si es
     * automático; {@code first}: si se llena antes que los demás automáticos (los que dan energía).
     */
    public record Post(long id, int spaces, Integer wanted, boolean first) {

        /** Los grupos fijados que caben; 0 si es automático. */
        int fixed() {
            return wanted == null ? 0 : Math.max(0, Math.min(spaces, wanted));
        }
    }

    /** Grupos enteros de esos habitantes. */
    public static int groupsOf(double population) {
        return (int) Math.floor(Math.max(0, population) / GROUP_SIZE);
    }

    /** El reparto de los grupos entre los edificios, en el orden de la lista. */
    public static Workforce assign(int groups, List<Post> posts) {
        Map<Long, Integer> spaces = new LinkedHashMap<>();
        Map<Long, Integer> assigned = new LinkedHashMap<>();
        for (Post p : posts) {
            spaces.put(p.id(), p.spaces());
            assigned.put(p.id(), 0);
        }
        int left = fill(posts.stream().filter(p -> p.wanted() != null).toList(), groups, assigned);
        List<Post> automatic = posts.stream().filter(p -> p.wanted() == null).toList();
        left = fill(automatic.stream().filter(Post::first).toList(), left, assigned);
        share(automatic.stream().filter(p -> !p.first()).toList(), left, assigned);
        return new Workforce(groups, assigned, spaces);
    }

    /** Llena los edificios uno tras otro (los fijados, hasta lo fijado); devuelve los grupos que quedan. */
    private static int fill(List<Post> posts, int groups, Map<Long, Integer> assigned) {
        int left = groups;
        for (Post p : posts) {
            int n = Math.min(left, p.wanted() == null ? p.spaces() : p.fixed());
            assigned.put(p.id(), n);
            left -= n;
        }
        return left;
    }

    /** Un grupo a cada edificio, vuelta tras vuelta, mientras queden grupos y espacios. */
    private static void share(List<Post> posts, int groups, Map<Long, Integer> assigned) {
        int left = groups;
        List<Post> open = new ArrayList<>(posts);
        while (left > 0 && !open.isEmpty()) {
            open.removeIf(p -> assigned.get(p.id()) >= p.spaces());
            for (Post p : open) {
                if (left > 0) {
                    assigned.merge(p.id(), 1, Integer::sum);
                    left--;
                }
            }
        }
    }

    /** Por qué no se pueden fijar esos grupos en un edificio, o {@code null}. */
    public static String fixProblem(int groups, List<Post> posts, long id, int wanted) {
        Post post = posts.stream().filter(p -> p.id() == id).findFirst().orElse(null);
        if (post == null) {
            return NOT_A_WORKPLACE;
        }
        if (wanted < 0 || wanted > post.spaces()) {
            return "Ese edificio admite de 0 a " + post.spaces() + " grupos.";
        }
        int others = posts.stream().filter(p -> p.id() != id).mapToInt(Post::fixed).sum();
        return wanted > 0 && others + wanted > groups ? NO_GROUPS_LEFT : null;
    }

    /** Grupos con trabajo. */
    public int workers() {
        return assigned.values().stream().mapToInt(Integer::intValue).sum();
    }

    /** Grupos sin trabajo. */
    public int idle() {
        return groups - workers();
    }

    public int totalSpaces() {
        return spaces.values().stream().mapToInt(Integer::intValue).sum();
    }

    public int assignedTo(long buildingId) {
        return assigned.getOrDefault(buildingId, 0);
    }

    /** Parte cubierta de los espacios de un edificio (1 si no tiene). */
    public double staffing(long buildingId) {
        int s = spaces.getOrDefault(buildingId, 0);
        return s <= 0 ? 1 : (double) assignedTo(buildingId) / s;
    }
}
