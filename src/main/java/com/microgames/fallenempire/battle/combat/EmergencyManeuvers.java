package com.microgames.fallenempire.battle.combat;

import com.microgames.fallenempire.battle.mechanics.propulsion.Afterburners;
import com.microgames.fallenempire.battle.entities.BattleStack;
import com.microgames.fallenempire.battle.entities.ShipClass;

/**
 * Maniobras de emergencia: el jugador las enciende en los grupos cuya propulsión las permite (propulsores ligeros y
 * medios, Equipment.emergencyManeuvers → ShipClass.emergencyManeuvers). Encendidas y con combustible, la
 * maniobrabilidad sube MANEUVERABILITY_FACTOR (más evasión) y gastan FUEL_PER_TICK % de combustible por tick; al
 * acabarse el combustible se apagan solas. Puro.
 */
public final class EmergencyManeuvers {

    /** Multiplicador de la maniobrabilidad con las maniobras de emergencia: +25 %. */
    public static final double MANEUVERABILITY_FACTOR = 1.25;
    /** % de combustible que gastan por tick. */
    public static final double FUEL_PER_TICK = 1;

    private EmergencyManeuvers() {
    }

    /** La propulsión de la clase permite las maniobras de emergencia. */
    public static boolean available(ShipClass c) {
        return c != null && c.isEmergencyManeuvers();
    }

    /**
     * Encendidas (por el jugador o por su situación: la retirada y la vuelta de un reconocimiento al que le disparan,
     * Afterburners.emergencyManeuversWanted), permitidas por su propulsión y con combustible.
     */
    public static boolean active(BattleStack s) {
        return Afterburners.emergencyManeuversWanted(s) && available(s.getShipClass()) && Fuel.hasFuel(s);
    }

    /** Maniobrabilidad del grupo: la de su clase, × MANEUVERABILITY_FACTOR con las maniobras de emergencia. */
    public static double maneuverability(BattleStack s) {
        double base = s.getShipClass().getManeuverability();
        return active(s) ? base * MANEUVERABILITY_FACTOR : base;
    }

    /** Combustible que gastan en este tick (0 si no están activas). */
    public static double fuelThisTick(BattleStack s) {
        return active(s) ? FUEL_PER_TICK : 0;
    }
}
