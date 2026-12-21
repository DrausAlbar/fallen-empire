package com.microgames.fallenempire.battle.dto;

import java.util.List;

/**
 * Sensores en la tarjeta grande: nombre del sensor montado, modo elegido (código de SensorMode) y las lecturas de
 * cada modo con la potencia elegida (en el orden de los botones); potencia elegida (código de SensorPower) y las
 * lecturas de cada potencia en Activo (sus botones solo se pulsan en Activo); barrido elegido (código de
 * SensorSweep) y lo que da cada uno; y los valores que no cambian: techo de su frecuencia (y el nivel al que
 * llega), potencia del sensor (100 = referencia), emisión térmica del grupo (sus motores) y las dos
 * sensibilidades del sensor pasivo (emisión que oye a distancia 0; menos, mejor oído). contacts: los enemigos que detecta, de más a menos inteligencia.
 */
public record SensorPanel(String name, String mode, List<SensorReading> modes, String power,
                          List<SensorReading> powers, String sweep, List<SweepOption> sweeps, int ceiling,
                          String ceilingLevel, int sensorPower, int thermal, int electronicSensitivity,
                          int thermalSensitivity, List<SensorContact> contacts) {

    /** Lo que da el barrido elegido (el primero si no está). */
    public SweepOption currentSweep() {
        return sweeps.stream().filter(w -> w.code().equals(sweep)).findFirst()
                .orElse(sweeps.isEmpty() ? null : sweeps.get(0));
    }

    /** Si la potencia actúa (sus botones con el estilo normal): solo en Activo; en Pasivo se eligen, pero apagados. */
    public boolean powerActive() {
        return "ACTIVE".equals(mode);
    }

    /**
     * Potencia efectiva de la potencia elegida (la que tendría en Activo). En Pasivo se enseña igual, apagada: es
     * la que se usará al activar.
     */
    public int presetPower() {
        return powers.stream().filter(w -> w.code().equals(power)).findFirst()
                .map(SensorReading::power).orElse(current() == null ? 0 : current().power());
    }

    /** Lecturas del modo elegido (las del primero si no está). */
    public SensorReading current() {
        return modes.stream().filter(m -> m.code().equals(mode)).findFirst()
                .orElse(modes.isEmpty() ? null : modes.get(0));
    }

    /** Contactos cuya inteligencia recolecta este grupo (es su mejor observador). */
    public List<SensorContact> gathering() {
        return contacts.stream().filter(SensorContact::gathering).toList();
    }

    /** Contactos cuya inteligencia le llega de otros grupos del bando. */
    public List<SensorContact> sharing() {
        return contacts.stream().filter(k -> !k.gathering()).toList();
    }
}
