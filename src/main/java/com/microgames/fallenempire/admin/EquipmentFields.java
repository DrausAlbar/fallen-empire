package com.microgames.fallenempire.admin;

import static com.microgames.fallenempire.admin.EditFields.dec;
import static com.microgames.fallenempire.admin.EditFields.bool;

import java.util.ArrayList;
import java.util.List;

import com.microgames.fallenempire.admin.EditFields.Spec;
import com.microgames.fallenempire.battle.entities.Equipment;
import com.microgames.fallenempire.battle.entities.EquipmentType;
import com.microgames.fallenempire.battle.entities.TrackingChannel;

/**
 * Campos editables de una pieza de equipamiento: los comunes y los de cada tipo (propulsión, sensores,
 * computadora de tiro).
 */
final class EquipmentFields {

    private EquipmentFields() {
    }

    private static final List<Spec<Equipment>> EQUIPMENT_COMMON = List.of(
            dec("General", "value", "Valor", "coste futuro, para el equilibrio", 0, 1_000_000,
                    Equipment::getValue, Equipment::setValue));

    private static final List<Spec<Equipment>> PROPULSION_FIELDS = List.of(
            dec("Propulsión", "thrust", "Empuje", "por propulsor; velocidad = 100 × √(empuje total / firma) y emisión"
                    + " térmica por nave = 100 × (empuje total / 300)^1,5",
                    0, 100_000, Equipment::getThrust, Equipment::setThrust),
            dec("Propulsión", "afterburnerThrust", "Postquemadores: empuje ×",
                    "multiplicador del empuje con los postquemadores encendidos (1 = sin postquemadores)",
                    1, 10, Equipment::getAfterburnerThrust, Equipment::setAfterburnerThrust),
            dec("Propulsión", "afterburnerThermal", "Postquemadores: térmica ×",
                    "multiplicador de la emisión térmica con los postquemadores encendidos (en vez de la marcha)", 0.1, 10,
                    Equipment::getAfterburnerThermal, Equipment::setAfterburnerThermal),
            bool("Propulsión", "emergencyManeuvers", "Maniobras de emergencia",
                    "el jugador puede encenderlas: maniobrabilidad ×1,25 a cambio de 1 % de combustible por tick",
                    Equipment::isEmergencyManeuvers, Equipment::setEmergencyManeuvers));

    private static final List<Spec<Equipment>> SENSOR_FIELDS = List.of(
            dec("Sensores", "sensorAmplitude", "Amplitud", "firma de grupo que el radar necesita a distancia 0 para la señal ×1;"
                    + " ancho (alto) barre más rápido pero solo ve lo grande (10 cazas ligeros 574, 5 cruceros 14340)",
                    0, 100_000, Equipment::getSensorAmplitude, Equipment::setSensorAmplitude),
            dec("Sensores", "sensorFrequency", "Frecuencia", "techo de detalle (35 + 10 × frecuencia: 3 → Analizando, 5 →"
                    + " Escaneando, 6 → Evaluando) y alcance (más frecuencia, de más cerca)", 0, 10,
                    Equipment::getSensorFrequency, Equipment::setSensorFrequency),
            dec("Sensores", "sensorEmission", "Emisión electrónica", "lo que emite el radar de cada nave en Activo"
                    + " (× la potencia; 0 en Pasivo): la oye el sensor pasivo enemigo", 0, 10_000,
                    Equipment::getSensorEmission, Equipment::setSensorEmission),
            dec("Sensores", "sensorPower", "Potencia", "alcance del radar (100 = referencia): firma necesaria ÷ p y"
                    + " emisión × p, con p = potencia / 100 × el ajuste del jugador (Baja ×0,5, Media, Alta ×1,25;"
                    + " solo en Activo)", 1, 1000,
                    Equipment::getSensorPower, Equipment::setSensorPower),
            dec("Sensores", "sensorElectronicSensitivity", "Pasivo: sensibilidad electrónica", "emisión electrónica"
                    + " que el sensor pasivo oye a distancia 0 para la señal ×1 (menos, mejor oído; 0 = no oye);"
                    + " llega hasta Posicionando", 0, 100_000, Equipment::getSensorElectronicSensitivity,
                    Equipment::setSensorElectronicSensitivity),
            dec("Sensores", "sensorThermalSensitivity", "Pasivo: sensibilidad térmica", "emisión térmica que el"
                    + " sensor pasivo oye a distancia 0 para la señal ×1 (menos, mejor oído; 0 = no oye); llega hasta"
                    + " Analizando", 0, 100_000, Equipment::getSensorThermalSensitivity,
                    Equipment::setSensorThermalSensitivity));

    /** Una casilla por tipo de pista: las pistas de la computadora son las marcadas (sin límite de número). */
    private static List<Spec<Equipment>> trackTypeFields() {
        List<Spec<Equipment>> list = new ArrayList<>();
        for (TrackingChannel ch : TrackingChannel.POOL) {
            list.add(bool("Computadora de tiro", "track" + ch.name(), "Pista " + ch.getLabel(), trackHint(ch),
                    e -> e.hasTrack(ch), (e, on) -> e.setTrack(ch, on)));
        }
        return list;
    }

    private static String trackHint(TrackingChannel ch) {
        return switch (ch) {
            case PRINCIPAL -> "el blanco al que se dispara: estable";
            case PRIORITY -> "el que elige el jugador o el que más vale; releva a la principal";
            case OPPORTUNITY -> "lo cercano y rápido de rastrear; sube × la bonificación de oportunidad";
            case OBJECTIVE -> "solo el blanco objetivo de la misión del grupo";
            default -> "";
        };
    }

    private static final List<Spec<Equipment>> FIRE_CONTROL_FIELDS = java.util.stream.Stream.concat(
            trackTypeFields().stream(), java.util.stream.Stream.of(
            dec("Computadora de tiro", "acquisition", "Adquisición", "lo que sube cada pista por tick (× "
                    + com.microgames.fallenempire.battle.combat.TrackingFormulas.TRACK_RATE_SCALE
                    + " × facilidad de fijación × inteligencia)", 0, 10, Equipment::getAcquisition, Equipment::setAcquisition),
            dec("Computadora de tiro", "retention", "Retención", "parte de la barra que conserva por tick una pista cuyo"
                    + " blanco ya no se puede seguir (0-1)", 0, 1, Equipment::getRetention, Equipment::setRetention),
            dec("Computadora de tiro", "opportunityBonus", "Bonificación de oportunidad", "multiplica la subida de la"
                    + " pista de oportunidad (solo si la tiene)", 0, 10, Equipment::getOpportunityBonus,
                    Equipment::setOpportunityBonus))).toList();


    /** Campos de una pieza: los comunes y los de su tipo. */
    static List<Spec<Equipment>> of(EquipmentType type) {
        List<Spec<Equipment>> fields = new ArrayList<>(EQUIPMENT_COMMON);
        if (type == EquipmentType.PROPULSION) {
            fields.addAll(PROPULSION_FIELDS);
        } else if (type == EquipmentType.SENSOR) {
            fields.addAll(SENSOR_FIELDS);
        } else if (type == EquipmentType.FIRE_CONTROL) {
            fields.addAll(FIRE_CONTROL_FIELDS);
        }
        return fields;
    }
}
