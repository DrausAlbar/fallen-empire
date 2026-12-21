package com.microgames.fallenempire.battle.config;

import java.util.List;

import com.microgames.fallenempire.battle.combat.CombatFormulas;
import com.microgames.fallenempire.battle.mechanics.signature.EmissionFormulas;
import com.microgames.fallenempire.battle.mechanics.propulsion.Fuel;
import com.microgames.fallenempire.battle.combat.TrackingFormulas;
import com.microgames.fallenempire.battle.entities.Equipment;
import com.microgames.fallenempire.battle.entities.EquipmentType;
import com.microgames.fallenempire.battle.entities.ShipClass;

/**
 * Valores de la clase que salen de su equipamiento montado: la velocidad y el coste del depósito de combustible, de la
 * propulsión (empuje total contra la firma, CombatFormulas.speedFromThrust; Fuel.tankCost); el foco, la amplitud, la frecuencia y la emisión de los sensores, de su sensor;
 * y las pistas y la adquisición del rastreo, de su computadora de tiro (una por grupo). Se guardan en la clase, que es lo
 * que lee el combate; hay que volver a aplicarlo al cambiar la firma o el equipamiento (seeder y
 * herramienta de administración). Puro: sin repositorios.
 */
public final class ShipComponents {

    /** Una pieza montada, cuántas lleva la nave y su ranura (las antiguas computadoras de tiro por arma). */
    public record Mount(Equipment equipment, int quantity, Integer slot) {
        public Mount(Equipment equipment, int quantity) {
            this(equipment, quantity, null);
        }
    }

    private ShipComponents() {
    }

    /** Empuje total de la propulsión montada. */
    public static double thrust(List<Mount> mounts) {
        return mounts.stream().filter(m -> m.equipment().getType() == EquipmentType.PROPULSION)
                .mapToDouble(m -> m.equipment().getThrust() * m.quantity()).sum();
    }

    /** Empuje total de la propulsión montada con los postquemadores encendidos. */
    public static double afterburnerThrust(List<Mount> mounts) {
        return mounts.stream().filter(m -> m.equipment().getType() == EquipmentType.PROPULSION)
                .mapToDouble(m -> m.equipment().getThrust() * m.equipment().getAfterburnerThrust() * m.quantity()).sum();
    }

    /** Algún propulsor montado permite las maniobras de emergencia (los ligeros y medios). */
    public static boolean emergencyManeuvers(List<Mount> mounts) {
        return mounts.stream().anyMatch(m -> m.equipment().getType() == EquipmentType.PROPULSION
                && m.equipment().isEmergencyManeuvers());
    }

    /** Multiplicador de la térmica con los postquemadores: la media de la propulsión montada, ponderada por su empuje. */
    public static double afterburnerThermal(List<Mount> mounts) {
        double thrust = thrust(mounts);
        if (thrust <= 0) {
            return 1.0;
        }
        return mounts.stream().filter(m -> m.equipment().getType() == EquipmentType.PROPULSION)
                .mapToDouble(m -> m.equipment().getAfterburnerThermal() * m.equipment().getThrust() * m.quantity())
                .sum() / thrust;
    }

    /**
     * Fija en la clase la velocidad y los sensores según lo montado, y su valor (ShipValue: firma, velocidad y
     * maniobrabilidad). Sin propulsión, la velocidad no cambia (clases aún sin equipar); sin sensor, la clase queda sin
     * sensores.
     */
    public static void apply(ShipClass c, List<Mount> mounts) {
        boolean propelled = mounts.stream().anyMatch(m -> m.equipment().getType() == EquipmentType.PROPULSION);
        if (propelled) {
            c.setSpeed(CombatFormulas.speedFromThrust(thrust(mounts), c.getSignature()));
            c.setAfterburnerSpeed(CombatFormulas.speedFromThrust(afterburnerThrust(mounts), c.getSignature()));
            c.setAfterburnerThermal(afterburnerThermal(mounts));
            c.setThermalEmission(EmissionFormulas.thermalFromThrust(thrust(mounts)));
            c.setFuelTankCost(Fuel.tankCost(thrust(mounts)));
            c.setEmergencyManeuvers(emergencyManeuvers(mounts));
        }
        Equipment sensor = mounts.stream().map(Mount::equipment)
                .filter(e -> e.getType() == EquipmentType.SENSOR).findFirst().orElse(null);
        c.setSensorAmplitude(sensor == null ? 0 : sensor.getSensorAmplitude());
        c.setSensorFrequency(sensor == null ? 0 : sensor.getSensorFrequency());
        c.setSensorEmission(sensor == null ? 0 : sensor.getSensorEmission());
        c.setSensorPower(sensor == null ? 0 : sensor.getSensorPower());
        c.setSensorElectronicSensitivity(sensor == null ? 0 : sensor.getSensorElectronicSensitivity());
        c.setSensorThermalSensitivity(sensor == null ? 0 : sensor.getSensorThermalSensitivity());
        Equipment computer = fireControl(mounts);
        c.setTrackTypes(computer == null ? java.util.List.of() : computer.getTrackTypes());   // y su número
        c.setTrackAcquisition(computer == null ? 0 : computer.getAcquisition());
        c.setTrackRetention(computer == null ? TrackingFormulas.DEFAULT_RETENTION : computer.getRetention());
        c.setTrackOpportunityBonus(computer == null ? TrackingFormulas.DEFAULT_OPPORTUNITY_BONUS
                : computer.getOpportunityBonus());
        c.setValue(ShipValue.of(c));
    }

    /** La computadora de tiro del grupo: la montada sin ranura o, si no hay, la primera. null si no lleva ninguna. */
    public static Equipment fireControl(List<Mount> mounts) {
        return mounts.stream().filter(m -> m.equipment().getType() == EquipmentType.FIRE_CONTROL)
                .sorted(java.util.Comparator.comparing((Mount m) -> m.slot() != null))
                .map(Mount::equipment).findFirst().orElse(null);
    }
}
