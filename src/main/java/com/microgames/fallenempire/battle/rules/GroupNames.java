package com.microgames.fallenempire.battle.rules;

import java.util.Map;

import com.microgames.fallenempire.battle.entities.BattleSide;
import com.microgames.fallenempire.battle.entities.BattleStack;
import com.microgames.fallenempire.battle.entities.ShipClass;

/**
 * Nombres cortos de los grupos, para identificarlos en la pantalla.
 * - Propios: abreviatura de la clase y un número del bando ("CL-3"). Se asigna al crear el grupo o al separarse una
 *   parte (que recibe un número nuevo); al unirse dos grupos se queda el del receptor.
 * - Enemigos: un indicativo ("K07") que no dice nada del grupo: ni su clase ni su número real. Es estable durante la
 *   batalla y distinto para cada observador; cambia si el grupo reaparece tras dejar un último contacto (alias). Se
 *   calcula; solo se guarda el alias.
 */
public final class GroupNames {

    private static final Map<String, String> ABBREVIATIONS = Map.of(
            "LIGHT_FIGHTER", "CL",
            "HEAVY_FIGHTER", "CP",
            "DESTROYER", "DE",
            "CRUISER", "CR",
            "BATTLESHIP", "AC",
            "CAPITAL", "CA",
            "SUPPORT_SHIP", "AP");

    // Indicativos enemigos: letra + dos cifras (2600 combinaciones). La multiplicación por un primo que no divide a
    // 2600 es una biyección módulo 2600: dos grupos de la misma batalla no comparten indicativo.
    private static final int TAG_SPACE = 2600;
    private static final long TAG_MULTIPLIER = 7919;
    /**
     * Salto de ids por cada alias de un grupo reaparecido. Primo y lejos de 0 y de 2600 en sus primeros múltiplos
     * (397, 794… 2382): no choca con los grupos de la misma batalla, cuyos ids están cerca unos de otros.
     */
    private static final long ALIAS_STEP = 397;

    private GroupNames() {
    }

    public static String abbreviation(ShipClass c) {
        String abbr = ABBREVIATIONS.get(c.getCode());
        if (abbr != null) {
            return abbr;
        }
        String name = c.getName() != null ? c.getName() : c.getCode();
        return name.length() <= 2 ? name.toUpperCase() : name.substring(0, 2).toUpperCase();
    }

    /** Da nombre a un grupo nuevo con el siguiente número de su bando. */
    public static void assign(BattleStack s) {
        BattleSide side = s.getSide();
        side.setGroupCounter(side.getGroupCounter() + 1);
        s.setName(abbreviation(s.getShipClass()) + "-" + side.getGroupCounter());
    }

    /** Nombre de un grupo propio (los anteriores a los nombres usan su id). */
    public static String own(BattleStack s) {
        return s.getName() != null ? s.getName() : abbreviation(s.getShipClass()) + "-" + s.getId();
    }

    /** Indicativo de un grupo enemigo para un observador (el primero, sin haber reaparecido). */
    public static String enemy(long battleSeed, long observerSideId, long stackId) {
        return enemy(battleSeed, observerSideId, stackId, 0);
    }

    /**
     * Indicativo de un grupo enemigo para un observador, con su alias (BattleContact.alias: cuántas veces ha
     * reaparecido tras dejar un último contacto). Cada alias desplaza el indicativo ALIAS_STEP posiciones.
     */
    public static String enemy(long battleSeed, long observerSideId, long stackId, int alias) {
        long offset = Math.floorMod(battleSeed * 31 + observerSideId * 17, TAG_SPACE);
        long key = stackId + (long) alias * ALIAS_STEP;
        int x = (int) Math.floorMod(key * TAG_MULTIPLIER + offset, TAG_SPACE);
        char letter = (char) ('A' + x / 100);
        return String.format("%c%02d", letter, x % 100);
    }
}
