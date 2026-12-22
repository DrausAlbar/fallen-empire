package com.microgames.fallenempire.map.generation;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import com.microgames.fallenempire.map.catalog.GalaxyShape;
import com.microgames.fallenempire.map.catalog.SectorRole;
import com.microgames.fallenempire.map.generation.Work.Sector;

/**
 * Dónde va cada sector, en anillos alrededor del centro: el núcleo imperial en el centro; las zonas de facción y parte
 * de los neutrales en el anillo interior; los iniciales en el exterior, a ángulos iguales (para que ninguno quede mejor
 * situado), con un neutral entre cada dos si hay bastantes. La forma de la galaxia gira, aplasta o desordena un poco
 * los anillos; los sectores iniciales nunca se desordenan.
 */
final class SectorLayout {

    /** Distancia entre centros de sectores vecinos, en unidades de mapa. */
    static final double SPACING = 2400;
    /** Desorden de los sectores que no son iniciales (fracción de SPACING). */
    static final double JITTER = 0.08;
    static final double CLUSTER_JITTER = 0.2;
    /** Giro de cada anillo en la espiral. */
    static final double SPIRAL_TWIST = Math.toRadians(28);
    /** Aplastamiento vertical de la elíptica. */
    static final double ELLIPSE_Y = 0.7;

    private SectorLayout() {
    }

    static void place(List<Sector> sectors, GalaxyShape shape, Random rng) {
        List<Sector> players = byRole(sectors, SectorRole.PLAYER_START);
        List<Sector> factions = byRole(sectors, SectorRole.FACTION_ZONE);
        List<Sector> neutrals = byRole(sectors, SectorRole.NORMAL);
        byRole(sectors, SectorRole.IMPERIAL_CORE).forEach(s -> at(s, 0, 0, 0));

        int outerNeutrals = players.isEmpty() ? 0 : Math.min(neutrals.size(), players.size());
        List<Sector> inner = new ArrayList<>(factions);
        inner.addAll(neutrals.subList(outerNeutrals, neutrals.size()));
        double innerRadius = inner.isEmpty() ? 0 : radiusFor(inner.size());
        double twist = shape == GalaxyShape.SPIRAL ? SPIRAL_TWIST : 0;
        double start = rng.nextDouble() * 2 * Math.PI;
        ring(inner, innerRadius, start, 0);

        int outerCount = players.size() + outerNeutrals;
        double outerRadius = Math.max(innerRadius + SPACING, radiusFor(outerCount));
        double step = players.isEmpty() ? 0 : 2 * Math.PI / players.size();
        for (int i = 0; i < players.size(); i++) {
            double a = start + twist + i * step;
            at(players.get(i), Math.cos(a) * outerRadius, Math.sin(a) * outerRadius, a);
        }
        for (int k = 0; k < outerNeutrals; k++) {
            int gap = k * players.size() / outerNeutrals;
            double a = start + twist + (gap + 0.5) * step;
            at(neutrals.get(k), Math.cos(a) * outerRadius, Math.sin(a) * outerRadius, a);
        }
        double jitter = (shape == GalaxyShape.CLUSTERS ? CLUSTER_JITTER : JITTER) * SPACING;
        for (Sector s : sectors) {
            if (s.spec.role() != SectorRole.PLAYER_START && s.spec.role() != SectorRole.IMPERIAL_CORE) {
                s.x += (rng.nextDouble() * 2 - 1) * jitter;
                s.y += (rng.nextDouble() * 2 - 1) * jitter;
            }
            if (shape == GalaxyShape.ELLIPTICAL) {
                s.y *= ELLIPSE_Y;
            }
        }
    }

    /** Radio de un anillo donde caben n sectores a SPACING de distancia (al menos SPACING). */
    static double radiusFor(int n) {
        return Math.max(SPACING, n * SPACING / (2 * Math.PI));
    }

    private static void ring(List<Sector> list, double radius, double start, double offset) {
        for (int i = 0; i < list.size(); i++) {
            double a = start + offset + i * 2 * Math.PI / list.size();
            at(list.get(i), Math.cos(a) * radius, Math.sin(a) * radius, a);
        }
    }

    private static void at(Sector s, double x, double y, double angle) {
        s.x = x;
        s.y = y;
        s.angle = angle;
    }

    private static List<Sector> byRole(List<Sector> sectors, SectorRole role) {
        return sectors.stream().filter(s -> s.spec.role() == role).toList();
    }
}
