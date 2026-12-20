package com.microgames.fallenempire.battle.objective;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

/**
 * Reglas del objetivo de una batalla: si hay objetivo, en qué zona, cuántos ticks seguidos por delante hacen falta para
 * tomarla, la moral con la que empieza cada bando y la que pierde al cerrar cada ronda el que no la controla.
 * <p>
 * Va en tres sitios y se copia hacia abajo: el tipo de partida (GameType, los valores prediseñados), la partida (Game,
 * se copia del tipo al crearla; aquí irán las opciones que se elijan al crear) y la batalla (Battle, se copia de la
 * partida al crearla; es la que usa el motor). Las columnas tienen por defecto los valores de STANDARD, los de la
 * Partida normal, así que las filas anteriores a esto los toman al actualizar el esquema.
 */
@Embeddable
public class ObjectiveSettings {

    /** Partida normal: Tierra de nadie, una ronda para tomarla, moral 100 y 10 por ronda. */
    public static final boolean STANDARD_ENABLED = true;
    public static final int STANDARD_ZONE = ObjectiveRules.OBJECTIVE_ZONE;
    public static final int STANDARD_CAPTURE_TICKS = ObjectiveRules.CAPTURE_TICKS;
    public static final double STANDARD_START_MORALE = ObjectiveRules.START_MORALE;
    public static final double STANDARD_MORALE_LOSS = ObjectiveRules.MORALE_LOSS_PER_ROUND;

    @Column(name = "objective_enabled", nullable = false, columnDefinition = "BIT(1) NOT NULL DEFAULT 1")
    private boolean enabled = STANDARD_ENABLED;

    @Column(name = "objective_zone", nullable = false, columnDefinition = "INT NOT NULL DEFAULT 4")
    private int zone = STANDARD_ZONE;

    @Column(name = "objective_capture_ticks", nullable = false, columnDefinition = "INT NOT NULL DEFAULT 60")
    private int captureTicks = STANDARD_CAPTURE_TICKS;

    @Column(name = "objective_start_morale", nullable = false, columnDefinition = "DOUBLE NOT NULL DEFAULT 100")
    private double startMorale = STANDARD_START_MORALE;

    @Column(name = "objective_morale_loss", nullable = false, columnDefinition = "DOUBLE NOT NULL DEFAULT 10")
    private double moraleLossPerRound = STANDARD_MORALE_LOSS;

    public ObjectiveSettings() {
    }

    public ObjectiveSettings(boolean enabled, int zone, int captureTicks, double startMorale,
                             double moraleLossPerRound) {
        this.enabled = enabled;
        this.zone = zone;
        this.captureTicks = captureTicks;
        this.startMorale = startMorale;
        this.moraleLossPerRound = moraleLossPerRound;
    }

    /** Los de la Partida normal. */
    public static ObjectiveSettings standard() {
        return new ObjectiveSettings();
    }

    /** Sin objetivo: solo se gana destruyendo la flota (o al límite de rondas). */
    public static ObjectiveSettings none() {
        ObjectiveSettings s = new ObjectiveSettings();
        s.enabled = false;
        return s;
    }

    /** Copia (para pasarlos del tipo a la partida y de la partida a la batalla sin compartir el objeto). */
    public ObjectiveSettings copy() {
        return new ObjectiveSettings(enabled, zone, captureTicks, startMorale, moraleLossPerRound);
    }

    /** Las reglas en una frase, para el formulario de nueva partida; zoneName: el nombre de su zona. */
    public String describe(String zoneName) {
        if (!enabled) {
            return "Sin objetivo: se gana destruyendo la flota enemiga.";
        }
        return "Objetivo: controlar " + zoneName + " (tener en ella más firma de grupos parados durante "
                + captureTicks + " UT seguidas). Al cerrar cada ronda, el bando que no la controla pierde "
                + Math.round(moraleLossPerRound) + " de moral; empieza con " + Math.round(startMorale)
                + " y a 0 pierde la batalla. También se gana destruyendo la flota enemiga.";
    }

    public boolean isEnabled() { return enabled; }
    public int getZone() { return zone; }
    public int getCaptureTicks() { return captureTicks; }
    public double getStartMorale() { return startMorale; }
    public double getMoraleLossPerRound() { return moraleLossPerRound; }
}
