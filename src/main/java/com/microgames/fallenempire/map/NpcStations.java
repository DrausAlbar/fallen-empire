package com.microgames.fallenempire.map;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.microgames.fallenempire.map.catalog.SectorRole;

/**
 * Estaciones de mercado de los sectores no jugadores (docs/plan-colonias.md 8.1): el núcleo imperial y cada zona de
 * facción tienen una, en su sistema más cercano al centro del sector (con empate, el de menor id). La del núcleo es el
 * sistema imperial. Todos conocen dónde están. Sin estado: se calcula de las posiciones del mapa.
 */
public final class NpcStations {

    private NpcStations() {
    }

    /** Si un sector es de una facción no jugadora (núcleo imperial o zona de facción). */
    public static boolean npc(SectorRole role) {
        return role == SectorRole.IMPERIAL_CORE || role == SectorRole.FACTION_ZONE;
    }

    /** Sistema de la estación de cada sector no jugador: id de sector → id de sistema. */
    public static Map<Long, Long> stations(List<StarSystem> systems) {
        Map<Long, StarSystem> best = new HashMap<>();
        for (StarSystem s : systems) {
            Sector sector = s.getSector();
            if (!npc(sector.getRole())) {
                continue;
            }
            StarSystem current = best.get(sector.getId());
            if (current == null || closer(s, current, sector)) {
                best.put(sector.getId(), s);
            }
        }
        Map<Long, Long> out = new HashMap<>();
        best.forEach((sector, system) -> out.put(sector, system.getId()));
        return out;
    }

    private static boolean closer(StarSystem a, StarSystem b, Sector sector) {
        long da = distance2(a, sector);
        long db = distance2(b, sector);
        return da < db || (da == db && a.getId() < b.getId());
    }

    private static long distance2(StarSystem s, Sector sector) {
        long dx = s.getX() - sector.getX();
        long dy = s.getY() - sector.getY();
        return dx * dx + dy * dy;
    }
}