package com.microgames.fallenempire.battle.entities;

import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumSet;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Papel de una fila de rastreo (BattleAcquisition). Los tipos de pista del pool del grupo (ranura 0) los da su
 * computadora de tiro (Equipment.trackTypes → ShipClass.trackTypes); WEAPON es la fijación propia de un arma (su
 * ranura). TrackingFormulas tiene las reglas.
 */
public enum TrackingChannel {
    /** El blanco contra el que se dispara: estable, solo cambia cuando la prioritaria lo supera con margen. */
    PRINCIPAL("Principal"),
    /** El mejor blanco para el grupo, o el que elige el jugador: se rastrea en segundo plano para cambiar sin parar. */
    PRIORITY("Prioritaria"),
    /** Lo que aparece y se puede aprovechar: cerca y rápido de rastrear; se llena más deprisa. */
    OPPORTUNITY("Oportunidad"),
    /** El blanco objetivo de la misión del grupo (BattleStack.missionTargetId): solo sigue a ese; sin misión, libre. */
    OBJECTIVE("Objetivo"),
    /** Fijación propia de un arma (misiles y torpedos) sobre su blanco: se gasta al disparar. */
    WEAPON("Fijación del arma");

    private final String label;

    TrackingChannel(String label) {
        this.label = label;
    }

    public String getLabel() { return label; }

    /** Los tipos de pista del pool, en el orden en que se muestran. */
    public static final TrackingChannel[] POOL = { PRINCIPAL, PRIORITY, OPPORTUNITY, OBJECTIVE };

    /**
     * Computadoras guardadas antes de los tipos de pista (solo con su número): con n pistas, las n primeras de estas.
     */
    private static final TrackingChannel[] LEGACY_ORDER = { PRINCIPAL, PRIORITY, OPPORTUNITY };

    public boolean isPool() {
        return this != WEAPON;
    }

    /** Tipos de pista de una computadora guardada solo con su número de pistas (las primeras de LEGACY_ORDER). */
    public static List<TrackingChannel> legacy(int count) {
        List<TrackingChannel> list = new ArrayList<>();
        for (int i = 0; i < Math.min(Math.max(0, count), LEGACY_ORDER.length); i++) {
            list.add(LEGACY_ORDER[i]);
        }
        return list;
    }

    /** Tipos de pista del pool, sin repetir y en el orden de POOL (WEAPON no es del pool y se ignora). */
    public static List<TrackingChannel> ordered(Collection<TrackingChannel> types) {
        EnumSet<TrackingChannel> set = EnumSet.noneOf(TrackingChannel.class);
        types.stream().filter(t -> t != null && t.isPool()).forEach(set::add);
        List<TrackingChannel> list = new ArrayList<>();
        for (TrackingChannel ch : POOL) {
            if (set.contains(ch)) {
                list.add(ch);
            }
        }
        return list;
    }

    /** Lista guardada ("PRINCIPAL,PRIORITY,…") → tipos de pista; los códigos desconocidos se ignoran. */
    public static List<TrackingChannel> parse(String codes) {
        List<TrackingChannel> list = new ArrayList<>();
        if (codes == null || codes.isBlank()) {
            return list;
        }
        for (String code : codes.split(",")) {
            for (TrackingChannel ch : values()) {
                if (ch.name().equals(code.trim())) {
                    list.add(ch);
                }
            }
        }
        return ordered(list);
    }

    /** Tipos de pista → lista guardada ("PRINCIPAL,PRIORITY,…"), en el orden de POOL. */
    public static String format(Collection<TrackingChannel> types) {
        return ordered(types).stream().map(Enum::name).collect(Collectors.joining(","));
    }

    /** Nombres de los tipos para mostrar: "Principal · Prioritaria · Objetivo" (sin pistas: "—"). */
    public static String labels(Collection<TrackingChannel> types) {
        List<TrackingChannel> list = ordered(types);
        return list.isEmpty() ? "—" : list.stream().map(TrackingChannel::getLabel).collect(Collectors.joining(" · "));
    }
}
