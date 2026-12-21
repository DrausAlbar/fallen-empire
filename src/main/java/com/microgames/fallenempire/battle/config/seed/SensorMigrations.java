package com.microgames.fallenempire.battle.config.seed;

import java.util.List;
import java.util.Map;

import com.microgames.fallenempire.battle.entities.Equipment;
import com.microgames.fallenempire.battle.entities.EquipmentType;
import com.microgames.fallenempire.battle.entities.ShipClass;
import com.microgames.fallenempire.battle.entities.ShipClassEquipment;
import com.microgames.fallenempire.battle.repository.EquipmentRepository;
import com.microgames.fallenempire.battle.repository.ShipClassEquipmentRepository;
import com.microgames.fallenempire.battle.repository.ShipClassRepository;

/**
 * Pasos ensure* de los sensores: genéricos por clase, radar, pasivos, potencia e inteligencia.
 */
final class SensorMigrations {

    private SensorMigrations() {
    }

    /** Un sensor genérico: los campos de GENERIC_SENSORS, en su orden. */
    record GenericSensor(String code, String name, double amplitude, double frequency, double emission,
                         String description, double power, double electronicSensitivity, double thermalSensitivity) {
    }

    /**
     * Los 4 sensores genéricos (PROVISIONAL, docs/diseno-sensores.md): código, nombre, cono del radar (firma de grupo
     * que necesita a distancia 0), frecuencia (techo de detalle: IntelFormulas.ceiling), emisión electrónica por nave,
     * descripción, potencia (100 = referencia; IntelFormulas.powerFactor) y sensibilidades del pasivo (electrónica y
     * térmica: emisión mínima que oye a distancia 0).
     */
    static final List<GenericSensor> GENERIC_SENSORS = List.of(
            new GenericSensor("SENSOR_RECON", "Sensores de reconocimiento", 600.0, 5.0, 60.0,
                    "Para explorar: oído fino y radar estrecho que ve naves pequeñas y llega a Escaneando; lento al "
                    + "barrer y discreto.", 110.0, 120.0, 900.0),
            new GenericSensor("SENSOR_SURVEILLANCE", "Sensores de vigilancia", 1000.0, 6.0, 100.0,
                    "Vigilan su entorno: identifican con detalle (Evaluando), pero de cerca.", 90.0, 240.0, 1800.0),
            new GenericSensor("SENSOR_COMBAT", "Sensores de combate", 3000.0, 3.0, 150.0,
                    "De línea: cono ancho que ve lo grande de lejos y barre rápido, pero con poco detalle (Analizando) "
                    + "y delata mucho.", 100.0, 450.0, 3600.0),
            new GenericSensor("SENSOR_BOMBARD", "Sensores de bombardeo", 2000.0, 4.0, 50.0,
                    "Para atacar naves grandes: afinados para lo grande, con detalle medio; discretos.", 80.0, 360.0,
                    3000.0));

    /**
     * Sensibilidad térmica anterior a la calibración (21-12-2026), por sensor: el doble de la de entonces (menos oído)
     * para que el radar pese más que el pasivo térmico. Solo cambia la que sigue con el valor anterior.
     */
    static final Map<String, Double> PRE_CALIBRATION_THERMAL = Map.of(
            "SENSOR_RECON", 450.0, "SENSOR_SURVEILLANCE", 900.0, "SENSOR_COMBAT", 1800.0, "SENSOR_BOMBARD", 1500.0);

    /** Emisión anterior al canal pasivo (% de firma, 0.0.3e), por sensor: si sigue, pasa a la de GENERIC_SENSORS. */
    static final Map<String, Double> PRE_PASSIVE_EMISSION = Map.of(
            "SENSOR_RECON", 15.0, "SENSOR_SURVEILLANCE", 10.0, "SENSOR_COMBAT", 10.0, "SENSOR_BOMBARD", 5.0);

    /**
     * Canal pasivo: sensibilidades en los sensores que aún no tienen (0, columnas recién creadas) y la emisión pasa de %
     * de firma a emisión electrónica por nave donde sigue con el valor anterior.
     */
    static void ensurePassiveSensors(EquipmentRepository equipment) {
        for (GenericSensor g : GENERIC_SENSORS) {
            equipment.findByCode(g.code()).ifPresent(e -> {
                boolean changed = false;
                if (e.getSensorElectronicSensitivity() == 0 && e.getSensorThermalSensitivity() == 0) {
                    e.setSensorElectronicSensitivity(g.electronicSensitivity());
                    e.setSensorThermalSensitivity(g.thermalSensitivity());
                    changed = true;
                }
                Double oldThermal = PRE_CALIBRATION_THERMAL.get(e.getCode());
                if (oldThermal != null && e.getSensorThermalSensitivity() == oldThermal) {
                    e.setSensorThermalSensitivity(g.thermalSensitivity());
                    changed = true;
                }
                Double old = PRE_PASSIVE_EMISSION.get(e.getCode());
                if (old != null && e.getSensorEmission() == old) {
                    e.setSensorEmission(g.emission());
                    e.setDescription(g.description());
                    changed = true;
                }
                if (changed) {
                    equipment.save(e);
                }
            });
        }
    }

    /** Valores de un sensor antes del cono del radar: código, amplitud, frecuencia y potencia. */
    record PreConeSensor(String code, double amplitude, double frequency, double power) {
    }

    /**
     * Valores de radar anteriores al cono (0.0.3e): código, amplitud, frecuencia y potencia. Los sensores que siguen
     * con ellos pasan a los de GENERIC_SENSORS (ensureRadarSensors).
     */
    static final List<PreConeSensor> PRE_CONE_SENSORS = List.of(
            new PreConeSensor("SENSOR_RECON", 120.0, 6.0, 120.0),
            new PreConeSensor("SENSOR_SURVEILLANCE", 600.0, 5.0, 90.0),
            new PreConeSensor("SENSOR_COMBAT", 4800.0, 3.0, 100.0),
            new PreConeSensor("SENSOR_BOMBARD", 4800.0, 5.0, 80.0));

    /** El radar pasa a cono y frecuencia como techo: solo en los sensores que siguen con los valores anteriores. */
    static void ensureRadarSensors(EquipmentRepository equipment) {
        for (PreConeSensor old : PRE_CONE_SENSORS) {
            equipment.findByCode(old.code()).ifPresent(e -> {
                if (e.getSensorAmplitude() != old.amplitude() || e.getSensorFrequency() != old.frequency()
                        || e.getSensorPower() != old.power()) {
                    return;
                }
                GENERIC_SENSORS.stream().filter(g -> g.code().equals(old.code())).findFirst().ifPresent(g -> {
                    setSensorValues(e, g);
                    equipment.save(e);
                });
            });
        }
    }

    /**
     * Valores de inteligencia de los sensores genéricos (foco, amplitud, frecuencia y emisión): solo en los que aún no
     * tienen ninguno (recién pasados del modelo de potencia, frecuencia y onda), así no pisa lo editado en la
     * herramienta.
     */
    static void ensureIntelSensors(EquipmentRepository equipment) {
        for (GenericSensor g : GENERIC_SENSORS) {
            equipment.findByCode(g.code()).ifPresent(e -> {
                if (e.getSensorAmplitude() != 0 || e.getSensorFrequency() != 0
                        || e.getSensorEmission() != 0) {
                    return;
                }
                setSensorValues(e, g);
                equipment.save(e);
            });
        }
    }

    static void setSensorValues(Equipment e, GenericSensor g) {
        e.setSensorAmplitude(g.amplitude());
        e.setSensorFrequency(g.frequency());
        e.setSensorEmission(g.emission());
        e.setDescription(g.description());
        e.setSensorPower(g.power());
        e.setSensorElectronicSensitivity(g.electronicSensitivity());
        e.setSensorThermalSensitivity(g.thermalSensitivity());
    }

    /**
     * Potencia de los sensores genéricos: solo en los que aún no tienen (0, columna recién creada), así no pisa lo
     * editado en la herramienta.
     */
    static void ensureSensorPower(EquipmentRepository equipment) {
        for (GenericSensor g : GENERIC_SENSORS) {
            equipment.findByCode(g.code()).ifPresent(e -> {
                if (e.getSensorPower() != 0) {
                    return;
                }
                e.setSensorPower(g.power());
                equipment.save(e);
            });
        }
    }

    /** Sensor genérico de cada clase; las clases nuevas llevan los de combate. */
    static String genericSensor(String classCode) {
        return switch (classCode) {
            case "LIGHT_FIGHTER" -> "SENSOR_RECON";
            case "HEAVY_FIGHTER" -> "SENSOR_BOMBARD";
            case "DESTROYER", "SUPPORT_SHIP" -> "SENSOR_SURVEILLANCE";
            default -> "SENSOR_COMBAT";
        };
    }

    /**
     * Cuatro sensores genéricos en vez de uno por clase: los crea si faltan, monta el de su clase en lugar de los
     * antiguos (SENSOR_<clase>) y borra estos. No toca las clases que ya llevan uno de los genéricos.
     */
    static void ensureGenericSensors(ShipClassRepository classes, EquipmentRepository equipment,
                                      ShipClassEquipmentRepository classEquipment) {
        java.util.Set<String> generic = new java.util.HashSet<>();
        for (GenericSensor g : GENERIC_SENSORS) {
            String code = g.code();
            generic.add(code);
            if (equipment.findByCode(code).isEmpty()) {
                Equipment n = new Equipment();
                n.setCode(code);
                n.setName(g.name());
                n.setType(EquipmentType.SENSOR);
                setSensorValues(n, g);
                equipment.save(n);
            }
        }
        mountMissingSensors(classes, equipment, classEquipment);
        List<Equipment> old = equipment.findAll().stream()
                .filter(e -> e.getType() == EquipmentType.SENSOR && !generic.contains(e.getCode())
                        && e.getCode().startsWith("SENSOR_"))
                .toList();
        if (old.isEmpty()) {
            return;
        }
        java.util.Set<Long> oldIds = new java.util.HashSet<>();
        old.forEach(e -> oldIds.add(e.getId()));
        // por id: las relaciones del montaje son perezosas y aquí no hay sesión abierta
        Map<Long, String> classCodes = new java.util.HashMap<>();
        classes.findAll().forEach(c -> classCodes.put(c.getId(), c.getCode()));
        for (ShipClassEquipment m : classEquipment.findAll()) {
            if (oldIds.contains(m.getEquipment().getId())) {
                equipment.findByCode(genericSensor(classCodes.getOrDefault(m.getShipClass().getId(), ""))).ifPresent(g -> {
                    m.setEquipment(g);
                    classEquipment.save(m);
                });
            }
        }
        equipment.deleteAll(old);
    }

    /** Monta el sensor genérico de su clase en las clases que no llevan ninguno (base de datos nueva). */
    static void mountMissingSensors(ShipClassRepository classes, EquipmentRepository equipment,
                                     ShipClassEquipmentRepository classEquipment) {
        Map<Long, EquipmentType> typeById = new java.util.HashMap<>();
        equipment.findAll().forEach(e -> typeById.put(e.getId(), e.getType()));
        for (ShipClass c : classes.findAll()) {
            // por id: la pieza montada es perezosa y aquí no hay sesión abierta
            boolean mounted = classEquipment.findByShipClassId(c.getId()).stream()
                    .anyMatch(m -> typeById.get(m.getEquipment().getId()) == EquipmentType.SENSOR);
            if (mounted) {
                continue;
            }
            equipment.findByCode(genericSensor(c.getCode())).ifPresent(e -> {
                ShipClassEquipment m = new ShipClassEquipment();
                m.setShipClass(c);
                m.setEquipment(e);
                classEquipment.save(m);
            });
        }
    }
}
