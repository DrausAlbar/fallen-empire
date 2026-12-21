package com.microgames.fallenempire.battle.mechanics.intel;

import static com.microgames.fallenempire.battle.core.doc.DocText.num;
import static com.microgames.fallenempire.battle.core.doc.DocText.pct;
import static com.microgames.fallenempire.battle.core.doc.DocText.rule;
import static com.microgames.fallenempire.battle.core.doc.DocText.section;

import java.util.ArrayList;
import java.util.List;

import com.microgames.fallenempire.battle.combat.IntelFormulas;
import com.microgames.fallenempire.battle.combat.IntelLevel;
import com.microgames.fallenempire.battle.core.doc.DocSection;
import com.microgames.fallenempire.battle.entities.SensorMode;

/**
 * Ficha de la pestaña Mecánicas: la inteligencia.
 * Lee sus constantes en vivo; la herramienta la junta con las demás (admin/MechanicsCatalog). Al cambiar la
 * mecánica, cambiar aquí su texto.
 */
public final class IntelDoc {

    private IntelDoc() {
    }

    public static DocSection doc() {
        return section("informacion", "fa-eye", "Inteligencia",
                "Cada bando tiene un valor 0-100 por grupo enemigo. Cada tick se calcula por separado un objetivo y una "
                        + "velocidad de escaneo, y la inteligencia se acerca al objetivo: sube a la velocidad de escaneo "
                        + "del mejor observador o "
                        + "baja al ritmo de pérdida. Lo que se sabe decide lo que se ve, si cada arma puede disparar y con "
                        + "qué puntería. Valores provisionales.",
                List.of(
                        rule("Niveles", intelLevels(), "Todos empiezan en 0 (furtivos): no salen en el mapa."),
                        rule("Objetivo", "puntos × calidad − " + num(IntelFormulas.COUNTERWEIGHT),
                                "Puntos = base " + num(IntelFormulas.BASE_TARGET) + " + naves + otros observadores + misión. "
                                        + "Calidad = señal × modo de los sensores (del mejor observador). El "
                                        + "contrapeso deja en 0 las detecciones flojas; el techo de su frecuencia lo limita."),
                        rule("Velocidad de escaneo", pct(IntelFormulas.RADAR_SPEED) + " × (cono / "
                                + num(IntelFormulas.CONE_REFERENCE) + ")^" + num(IntelFormulas.CONE_SPEED_EXPONENT)
                                + " × barrido × señal por tick",
                                "Un cono ancho barre antes; Enfocado, a la mitad. SENSORS la multiplica."),
                        rule("Pérdida", pct(IntelFormulas.DECAY_RATE) + " + " + pct(IntelFormulas.DECAY_LOST_RATE)
                                        + " × parte perdida del exceso por tick (tope " + pct(IntelFormulas.MAX_DECAY_RATE) + ")",
                                "Cuando el objetivo está por debajo (sale del radar o baja su firma). Parte perdida = 1 − "
                                        + "objetivo / inteligencia: fuera del radar se pierde deprisa, pero nunca de golpe. "
                                        + "INFO_LOSS del grupo la multiplica."),
                        rule("Modo de los sensores", sensorModes(),
                                "Lo elige el jugador en cada grupo. En Pasivo el radar se apaga: no emite, y solo oye el "
                                        + "sensor pasivo."),
                        rule("Canales", "radar, pasivo electrónico y pasivo térmico",
                                "Cada canal da su objetivo con su techo; manda el más alto (su velocidad), y los otros "
                                        + "suman como observadores de apoyo sin pasar ese techo."),
                        rule("Naves del mejor observador", "+" + num(IntelFormulas.SHIPS_BONUS_FACTOR) + " × ln(n), sin techo",
                                "1 nave +0, 5 naves +" + num(IntelFormulas.shipsBonus(5)) + ", 10 naves +"
                                        + num(IntelFormulas.shipsBonus(10)) + ", 40 naves +"
                                        + num(IntelFormulas.shipsBonus(40)) + ". Cada vez crece más despacio; "
                                        + "se multiplica por la calidad."),
                        rule("Otros observadores", "+" + num(IntelFormulas.SUPPORT_BONUS) + " × su calidad, la mitad, ...",
                                "Lo que observan lo mismo suma poco."),
                        rule("Bulto de la zona", "la zona entera como una mancha, techo " + num(IntelFormulas.ZONE_CEILING)
                                        + " (" + IntelLevel.of(IntelFormulas.ZONE_CEILING).label() + ")",
                                "Radar y térmico con la suma de firmas y de térmicas de los grupos del bando observado en la "
                                        + "zona del blanco: estar juntos delata que hay algo, no cuántos ni de qué tamaño. "
                                        + "Las naves del observador no cuentan."),
                        rule("Enmascaramiento", "lo que pasa de " + num(IntelFormulas.MASK_FLOOR) + " × √claridad",
                                "Claridad = (su firma / la del mayor de la zona) × frecuencia del observador × "
                                        + num(IntelFormulas.MASK_RESOLUTION) + ", como mucho 1 (en el térmico, con la "
                                        + "térmica). El grande esconde al pequeño; la frecuencia alta lo rompe. El "
                                        + "electrónico no se enmascara. Objetivo final: el mayor entre el bulto y el suyo."),
                        rule("Misión (INTEL_TARGET)", "+ puntos", "El reconocimiento en destino suma puntos al objetivo."),
                        rule("Disparar delata (pulso)", "emisión del arma × disparos^"
                                        + num(IntelFormulas.GROUP_EXPONENT) + ", salto " + pct(IntelFormulas.PULSE_JUMP)
                                        + " del camino",
                                "Cada andanada emite por su canal (térmica o electrónica; REVEAL la "
                                        + "multiplica). El pasivo enemigo la oye como cualquier emisión (distancia, "
                                        + "sensibilidad, techo del canal) y su inteligencia salta hacia ese objetivo; si ya "
                                        + "sabía más o nadie lo oye, nada. Después se pierde poco a poco."),
                        rule("Último contacto", ContactMemory.GHOST_TURNS + " ticks",
                                "Un grupo que vuelve a ser furtivo deja su último contacto en el mapa. Si reaparece "
                                        + "antes, el último contacto se queda y el grupo sale con otro indicativo y "
                                        + "sin memoria (el observador no sabe que es el mismo)."),
                        rule("Herencia de información", "naves, casco y escudo caducan a los "
                                        + ContactMemory.STALE_TURNS + " ticks",
                                "Se mantienen el tamaño (desde Posicionando) y la clase (desde Escaneando). El número "
                                        + "de naves (desde Analizando) y el casco y el escudo (desde Evaluando) quedan "
                                        + "como último dato con su antigüedad hasta caducar. El enfriamiento de armas "
                                        + "se pierde.")),
                null);
    }

    /** "Contacto 20 · Posicionando 40 · ...": los niveles con su umbral. */
    private static String intelLevels() {
        List<String> parts = new ArrayList<>();
        for (IntelLevel l : IntelLevel.values()) {
            if (l != IntelLevel.STEALTH) {
                parts.add(l.label() + " " + num(l.threshold()));
            }
        }
        return String.join(" · ", parts);
    }

    /** "Activos: calidad ×1, emisión ×1, con potencia · Pasivos: ...": la tabla de SensorMode. */
    private static String sensorModes() {
        List<String> parts = new ArrayList<>();
        for (SensorMode m : SensorMode.values()) {
            parts.add(m.getLabel() + ": calidad ×" + num(m.quality()) + ", emisión ×"
                    + num(m.emission()) + (m.powered() ? ", con potencia" : ", sin potencia"));
        }
        return String.join(" · ", parts);
    }
}
