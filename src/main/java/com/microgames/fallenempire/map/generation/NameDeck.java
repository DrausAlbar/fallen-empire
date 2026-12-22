package com.microgames.fallenempire.map.generation;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * Baraja de nombres sin repetir: se baraja una vez con el azar del generador y se reparte en orden. Si se acaba, vuelve
 * a empezar con un número romano detrás ("Vela II").
 */
final class NameDeck {

    private final List<String> names;
    private int next;

    NameDeck(List<String> names, Random rng) {
        this.names = new ArrayList<>(names);
        Collections.shuffle(this.names, rng);
        if (this.names.isEmpty()) {
            this.names.add("Sin nombre");
        }
    }

    String next() {
        int round = next / names.size();
        String name = names.get(next % names.size());
        next++;
        return round == 0 ? name : name + " " + roman(round + 1);
    }

    /** Número romano (1..3999). */
    static String roman(int n) {
        int[] values = { 1000, 900, 500, 400, 100, 90, 50, 40, 10, 9, 5, 4, 1 };
        String[] symbols = { "M", "CM", "D", "CD", "C", "XC", "L", "XL", "X", "IX", "V", "IV", "I" };
        StringBuilder sb = new StringBuilder();
        int rest = n;
        for (int i = 0; i < values.length; i++) {
            while (rest >= values[i]) {
                sb.append(symbols[i]);
                rest -= values[i];
            }
        }
        return sb.toString();
    }
}
