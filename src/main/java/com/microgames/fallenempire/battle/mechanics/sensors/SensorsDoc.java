package com.microgames.fallenempire.battle.mechanics.sensors;

import static com.microgames.fallenempire.battle.core.doc.DocText.num;
import static com.microgames.fallenempire.battle.core.doc.DocText.pct;
import static com.microgames.fallenempire.battle.core.doc.DocText.rule;
import static com.microgames.fallenempire.battle.core.doc.DocText.section;

import java.util.ArrayList;
import java.util.List;

import com.microgames.fallenempire.battle.combat.IntelFormulas;
import com.microgames.fallenempire.battle.combat.IntelLevel;
import com.microgames.fallenempire.battle.core.doc.DocSection;
import com.microgames.fallenempire.battle.entities.SensorPower;
import com.microgames.fallenempire.battle.entities.SensorSweep;
import com.microgames.fallenempire.battle.mechanics.signature.EmissionFormulas;

/**
 * Ficha de la pestaña Mecánicas: los sensores.
 * Lee sus constantes en vivo; la herramienta la junta con las demás (admin/MechanicsCatalog). Al cambiar la
 * mecánica, cambiar aquí su texto.
 */
public final class SensorsDoc {

    private SensorsDoc() {
    }

    public static DocSection doc() {
        return section("sensores", "fa-satellite-dish", "Sensores",
                "Dos canales en el mismo equipo. El radar (Activo) ve la firma: tiene cono (la firma que necesita), "
                        + "frecuencia (techo de detalle y alcance), emisión electrónica (lo que delata) y potencia "
                        + "(alcance). El sensor pasivo oye las emisiones electrónica (radares) y térmica (motores) del "
                        + "enemigo con su sensibilidad. El jugador elige el barrido: Amplio (rápido, solo lo grande) o "
                        + "Enfocado (cono ×" + num(SensorSweep.FOCUSED.coneFactor()) + ", velocidad ×"
                        + num(SensorSweep.FOCUSED.speedFactor()) + "). La señal sube con lo que el blanco se deja ver y "
                        + "baja con la distancia.",
                List.of(
                        rule("Firma necesaria", "cono × barrido ÷ p × 2^(distancia / d)",
                                "d = " + num(IntelFormulas.RADAR_DOUBLING_DISTANCE) + " × ("
                                        + num(IntelFormulas.FREQUENCY_REFERENCE) + " / frecuencia)^0,5 unidades "
                                        + "(frecuencia 3: " + num(Math.round(IntelFormulas.doublingDistance(3, 1))) + "; 6: "
                                        + num(Math.round(IntelFormulas.doublingDistance(6, 1))) + "). SENSOR_RANGE alarga d. "
                                        + "Misma zona 0, frente a frente 800, línea a línea 1400, retaguardias 2100."),
                        rule("Eficiencia (techo del radar)", num(IntelFormulas.CEILING_BASE) + " + " + num(IntelFormulas.CEILING_PER_FREQUENCY)
                                        + " × frecuencia (tope " + num(IntelFormulas.CEILING_MAX) + ")",
                                "Hasta qué inteligencia lleva el radar: frecuencia 3 → "
                                        + IntelLevel.of(IntelFormulas.ceiling(3)).label() + ", 5 → "
                                        + IntelLevel.of(IntelFormulas.ceiling(5)).label() + ", 6 → "
                                        + IntelLevel.of(IntelFormulas.ceiling(6)).label() + "."),
                        rule("Señal", "(firma de detección / firma necesaria)^" + num(IntelFormulas.SIGNAL_EXPONENT)
                                        + ", tope ×" + num(IntelFormulas.SIGNAL_MAX),
                                "Multiplicador positivo o negativo: el doble de firma ×1,41, la mitad ×0,71. La firma de "
                                        + "radar es la física × el factor del número de naves. Bajarla no resta: baja el "
                                        + "objetivo y la inteligencia cae hacia él. Lo mismo para el pasivo con la emisión."),
                        rule("Emisión térmica", num(EmissionFormulas.THERMAL_BASE) + " × (empuje / "
                                        + num(EmissionFormulas.THRUST_REFERENCE) + ")^"
                                        + num(EmissionFormulas.THERMAL_THRUST_EXPONENT) + " por nave",
                                "× marcha o postquemadores × THERMAL_EMISSION × factor del número de naves. Más empuje "
                                        + "básico, más calor: muchos cazas no emiten como un acorazado."),
                        rule("Emisión electrónica", "la del radar × p × ELECTRONIC_EMISSION × factor de naves",
                                "Solo en Activo: en Pasivo, 0."),
                        rule("Pasivo: emisión necesaria", "sensibilidad × 2^(distancia / d)",
                                "Electrónica d = " + num(IntelFormulas.ELECTRONIC_DOUBLING_DISTANCE) + ", techo "
                                        + num(IntelFormulas.ELECTRONIC_CEILING) + " ("
                                        + IntelLevel.of(IntelFormulas.ELECTRONIC_CEILING).label() + "); térmica d = "
                                        + num(IntelFormulas.THERMAL_DOUBLING_DISTANCE) + ", techo "
                                        + num(IntelFormulas.THERMAL_CEILING) + " ("
                                        + IntelLevel.of(IntelFormulas.THERMAL_CEILING).label() + "). Velocidad fija "
                                        + pct(IntelFormulas.PASSIVE_SPEED) + " por tick × señal: escuchar no es barrer."),
                        rule("Potencia", "p = potencia / " + num(IntelFormulas.POWER_REFERENCE) + " × ajuste ("
                                        + sensorPowers() + ")",
                                "Firma necesaria ÷ p (la señal sube × √p, con su tope, así que contra "
                                        + "un blanco que ya se ve bien no añade nada); emisión electrónica × p. La potencia solo actúa con los "
                                        + "sensores en Activo; en Pasivo la potencia no actúa (p = 1).")),
                null);
    }

    /** "Baja ×0,5 · Normal ×1 · Alta ×1,25": la tabla de SensorPower. */
    private static String sensorPowers() {
        List<String> parts = new ArrayList<>();
        for (SensorPower p : SensorPower.values()) {
            parts.add(p.getLabel() + " ×" + num(p.factor()));
        }
        return String.join(" · ", parts);
    }
}
