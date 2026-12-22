package com.microgames.fallenempire.map.generation;

/** Cuentas en el plano del mapa: distancias, giros y cruces de rutas. */
final class Geometry {

    private Geometry() {
    }

    record Point(double x, double y) {
    }

    static double distance(double ax, double ay, double bx, double by) {
        return Math.hypot(ax - bx, ay - by);
    }

    /** Gira un punto alrededor del origen. */
    static Point rotate(double x, double y, double angle) {
        double cos = Math.cos(angle);
        double sin = Math.sin(angle);
        return new Point(x * cos - y * sin, x * sin + y * cos);
    }

    /**
     * Si los segmentos AB y CD se cortan en un punto que no es un extremo común (dos rutas que salen del mismo sistema
     * no se cruzan).
     */
    static boolean crosses(Point a, Point b, Point c, Point d) {
        if (same(a, c) || same(a, d) || same(b, c) || same(b, d)) {
            return false;
        }
        double d1 = cross(c, d, a);
        double d2 = cross(c, d, b);
        double d3 = cross(a, b, c);
        double d4 = cross(a, b, d);
        return ((d1 > 0 && d2 < 0) || (d1 < 0 && d2 > 0)) && ((d3 > 0 && d4 < 0) || (d3 < 0 && d4 > 0));
    }

    private static double cross(Point o, Point p, Point q) {
        return (p.x() - o.x()) * (q.y() - o.y()) - (p.y() - o.y()) * (q.x() - o.x());
    }

    private static boolean same(Point p, Point q) {
        return p.x() == q.x() && p.y() == q.y();
    }
}
