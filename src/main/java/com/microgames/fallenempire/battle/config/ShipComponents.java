package com.microgames.fallenempire.battle.config;

import java.util.List;

import com.microgames.fallenempire.battle.combat.CombatFormulas;
import com.microgames.fallenempire.battle.entities.Equipment;
import com.microgames.fallenempire.battle.entities.EquipmentType;
import com.microgames.fallenempire.battle.entities.ShipClass;
import com.microgames.fallenempire.battle.entities.ShipClassWeapon;

/**
 * Valores de la clase que salen de su equipamiento montado: la velocidad, de la propulsión (empuje total contra la
 * firma, CombatFormulas.speedFromThrust), y la potencia, el alcance y el tipo de onda de los sensores, de su sensor. Se guardan en la clase (los canales y la
 * adquisición de cada computadora de tiro, en su ranura de armas: applyFireControl),
 * que es lo que lee el combate; hay que volver a aplicarlo al cambiar la firma o el equipamiento (seeder y
 * herramienta de administración). Puro: sin repositorios.
 */
public final class ShipComponents {

    /** Una pieza montada, cuántas lleva la nave y, en las computadoras de tiro, la ranura del arma a la que sirve. */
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

    /** Multiplicador de la firma con los postquemadores: la media de la propulsión montada, ponderada por su empuje. */
    public static double afterburnerSignature(List<Mount> mounts) {
        double thrust = thrust(mounts);
        if (thrust <= 0) {
            return 1.0;
        }
        return mounts.stream().filter(m -> m.equipment().getType() == EquipmentType.PROPULSION)
                .mapToDouble(m -> m.equipment().getAfterburnerSignature() * m.equipment().getThrust() * m.quantity())
                .sum() / thrust;
    }

    /**
     * Fija en la clase la velocidad y los sensores según lo montado. Sin propulsión, la velocidad no cambia (clases
     * aún sin equipar); sin sensor, la clase queda sin sensores.
     */
    public static void apply(ShipClass c, List<Mount> mounts) {
        boolean propelled = mounts.stream().anyMatch(m -> m.equipment().getType() == EquipmentType.PROPULSION);
        if (propelled) {
            c.setSpeed(CombatFormulas.speedFromThrust(thrust(mounts), c.getSignature()));
            c.setAfterburnerSpeed(CombatFormulas.speedFromThrust(afterburnerThrust(mounts), c.getSignature()));
            c.setAfterburnerSignature(afterburnerSignature(mounts));
        }
        Equipment sensor = mounts.stream().map(Mount::equipment)
                .filter(e -> e.getType() == EquipmentType.SENSOR).findFirst().orElse(null);
        c.setSensors(sensor == null ? 0 : (int) Math.round(sensor.getPower()));
        c.setSensorType(sensor == null ? null : sensor.getSensorType());
        c.setWaveType(sensor == null ? null : sensor.getWaveType());
    }

    /**
     * Copia a cada ranura de armas los canales y la adquisición de su computadora de tiro (la montada con esa ranura).
     * Sin computadora, la ranura no cambia. Devuelve las ranuras que han cambiado.
     */
    public static List<ShipClassWeapon> applyFireControl(List<ShipClassWeapon> slots, List<Mount> mounts) {
        List<ShipClassWeapon> changed = new java.util.ArrayList<>();
        for (ShipClassWeapon s : slots) {
            Equipment computer = mounts.stream()
                    .filter(m -> m.equipment().getType() == EquipmentType.FIRE_CONTROL && m.slot() != null
                            && m.slot() == s.getSlot())
                    .map(Mount::equipment).findFirst().orElse(null);
            if (computer == null) {
                continue;
            }
            if (s.getAcquisition() != computer.getAcquisition() || s.getChannels() != computer.getChannels()) {
                s.setAcquisition(computer.getAcquisition());
                s.setChannels(computer.getChannels());
                changed.add(s);
            }
        }
        return changed;
    }
}
