package com.microgames.fallenempire.admin;

import static com.microgames.fallenempire.battle.core.doc.DocText.num;
import static com.microgames.fallenempire.battle.core.doc.DocText.pct;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.microgames.fallenempire.battle.combat.CombatFormulas;
import com.microgames.fallenempire.battle.combat.IntelFormulas;
import com.microgames.fallenempire.battle.combat.SensorProfile;
import com.microgames.fallenempire.battle.combat.TrackingFormulas;
import com.microgames.fallenempire.battle.entities.Equipment;
import com.microgames.fallenempire.battle.entities.EquipmentType;
import com.microgames.fallenempire.battle.entities.SensorMode;
import com.microgames.fallenempire.battle.entities.SensorPower;
import com.microgames.fallenempire.battle.entities.ShipClass;
import com.microgames.fallenempire.battle.entities.ShipClassEquipment;
import com.microgames.fallenempire.battle.entities.TrackingChannel;
import com.microgames.fallenempire.battle.mechanics.sensors.SensorPowerFormula;
import com.microgames.fallenempire.battle.mechanics.signature.EmissionFormulas;
import com.microgames.fallenempire.battle.repository.EquipmentRepository;
import com.microgames.fallenempire.battle.repository.ShipClassEquipmentRepository;
import com.microgames.fallenempire.battle.repository.ShipClassRepository;

/**
 * Equipamiento del catálogo: ficha de cada pieza (sensores con su tabla de alcances, propulsores,
 * computadoras de tiro) y pestañas por tipo. Solo lee.
 */
final class EquipmentCatalog {

    private final ShipClassRepository classes;
    private final EquipmentRepository equipment;
    private final ShipClassEquipmentRepository classEquipment;

    EquipmentCatalog(ShipClassRepository classes, EquipmentRepository equipment, ShipClassEquipmentRepository classEquipment) {
        this.classes = classes;
        this.equipment = equipment;
        this.classEquipment = classEquipment;
    }

    public List<AdminView.EquipmentRow> equipment() {
        Map<Long, List<String>> mountedOn = new HashMap<>();
        for (ShipClassEquipment m : classEquipment.findAll()) {
            mountedOn.computeIfAbsent(m.getEquipment().getId(), k -> new ArrayList<>()).add(m.getShipClass().getName()
                    + (m.getEquipment().getType() == EquipmentType.PROPULSION
                            ? " ×" + m.getQuantity() + " → velocidad " + m.getShipClass().getSpeed()
                            : m.getSlot() != null ? " · arma " + m.getSlot() : ""));
        }
        List<ShipClass> targets = sortedClasses();
        List<AdminView.EquipmentRow> rows = new ArrayList<>();
        for (Equipment e : equipment.findAll().stream()
                .sorted(Comparator.comparing(Equipment::getType).thenComparing(Equipment::getId)).toList()) {
            List<AdminView.SensorCapRow> caps = new ArrayList<>();
            if (e.getType() == EquipmentType.SENSOR) {
                SensorProfile sensor = SensorProfile.of(e);
                for (ShipClass target : targets) {
                    // un grupo del número de naves de referencia de su tamaño
                    int ships = CombatFormulas.groupReference(target.getSize());
                    double factor = IntelFormulas.groupFactor(ships);
                    double sig = target.getSignature() * factor;
                    double thermal = EmissionFormulas.groupThermal(target.getThermalEmission(), 1.0, 1.0, ships);
                    double electronic = EmissionFormulas.groupElectronic(target.getSensorEmission(),
                            SensorMode.ACTIVE.emission(), SensorPowerFormula.effective(target, SensorMode.ACTIVE,
                                    SensorPower.NORMAL), 1.0, ships);
                    List<Integer> radar = new ArrayList<>();
                    List<Integer> heat = new ArrayList<>();
                    List<Integer> radio = new ArrayList<>();
                    for (int d : SENSOR_DISTANCES) {
                        radar.add((int) Math.round(sensorTarget(e, d, sig)));
                        heat.add((int) Math.round(sensor.soloHeard(d, thermal, SENSOR_TABLE_SHIPS, true)));
                        radio.add((int) Math.round(sensor.soloHeard(d, electronic, SENSOR_TABLE_SHIPS, false)));
                    }
                    caps.add(new AdminView.SensorCapRow(target.getName(), ships, (int) Math.round(sig), radar, heat,
                            radio));
                }
            }
            rows.add(new AdminView.EquipmentRow(e.getCode(), e.getName(), e.getType().name(), e.getType().getLabel(),
                    e.getDescription(), equipmentStats(e), mountedOn.getOrDefault(e.getId(), List.of()), caps));
        }
        return rows;
    }

    /** Distancias de referencia (unidades del eje) de la tabla de los sensores: misma zona … retaguardias. */
    public static final int[] SENSOR_DISTANCES = { 0, 400, 800, 1400, 2100 };
    /** Naves del grupo observador en la tabla de los sensores. */
    private static final int SENSOR_TABLE_SHIPS = 5;

    /** Objetivo de inteligencia de un grupo de 5 naves con ese sensor, solo, sin zona ni modificadores. */
    static double sensorTarget(Equipment e, double distance, double groupSignature) {
        return SensorProfile.of(e).soloTarget(distance, groupSignature, SENSOR_TABLE_SHIPS);
    }

    /** Pestañas del equipamiento: un tipo por pestaña, con su número de piezas (los tipos sin piezas, al final). */
    public List<AdminView.TypeTab> equipmentTabs(String selected) {
        Map<EquipmentType, Integer> counts = new java.util.EnumMap<>(EquipmentType.class);
        for (Equipment e : equipment.findAll()) {
            counts.merge(e.getType(), 1, Integer::sum);
        }
        List<AdminView.TypeTab> tabs = new ArrayList<>();
        for (EquipmentType t : EquipmentType.values()) {
            tabs.add(new AdminView.TypeTab(t.name(), t.getMountLabel(), counts.getOrDefault(t, 0), t.name().equals(selected)));
        }
        tabs.sort(Comparator.comparing((AdminView.TypeTab t) -> t.count() == 0));
        return tabs;
    }

    /** Valores de una pieza según su tipo. */
    private static List<AdminView.Stat> equipmentStats(Equipment e) {
        List<AdminView.Stat> stats = new ArrayList<>();
        switch (e.getType()) {
            case SENSOR -> {
                stats.add(new AdminView.Stat("Potencia", num(e.getSensorPower())));
                stats.add(new AdminView.Stat("Amplitud", num(e.getSensorAmplitude())));
                stats.add(new AdminView.Stat("Frecuencia", num(e.getSensorFrequency()) + " (eficiencia "
                        + num(IntelFormulas.ceiling(e.getSensorFrequency())) + ")"));
                stats.add(new AdminView.Stat("Emisión electrónica", num(e.getSensorEmission())));
                stats.add(new AdminView.Stat("Pasivo: sensibilidad electrónica", num(e.getSensorElectronicSensitivity())));
                stats.add(new AdminView.Stat("Pasivo: sensibilidad térmica", num(e.getSensorThermalSensitivity())));
            }
            case PROPULSION -> {
                stats.add(new AdminView.Stat("Empuje por propulsor", num(e.getThrust())));
                stats.add(new AdminView.Stat("Postquemadores: empuje", "×" + num(e.getAfterburnerThrust())));
                stats.add(new AdminView.Stat("Emisión térmica (1 propulsor)", num(EmissionFormulas.thermalFromThrust(e.getThrust()))));
                stats.add(new AdminView.Stat("Postquemadores: térmica", "×" + num(e.getAfterburnerThermal())));
                stats.add(new AdminView.Stat("Maniobras de emergencia", e.isEmergencyManeuvers() ? "Sí" : "No"));
            }
            case FIRE_CONTROL -> {
                stats.add(new AdminView.Stat("Pistas", e.getChannels() + " · "
                        + TrackingChannel.labels(e.getTrackTypes())));
                stats.add(new AdminView.Stat("Adquisición (subida por tick × " + num(TrackingFormulas.TRACK_RATE_SCALE) + ")", num(e.getAcquisition())));
                stats.add(new AdminView.Stat("Retención", pct(e.getRetention()) + " por tick · se suelta en "
                        + TrackingFormulas.ticksToDrop(e.getRetention()) + " ticks"));
                stats.add(new AdminView.Stat("Bonificación de oportunidad", "×" + num(e.getOpportunityBonus())
                        + (e.hasTrack(TrackingChannel.OPPORTUNITY) ? "" : " (sin pista de oportunidad)")));
            }
            default -> {
            }
        }
        stats.add(new AdminView.Stat("Valor", num(e.getValue())));
        return stats;
    }

    private List<ShipClass> sortedClasses() {
        return classes.findAll().stream().filter(c -> !c.isColoniesOnly())   // las del modo colonias no entran
                .sorted(Comparator.comparing(ShipClass::getId)).toList();
    }
}
