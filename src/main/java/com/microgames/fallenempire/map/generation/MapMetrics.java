package com.microgames.fallenempire.map.generation;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import com.microgames.fallenempire.map.catalog.SectorRole;
import com.microgames.fallenempire.map.generation.GeneratedGalaxy.Body;
import com.microgames.fallenempire.map.generation.GeneratedGalaxy.Lane;
import com.microgames.fallenempire.map.generation.GeneratedGalaxy.Source;

/**
 * Medidas de un mapa generado, para la vista previa de la herramienta y los tests: distancias en saltos por las rutas,
 * equidad de los inicios (territorio, vecinos, distancia a los demás, al núcleo y a las facciones) y reparto de
 * recursos (fuentes y rendimiento por recurso y por sector). Puro: solo lee el mapa.
 */
public final class MapMetrics {

    /** Sin camino por las rutas. */
    public static final int UNREACHABLE = -1;

    /**
     * Equidad de un sector inicial: su sistema natal; su territorio (sistemas más cerca de su planeta natal que de
     * cualquier otro, en saltos) y el rendimiento de las fuentes de ese territorio; sistemas a pocos saltos; y saltos
     * al natal más cercano, al núcleo imperial y a la zona de facción más cercana.
     */
    public record StartFairness(int sector, int homeSystem, int territory, int territoryYield, int nearby,
                                int toHome, int toCore, int toFaction) {
    }

    /** Un recurso en el mapa: cuántas fuentes, su rendimiento sumado (en %) y cuántas de cada nivel de riqueza. */
    public record ResourceShare(String resource, int sources, int totalYield, Map<String, Integer> byRichness) {
    }

    private MapMetrics() {
    }

    // ---------- Saltos ----------

    /** Vecinos de cada sistema por las rutas. */
    public static List<List<Integer>> adjacency(GeneratedGalaxy map) {
        List<List<Integer>> adj = new ArrayList<>();
        map.systems().forEach(s -> adj.add(new ArrayList<>()));
        for (Lane l : map.lanes()) {
            adj.get(l.a()).add(l.b());
            adj.get(l.b()).add(l.a());
        }
        return adj;
    }

    /** Saltos desde un sistema a todos los demás ({@link #UNREACHABLE} si no hay camino). */
    public static int[] jumpsFrom(List<List<Integer>> adj, int start) {
        int[] d = new int[adj.size()];
        Arrays.fill(d, UNREACHABLE);
        d[start] = 0;
        Deque<Integer> queue = new ArrayDeque<>(List.of(start));
        while (!queue.isEmpty()) {
            int s = queue.poll();
            for (int n : adj.get(s)) {
                if (d[n] == UNREACHABLE) {
                    d[n] = d[s] + 1;
                    queue.add(n);
                }
            }
        }
        return d;
    }

    /** Sistemas con planeta natal, en orden. */
    public static List<Integer> homeSystems(GeneratedGalaxy map) {
        return map.bodies().stream().filter(Body::home).map(Body::system).distinct().sorted().toList();
    }

    // ---------- Equidad ----------

    /** Equidad de cada inicio, en el orden de sus sistemas natales; {@code nearbyJumps} fija qué es "cerca". */
    public static List<StartFairness> fairness(GeneratedGalaxy map, int nearbyJumps) {
        List<List<Integer>> adj = adjacency(map);
        List<Integer> homes = homeSystems(map);
        List<int[]> dist = homes.stream().map(h -> jumpsFrom(adj, h)).toList();
        int[] owner = territoryOwners(dist, map.systems().size());
        int[] yieldBySystem = yieldBySystem(map);
        List<StartFairness> out = new ArrayList<>();
        for (int i = 0; i < homes.size(); i++) {
            int[] d = dist.get(i);
            int territory = 0;
            int territoryYield = 0;
            int nearby = 0;
            for (int s = 0; s < d.length; s++) {
                if (owner[s] == i) {
                    territory++;
                    territoryYield += yieldBySystem[s];
                }
                if (s != homes.get(i) && d[s] != UNREACHABLE && d[s] <= nearbyJumps) {
                    nearby++;
                }
            }
            int toHome = UNREACHABLE;
            for (int j = 0; j < homes.size(); j++) {
                if (j != i) {
                    toHome = closer(toHome, d[homes.get(j)]);
                }
            }
            out.add(new StartFairness(map.systems().get(homes.get(i)).sector(), homes.get(i), territory,
                    territoryYield, nearby, toHome, toRole(map, d, SectorRole.IMPERIAL_CORE),
                    toRole(map, d, SectorRole.FACTION_ZONE)));
        }
        return out;
    }

    /** Inicio dueño de cada sistema: el de menos saltos; si empatan dos o más, nadie (-1). */
    static int[] territoryOwners(List<int[]> dist, int systems) {
        int[] owner = new int[systems];
        for (int s = 0; s < systems; s++) {
            int best = Integer.MAX_VALUE;
            owner[s] = -1;
            for (int i = 0; i < dist.size(); i++) {
                int d = dist.get(i)[s];
                if (d == UNREACHABLE) {
                    continue;
                }
                if (d < best) {
                    best = d;
                    owner[s] = i;
                } else if (d == best) {
                    owner[s] = -1;
                }
            }
        }
        return owner;
    }

    private static int toRole(GeneratedGalaxy map, int[] d, SectorRole role) {
        int best = UNREACHABLE;
        for (int s = 0; s < d.length; s++) {
            if (map.sectors().get(map.systems().get(s).sector()).role() == role) {
                best = closer(best, d[s]);
            }
        }
        return best;
    }

    private static int closer(int a, int b) {
        if (a == UNREACHABLE) {
            return b;
        }
        return b == UNREACHABLE ? a : Math.min(a, b);
    }

    // ---------- Recursos ----------

    /** Rendimiento sumado de las fuentes de cada sistema (en %). */
    public static int[] yieldBySystem(GeneratedGalaxy map) {
        int[] out = new int[map.systems().size()];
        for (Body b : map.bodies()) {
            out[b.system()] += sources(b).stream().mapToInt(Source::yieldPercent).sum();
        }
        return out;
    }

    /** Cada recurso con fuentes en el mapa, por código. */
    public static Map<String, ResourceShare> resources(GeneratedGalaxy map) {
        Map<String, int[]> totals = new TreeMap<>();
        Map<String, Map<String, Integer>> levels = new TreeMap<>();
        for (Body b : map.bodies()) {
            for (Source s : sources(b)) {
                int[] t = totals.computeIfAbsent(s.resourceCode(), k -> new int[2]);
                t[0]++;
                t[1] += s.yieldPercent();
                levels.computeIfAbsent(s.resourceCode(), k -> new TreeMap<>()).merge(s.richnessCode(), 1, Integer::sum);
            }
        }
        Map<String, ResourceShare> out = new LinkedHashMap<>();
        totals.forEach((r, t) -> out.put(r, new ResourceShare(r, t[0], t[1], levels.get(r))));
        return out;
    }

    /** Rendimiento sumado (en %) de cada recurso en los sistemas de un sector. */
    public static Map<String, Integer> sectorYield(GeneratedGalaxy map, int sector) {
        Map<String, Integer> out = new TreeMap<>();
        for (Body b : map.bodies()) {
            if (map.systems().get(b.system()).sector() == sector) {
                sources(b).forEach(s -> out.merge(s.resourceCode(), s.yieldPercent(), Integer::sum));
            }
        }
        return out;
    }

    private static List<Source> sources(Body b) {
        return b.districts().stream().flatMap(d -> d.sources().stream()).toList();
    }
}
