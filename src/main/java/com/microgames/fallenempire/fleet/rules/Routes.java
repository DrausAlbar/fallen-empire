package com.microgames.fallenempire.fleet.rules;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.TreeMap;

/**
 * Caminos por las rutas del mapa (docs/plan-colonias.md 6.4): el más corto en longitud, que a velocidad fija es también
 * el más rápido. Determinista: a igual longitud gana el sistema de id menor.
 */
public final class Routes {

    private Routes() {
    }

    /** Una ruta entre dos sistemas, con su longitud en unidades del mapa. */
    public record Lane(long a, long b, double length) {
    }

    /** Un tramo hacia un sistema vecino. */
    public record Edge(long to, double length) {
    }

    /** Las rutas como vecinos de cada sistema (ordenados por id). */
    public static Map<Long, List<Edge>> graph(Collection<Lane> lanes) {
        Map<Long, List<Edge>> out = new TreeMap<>();
        for (Lane l : lanes) {
            out.computeIfAbsent(l.a(), k -> new ArrayList<>()).add(new Edge(l.b(), l.length()));
            out.computeIfAbsent(l.b(), k -> new ArrayList<>()).add(new Edge(l.a(), l.length()));
        }
        out.values().forEach(list -> list.sort((x, y) -> Long.compare(x.to(), y.to())));
        return out;
    }

    /**
     * Los sistemas del camino más corto, sin el de salida y con el de llegada; vacío si no hay camino o si salida y
     * llegada son el mismo.
     */
    public static List<Long> shortestPath(Map<Long, List<Edge>> graph, long from, long to) {
        if (from == to || !graph.containsKey(from) || !graph.containsKey(to)) {
            return List.of();
        }
        Map<Long, Double> dist = new HashMap<>();
        Map<Long, Long> prev = new HashMap<>();
        record Step(long system, double dist) {
        }
        PriorityQueue<Step> open = new PriorityQueue<>((x, y) -> x.dist() != y.dist()
                ? Double.compare(x.dist(), y.dist()) : Long.compare(x.system(), y.system()));
        dist.put(from, 0.0);
        open.add(new Step(from, 0));
        while (!open.isEmpty()) {
            Step s = open.poll();
            if (s.dist() > dist.getOrDefault(s.system(), Double.MAX_VALUE)) {
                continue;
            }
            if (s.system() == to) {
                break;
            }
            for (Edge e : graph.getOrDefault(s.system(), List.of())) {
                double d = s.dist() + e.length();
                if (d < dist.getOrDefault(e.to(), Double.MAX_VALUE)) {
                    dist.put(e.to(), d);
                    prev.put(e.to(), s.system());
                    open.add(new Step(e.to(), d));
                }
            }
        }
        if (!prev.containsKey(to)) {
            return List.of();
        }
        List<Long> path = new ArrayList<>();
        for (long at = to; at != from; at = prev.get(at)) {
            path.add(at);
        }
        Collections.reverse(path);
        return path;
    }

    /** Longitud de la ruta directa entre dos sistemas vecinos, o -1 si no hay. */
    public static double length(Map<Long, List<Edge>> graph, long from, long to) {
        return graph.getOrDefault(from, List.of()).stream().filter(e -> e.to() == to).mapToDouble(Edge::length)
                .findFirst().orElse(-1);
    }
}