package com.microgames.fallenempire.colony.rules;

/** Una curva por tramos rectos entre puntos ({@code x} creciente); fuera de ellos, el valor del extremo. Pura. */
record Curve(double[] x, double[] y) {

    double at(double v) {
        if (v <= x[0]) {
            return y[0];
        }
        for (int i = 1; i < x.length; i++) {
            if (v <= x[i]) {
                return y[i - 1] + (y[i] - y[i - 1]) * (v - x[i - 1]) / (x[i] - x[i - 1]);
            }
        }
        return y[y.length - 1];
    }
}
