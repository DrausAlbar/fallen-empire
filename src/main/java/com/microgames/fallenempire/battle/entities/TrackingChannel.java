package com.microgames.fallenempire.battle.entities;

/**
 * Papel de una fila de rastreo (BattleAcquisition). Las tres primeras son las pistas del pool del grupo (ranura 0),
 * en el orden en que se usan cuando la computadora tiene menos; WEAPON es la fijación propia de un arma (su ranura).
 * TrackingFormulas tiene las reglas.
 */
public enum TrackingChannel {
    /** El blanco contra el que se dispara: estable, solo cambia cuando la prioritaria lo supera con margen. */
    PRINCIPAL("Principal"),
    /** El mejor blanco para el grupo, o el que elige el jugador: se rastrea en segundo plano para cambiar sin parar. */
    PRIORITY("Prioritaria"),
    /** Lo que aparece y se puede aprovechar: cerca y rápido de rastrear; se llena más deprisa. */
    OPPORTUNITY("Oportunidad"),
    /** Fijación propia de un arma (misiles y torpedos) sobre su blanco: se gasta al disparar. */
    WEAPON("Fijación del arma");

    private final String label;

    TrackingChannel(String label) {
        this.label = label;
    }

    public String getLabel() { return label; }

    /** Las pistas del pool, en orden. */
    public static final TrackingChannel[] POOL = { PRINCIPAL, PRIORITY, OPPORTUNITY };

    public boolean isPool() {
        return this != WEAPON;
    }
}
