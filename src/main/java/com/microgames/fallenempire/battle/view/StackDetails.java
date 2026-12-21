package com.microgames.fallenempire.battle.view;

import java.util.ArrayList;
import java.util.List;

import com.microgames.fallenempire.battle.mechanics.missiles.Countermeasures;
import com.microgames.fallenempire.battle.mechanics.propulsion.EmergencyManeuvers;
import com.microgames.fallenempire.battle.combat.SensorProfile;
import com.microgames.fallenempire.battle.dto.Details;
import com.microgames.fallenempire.battle.dto.SensorCap;
import com.microgames.fallenempire.battle.dto.SensorRange;
import com.microgames.fallenempire.battle.entities.BattleStack;
import com.microgames.fallenempire.battle.entities.SensorSweep;
import com.microgames.fallenempire.battle.entities.ShipClass;
import com.microgames.fallenempire.battle.entities.ShipClassWeapon;
import com.microgames.fallenempire.battle.mechanics.movement.Throttle;

/** Datos de la clase y del grupo para la ventana de órdenes: casco, escudo, sensores, combustible y demás. */
public final class StackDetails {

    private StackDetails() {
    }

    /** Casco y escudo en números, y las características de la clase para la ventana de órdenes. */
    public static Details details(BattleStack s, List<ShipClassWeapon> slots) {
        ShipClass c = s.getShipClass();
        long n = s.getShipCount();
        return new Details(
                Math.round(s.getHullPool()), n * c.getHull(),
                Math.round(s.getShieldPool()), n * c.getShield(), n * c.getShieldRegen(),
                c.getArmor(), ViewText.decimal(Math.round(c.getSpeed() * c.getManeuverability()) / 100.0), c.getSignature(), Throttle.travelSpeed(s),
                c.getSize() == null ? "—" : c.getSize().getLabel(), Facts.acquisitionLabel(c),
                (int) Math.round(100 * Countermeasures.baseChance(slots)), (int) Math.round(c.getShieldHardness()),
                (int) Math.round(SensorProfile.of(c).ceiling()), (int) Math.round(c.getSensorAmplitude()),
                ViewText.decimal(c.getSensorFrequency()) + " (escaneo " + Math.round(100 * SensorProfile.of(c).speed(SensorSweep.WIDE, 1.0)) + " % por UT)", (int) Math.round(c.getSensorEmission()),
                sensorRanges(c, s.getShipCount()),
                (int) Math.floor(s.getFuel() + 1e-9), ViewText.decimal(c.getFuelTankCost() * n),
                EmergencyManeuvers.available(c), s.isEmergencyManeuvers());
    }

    /** Distancias de referencia de la tabla de los sensores (unidades del eje) y su nombre. */
    private static final int[] SENSOR_REFERENCE_DISTANCES = { 0, 800, 1400, 2100 };
    private static final String[] SENSOR_REFERENCE_LABELS = { "Misma zona", "Frente a frente", "Línea a línea",
            "Retaguardias" };
    /** Firmas de grupo de referencia: caza ligero, crucero y acorazado con sus naves de referencia. */
    private static final int[] SENSOR_REFERENCE_SIGNATURES = { 120, 4800, 14600 };

    /**
     * Objetivo de inteligencia que dan los sensores del grupo, él solo, a cada distancia de referencia contra un blanco
     * pequeño, mediano y grande de firma normal (sin zona, misiones ni modificadores).
     */
    private static List<SensorRange> sensorRanges(ShipClass c, int ships) {
        List<SensorRange> result = new ArrayList<>();
        SensorProfile sensor = SensorProfile.of(c);
        for (int i = 0; i < SENSOR_REFERENCE_DISTANCES.length; i++) {
            List<SensorCap> caps = new ArrayList<>();
            for (int sig : SENSOR_REFERENCE_SIGNATURES) {
                double target = sensor.soloTarget(SENSOR_REFERENCE_DISTANCES[i], sig, ships);
                caps.add(new SensorCap((int) Math.round(target), Gauges.knowledge(target).kind()));
            }
            result.add(new SensorRange(SENSOR_REFERENCE_LABELS[i], caps));
        }
        return result;
    }
}
