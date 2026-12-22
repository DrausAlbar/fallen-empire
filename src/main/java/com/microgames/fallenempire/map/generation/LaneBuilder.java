package com.microgames.fallenempire.map.generation;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.microgames.fallenempire.map.generation.GeneratedGalaxy.Lane;
import com.microgames.fallenempire.map.generation.Geometry.Point;

/**
 * Rutas entre sistemas. Dentro de un sector: el árbol mínimo que los une a todos y unas pocas rutas más, las más cortas
 * que no cruzan otra. Entre sectores vecinos (grafo de Gabriel de sus centros, con distancia tope): pocas rutas, las
 * más cortas entre sistemas distintos; son los cuellos de botella. Como el árbol de sectores está en los vecinos y cada
 * sector está unido por dentro, el mapa es conexo. Todo determinista: los empates se deshacen por índice.
 */
final class LaneBuilder {

    /** Dos sectores son vecinos si sus centros están a menos de esto × SectorLayout.SPACING (o en el árbol mínimo). */
    static final double NEIGHBOR_FACTOR = 1.6;
    /** Una ruta extra dentro de un sector no pasa de esto × la media de las del árbol. */
    static final double MAX_EXTRA_FACTOR = 2.0;

    private final List<Point> points;
    private final List<Lane> lanes = new ArrayList<>();
    private final Set<Long> keys = new HashSet<>();

    LaneBuilder(List<Point> points) {
        this.points = points;
    }

    List<Lane> lanes() {
        return List.copyOf(lanes);
    }

    /** Árbol mínimo de los sistemas del sector y {@code extraPercent} % de rutas más (sobre el nº de sistemas). */
    void intraSector(List<Integer> systems, int extraPercent) {
        List<int[]> tree = minimumTree(systems, points);
        double total = 0;
        for (int[] e : tree) {
            add(e[0], e[1], false);
            total += length(e[0], e[1]);
        }
        if (tree.isEmpty()) {
            return;
        }
        double maxLength = MAX_EXTRA_FACTOR * total / tree.size();
        int extras = (int) Math.round(systems.size() * extraPercent / 100.0);
        for (int[] e : pairs(systems, systems)) {
            if (extras <= 0) {
                break;
            }
            if (!has(e[0], e[1]) && length(e[0], e[1]) <= maxLength && !crossesAny(e[0], e[1])) {
                add(e[0], e[1], false);
                extras--;
            }
        }
    }

    /** Entre dos sectores vecinos: {@code count} rutas, las más cortas entre sistemas distintos que no cruzan otra. */
    void interSector(List<Integer> a, List<Integer> b, int count) {
        Set<Integer> used = new HashSet<>();
        int added = 0;
        List<int[]> candidates = pairs(a, b);
        for (int[] e : candidates) {
            if (added >= count) {
                break;
            }
            if (!used.contains(e[0]) && !used.contains(e[1]) && !has(e[0], e[1]) && !crossesAny(e[0], e[1])) {
                add(e[0], e[1], true);
                used.add(e[0]);
                used.add(e[1]);
                added++;
            }
        }
        if (added == 0 && !candidates.isEmpty()) {
            int[] e = candidates.get(0); // la conexión manda: si todas cruzan, la más corta
            add(e[0], e[1], true);
        }
    }

    /** Pares de sectores vecinos (i &lt; j): grafo de Gabriel de los centros con distancia tope, más el árbol mínimo. */
    static List<int[]> sectorNeighbors(List<Point> centers, double spacing) {
        List<Integer> all = new ArrayList<>();
        for (int i = 0; i < centers.size(); i++) {
            all.add(i);
        }
        Set<Long> chosen = new HashSet<>();
        List<int[]> out = new ArrayList<>();
        for (int[] e : minimumTree(all, centers)) {
            chosen.add(key(e[0], e[1]));
            out.add(e);
        }
        for (int i = 0; i < centers.size(); i++) {
            for (int j = i + 1; j < centers.size(); j++) {
                Point p = centers.get(i);
                Point q = centers.get(j);
                if (!chosen.contains(key(i, j)) && Geometry.distance(p.x(), p.y(), q.x(), q.y())
                        <= NEIGHBOR_FACTOR * spacing && gabriel(centers, i, j)) {
                    chosen.add(key(i, j));
                    out.add(new int[] { i, j });
                }
            }
        }
        out.sort(Comparator.<int[]>comparingInt(e -> e[0]).thenComparingInt(e -> e[1]));
        return out;
    }

    // ---------- Piezas ----------

    /** Árbol mínimo (Prim) de unos puntos, empezando por el primero; aristas con el índice menor primero. */
    static List<int[]> minimumTree(List<Integer> nodes, List<Point> pts) {
        List<int[]> out = new ArrayList<>();
        if (nodes.size() < 2) {
            return out;
        }
        Set<Integer> in = new HashSet<>();
        in.add(nodes.get(0));
        while (in.size() < nodes.size()) {
            int[] best = null;
            double bestLength = Double.MAX_VALUE;
            for (int u : nodes) {
                if (!in.contains(u)) {
                    continue;
                }
                for (int v : nodes) {
                    if (in.contains(v)) {
                        continue;
                    }
                    double d = dist(pts, u, v);
                    if (d < bestLength) {
                        bestLength = d;
                        best = new int[] { Math.min(u, v), Math.max(u, v) };
                    }
                }
            }
            in.add(in.contains(best[0]) ? best[1] : best[0]);
            out.add(best);
        }
        return out;
    }

    /** Ningún otro centro dentro del círculo que tiene a i-j por diámetro. */
    private static boolean gabriel(List<Point> pts, int i, int j) {
        Point p = pts.get(i);
        Point q = pts.get(j);
        double mx = (p.x() + q.x()) / 2;
        double my = (p.y() + q.y()) / 2;
        double r = Geometry.distance(p.x(), p.y(), q.x(), q.y()) / 2;
        for (int k = 0; k < pts.size(); k++) {
            if (k != i && k != j && Geometry.distance(mx, my, pts.get(k).x(), pts.get(k).y()) < r) {
                return false;
            }
        }
        return true;
    }

    /** Todos los pares (a de la primera lista, b de la segunda, distintos), del más corto al más largo. */
    private List<int[]> pairs(List<Integer> first, List<Integer> second) {
        List<int[]> out = new ArrayList<>();
        Set<Long> seen = new HashSet<>();
        for (int u : first) {
            for (int v : second) {
                if (u != v && seen.add(key(u, v))) {
                    out.add(new int[] { Math.min(u, v), Math.max(u, v) });
                }
            }
        }
        out.sort(Comparator.<int[]>comparingDouble(e -> length(e[0], e[1])).thenComparingInt(e -> e[0])
                .thenComparingInt(e -> e[1]));
        return out;
    }

    private boolean crossesAny(int a, int b) {
        for (Lane l : lanes) {
            if (Geometry.crosses(points.get(a), points.get(b), points.get(l.a()), points.get(l.b()))) {
                return true;
            }
        }
        return false;
    }

    private void add(int a, int b, boolean inter) {
        if (keys.add(key(a, b))) {
            lanes.add(new Lane(Math.min(a, b), Math.max(a, b), inter));
        }
    }

    private boolean has(int a, int b) {
        return keys.contains(key(a, b));
    }

    private double length(int a, int b) {
        return dist(points, a, b);
    }

    private static double dist(List<Point> pts, int a, int b) {
        return Geometry.distance(pts.get(a).x(), pts.get(a).y(), pts.get(b).x(), pts.get(b).y());
    }

    private static long key(int a, int b) {
        return ((long) Math.min(a, b) << 32) | Math.max(a, b);
    }
}
