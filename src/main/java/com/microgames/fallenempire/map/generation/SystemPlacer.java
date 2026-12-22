package com.microgames.fallenempire.map.generation;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import com.microgames.fallenempire.map.generation.Geometry.Point;

/**
 * Posiciones de los sistemas dentro de un sector: al azar en un círculo alrededor de su centro, separados al menos
 * MIN_DISTANCE (si no cabe tras muchos intentos, se acepta más cerca). Relativas al centro del sector.
 */
final class SystemPlacer {

    /** Radio del círculo de un sector donde caen sus sistemas. */
    static final double RADIUS = 950;
    static final double MIN_DISTANCE = 280;
    static final int TRIES = 60;

    private SystemPlacer() {
    }

    static List<Point> place(int count, Random rng) {
        List<Point> out = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            Point best = null;
            double bestGap = -1;
            for (int t = 0; t < TRIES; t++) {
                Point p = randomInDisc(rng);
                double gap = nearest(out, p);
                if (gap >= MIN_DISTANCE) {
                    best = p;
                    break;
                }
                if (gap > bestGap) {
                    best = p;
                    bestGap = gap;
                }
            }
            out.add(best);
        }
        return out;
    }

    private static Point randomInDisc(Random rng) {
        double r = RADIUS * Math.sqrt(rng.nextDouble());
        double a = rng.nextDouble() * 2 * Math.PI;
        return new Point(Math.round(r * Math.cos(a)), Math.round(r * Math.sin(a)));
    }

    private static double nearest(List<Point> placed, Point p) {
        double min = Double.MAX_VALUE;
        for (Point q : placed) {
            min = Math.min(min, Geometry.distance(p.x(), p.y(), q.x(), q.y()));
        }
        return min;
    }
}
