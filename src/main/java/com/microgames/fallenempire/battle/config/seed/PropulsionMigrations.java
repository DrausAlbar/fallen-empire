package com.microgames.fallenempire.battle.config.seed;

import java.util.List;
import java.util.Map;

import com.microgames.fallenempire.battle.config.ShipComponents;
import com.microgames.fallenempire.battle.entities.Equipment;
import com.microgames.fallenempire.battle.entities.EquipmentType;
import com.microgames.fallenempire.battle.entities.ShipClass;
import com.microgames.fallenempire.battle.entities.ShipClassEquipment;
import com.microgames.fallenempire.battle.repository.EquipmentRepository;
import com.microgames.fallenempire.battle.repository.ShipClassEquipmentRepository;
import com.microgames.fallenempire.battle.repository.ShipClassRepository;
import com.microgames.fallenempire.battle.repository.ShipClassWeaponRepository;

/**
 * Pasos ensure* de la propulsión (propulsores, postquemadores, maniobras de emergencia) y la sincronización de
 * cada clase con su equipamiento (ShipComponents).
 */
final class PropulsionMigrations {

    private PropulsionMigrations() {
    }

    /** Nombre del sensor de cada clase, como pieza de equipamiento. */
    /** Propulsores estándar: { código, nombre, empuje }. Velocidad = 100 × √(empuje total / firma). */
    static final String[][] THRUSTERS = {
            { "THRUSTER_LIGHT", "Propulsor ligero estándar", "9" },
            { "THRUSTER_MEDIUM", "Propulsor medio estándar", "7.5" },
            { "THRUSTER_HEAVY", "Propulsor pesado estándar", "17" } };

    /**
     * Postquemadores de los propulsores estándar: empuje ×2,25 (velocidad ×1,5, como la antigua vuelta rápida) y
     * térmica ×1,5. Se encienden al volver de una misión cumplida.
     */
    static final double AFTERBURNER_THRUST = 2.25;

    static final double AFTERBURNER_THERMAL = 1.5;

    /** Pone los postquemadores a los propulsores estándar que aún no los tienen (valores por defecto 1 y 1). */
    static void ensureAfterburners(EquipmentRepository equipment) {
        for (String[] t : THRUSTERS) {
            equipment.findByCode(t[0])
                    .filter(e -> e.getAfterburnerThrust() == 1.0 && e.getAfterburnerThermal() == 1.0)
                    .ifPresent(e -> {
                        e.setAfterburnerThrust(AFTERBURNER_THRUST);
                        e.setAfterburnerThermal(AFTERBURNER_THERMAL);
                        equipment.save(e);
                    });
        }
    }

    /** Propulsores que permiten las maniobras de emergencia: los ligeros y los medios (el pesado, no). */
    static final Map<String, Boolean> EMERGENCY_MANEUVERS = Map.of(
            "THRUSTER_LIGHT", true, "THRUSTER_MEDIUM", true, "THRUSTER_HEAVY", false);

    /** Fija las maniobras de emergencia en los propulsores estándar que aún no las tienen fijadas (null). */
    static void ensureEmergencyManeuvers(EquipmentRepository equipment) {
        EMERGENCY_MANEUVERS.forEach((code, allowed) -> equipment.findByCode(code)
                .filter(e -> e.getEmergencyManeuversSetting() == null)
                .ifPresent(e -> {
                    e.setEmergencyManeuvers(allowed);
                    equipment.save(e);
                }));
    }

    /** Propulsión de cada clase: propulsor y número de propulsores. */
    static final Map<String, Object[]> CLASS_PROPULSION = Map.of(
            "LIGHT_FIGHTER", new Object[] { "THRUSTER_LIGHT", 2 },
            "HEAVY_FIGHTER", new Object[] { "THRUSTER_LIGHT", 2 },
            "DESTROYER",     new Object[] { "THRUSTER_MEDIUM", 2 },
            "CRUISER",       new Object[] { "THRUSTER_MEDIUM", 2 },
            "SUPPORT_SHIP",  new Object[] { "THRUSTER_MEDIUM", 3 },
            "BATTLESHIP",    new Object[] { "THRUSTER_HEAVY", 1 },
            "CAPITAL",       new Object[] { "THRUSTER_HEAVY", 2 });

    /**
     * La velocidad sale de la propulsión: crea los propulsores estándar si faltan y monta en cada clase sin
     * propulsión la suya (CLASS_PROPULSION). Lo ya montado (también lo cambiado en la herramienta) no se toca.
     */
    static void ensurePropulsion(ShipClassRepository classes, EquipmentRepository equipment,
                                  ShipClassEquipmentRepository classEquipment) {
        for (String[] t : THRUSTERS) {
            if (equipment.findByCode(t[0]).isEmpty()) {
                Equipment e = new Equipment();
                e.setCode(t[0]);
                e.setName(t[1]);
                e.setType(EquipmentType.PROPULSION);
                e.setThrust(Double.parseDouble(t[2]));
                e.setDescription("Empuje " + t[2].replace('.', ',') + " por propulsor.");
                equipment.save(e);
            }
        }
        Map<Long, EquipmentType> typeById = new java.util.HashMap<>();
        equipment.findAll().forEach(e -> typeById.put(e.getId(), e.getType()));
        for (ShipClass c : classes.findAll()) {
            Object[] p = CLASS_PROPULSION.get(c.getCode());
            if (p == null) {
                continue;
            }
            // por id: la pieza montada es perezosa y aquí no hay sesión abierta
            boolean mounted = classEquipment.findByShipClassId(c.getId()).stream()
                    .anyMatch(m -> typeById.get(m.getEquipment().getId()) == EquipmentType.PROPULSION);
            if (mounted) {
                continue;
            }
            ShipClassEquipment m = new ShipClassEquipment();
            m.setShipClass(c);
            m.setEquipment(equipment.findByCode((String) p[0]).orElseThrow());
            m.setQuantity((Integer) p[1]);
            classEquipment.save(m);
        }
    }

    /** Vuelve a calcular en cada clase la velocidad y los sensores a partir de su equipamiento (ShipComponents). */
    static void syncShipComponents(ShipClassRepository classes, EquipmentRepository equipment,
                                    ShipClassEquipmentRepository classEquipment, ShipClassWeaponRepository loadouts) {
        Map<Long, Equipment> byId = new java.util.HashMap<>();
        equipment.findAll().forEach(e -> byId.put(e.getId(), e));
        for (ShipClass c : classes.findAll()) {
            List<ShipComponents.Mount> mounts = classEquipment.findByShipClassId(c.getId()).stream()
                    .map(m -> new ShipComponents.Mount(byId.get(m.getEquipment().getId()), m.getQuantity(), m.getSlot()))
                    .toList();
            if (mounts.isEmpty()) {
                continue;
            }
            double[] before = componentValues(c);
            String typesBefore = c.getTrackTypesCode();
            ShipComponents.apply(c, mounts);
            if (!java.util.Arrays.equals(before, componentValues(c))
                    || !java.util.Objects.equals(typesBefore, c.getTrackTypesCode())) {
                classes.save(c);
            }
        }
    }

    /** Los valores de la clase que fija ShipComponents.apply: si cambia alguno, se guarda. */
    static double[] componentValues(ShipClass c) {
        return new double[] { c.getSpeed(), c.getAfterburnerSpeed(), c.getAfterburnerThermal(), c.getFuelTankCost(),
                c.isEmergencyManeuvers() ? 1 : 0, c.getSensorAmplitude(), c.getSensorFrequency(),
                c.getSensorEmission(), c.getSensorPower(), c.getSensorElectronicSensitivity(),
                c.getSensorThermalSensitivity(), c.getThermalEmission(), c.getTrackChannels(), c.getTrackAcquisition(), c.getTrackRetention(),
                c.getTrackOpportunityBonus(), c.getValue() };
    }
}
