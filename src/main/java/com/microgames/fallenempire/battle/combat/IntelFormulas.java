package com.microgames.fallenempire.battle.combat;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.SplittableRandom;

/**
 * Inteligencia que un bando tiene de cada grupo enemigo (0-100). Funciones puras; constantes PROVISIONALES (diseño en
 * docs/diseno-sensores.md). Canal del radar: ve la FIRMA (el tamaño) del blanco.
 *
 * Cada tick se calcula, por separado, un OBJETIVO de inteligencia y una VELOCIDAD, y la inteligencia se acerca al
 * objetivo (step):
 *
 *   objetivo = puntos × calidad − contrapeso, entre 0 y el TECHO de la frecuencia del mejor observador
 *     puntos  = base (70) + naves del mejor observador + otros observadores + misión (INTEL_TARGET)
 *     calidad = señal × modo de los sensores (SensorMode: en Pasivo el radar se apaga; el sensor pasivo va por su canal) (la del mejor observador)
 *     señal   = (firma de radar del blanco (física × factor de naves) / firma que el radar necesita a esa distancia)^0,5, como mucho ×1,5;
 *               la que necesita es su cono (× el barrido) ÷ potencia a distancia 0, y se dobla cada 450 unidades
 *               (más a menudo con más frecuencia: más nítido, pero de más cerca).
 *     techo   = 35 + 10 × frecuencia (como mucho 97): hasta qué nivel de detalle llega el radar.
 *   velocidad de escaneo = 12 % × (cono / 1000)^0,25 × barrido × modificadores × señal (un cono ancho
 *               barre antes).
 *   potencia (p) = potencia del sensor / 100 × ajuste del jugador (SensorPower: Baja ×0,5, Media, Alta ×1,25; solo
 *               en Activo). Divide la firma que necesita (alcance) y multiplica la emisión.
 *
 * Si el objetivo está por encima, sube a esa velocidad de escaneo; si está por debajo (el grupo sale del radar o baja su firma),
 * baja al ritmo de pérdida (lossRate: más deprisa cuanto más se ha perdido de lo que daba la inteligencia, × INFO_LOSS). Bajar la firma no resta inteligencia directamente:
 * baja el objetivo, y la inteligencia cae hacia él poco a poco. Disparar emite: un pulso que oye el pasivo enemigo (CombatEngine.pulse, pulsed).
 *
 * Canal pasivo (el mismo equipo; oye en los dos modos): la señal es emisión del blanco / sensibilidad × 2^(distancia
 * / d), con d = 1200 (electrónica: sus radares, techo 42, Posicionando) o 600 (térmica: sus motores, techo 62,
 * Analizando), y velocidad fija del 10 % × señal (escuchar no es barrer). combine() junta los tres canales: manda el de
 * objetivo más alto y los otros suman como apoyo sin pasar su techo.
 *
 * Zona (solo los grupos del bando observado que están en la zona del blanco): el BULTO es el objetivo que daría la
 * zona entera como una sola mancha (radar y térmico), con techo 24 (Contacto: se sabe que hay algo). El
 * ENMASCARAMIENTO recorta lo que el grupo pasa de 40 por la raíz de su claridad = (su tamaño / el del mayor) ×
 * frecuencia × 1,5 (el grande esconde al pequeño; la frecuencia alta lo rompe). El electrónico no se enmascara. El
 * objetivo final es el mayor entre el bulto y lo suyo enmascarado.
 *
 * Cada pieza es una función propia para poder cambiarla sin tocar las demás; target() solo las junta.
 */
public final class IntelFormulas {

    public static final double INTEL_MAX = 100.0;

    // ---------- Objetivo ----------
    /** Objetivo que da un sensor bien configurado (foco y amplitud justos) contra un grupo de firma normal. */
    public static final double BASE_TARGET = 70.0;
    /** Contrapeso: puntos que se restan al objetivo. Las detecciones flojas se quedan en 0 (fuera del radar). */
    public static final double COUNTERWEIGHT = 10.0;

    // ---------- Señal: firma del blanco frente a la que necesita el radar (cono, potencia y distancia) ----------
    /** Exponente de la señal: (firma / firma necesaria)^0,5. El doble de firma, ×1,41; la mitad, ×0,71. */
    public static final double SIGNAL_EXPONENT = 0.5;
    /** Tope de la señal: por mucho que se deje ver, como mucho ×1,5. */
    public static final double SIGNAL_MAX = 1.5;
    /**
     * Distancia (unidades del eje) que dobla la firma que el radar necesita, con la frecuencia de referencia
     * (× SENSOR_RANGE). Con otra frecuencia, × (referencia / frecuencia)^0,5: frecuencia 3, cada 520; 6, cada 367.
     */
    public static final double RADAR_DOUBLING_DISTANCE = 450.0;
    /** Frecuencia con la que la firma necesaria se dobla cada RADAR_DOUBLING_DISTANCE. */
    public static final double FREQUENCY_REFERENCE = 4.0;
    /** Frecuencia mínima, para no dividir por 0 la distancia. */
    public static final double FREQUENCY_MIN = 0.1;

    // ---------- Techo: hasta qué inteligencia llega el radar, según su frecuencia ----------
    /** Techo = CEILING_BASE + CEILING_PER_FREQUENCY × frecuencia, como mucho CEILING_MAX: 3 → 65, 5 → 85, 6 → 95. */
    public static final double CEILING_BASE = 35.0;
    public static final double CEILING_PER_FREQUENCY = 10.0;
    /** Techo máximo: un poco por encima de Completado (95), para que se llegue a él. */
    public static final double CEILING_MAX = 97.0;

    // ---------- Canal pasivo: emisiones electrónica y térmica frente a la sensibilidad del sensor ----------
    /** Distancia que dobla la emisión electrónica que necesita el pasivo: se oye de muy lejos. */
    public static final double ELECTRONIC_DOUBLING_DISTANCE = 1200.0;
    /** Distancia que dobla la emisión térmica que necesita el pasivo. */
    public static final double THERMAL_DOUBLING_DISTANCE = 600.0;
    /** Techo del electrónico: Posicionando (se sabe dónde está y que lleva un radar encendido). */
    public static final double ELECTRONIC_CEILING = 42.0;
    /** Techo del térmico: Analizando (tamaño, velocidad, cuántos más o menos). */
    public static final double THERMAL_CEILING = 62.0;
    /** Velocidad de escaneo del pasivo con señal 1, la misma para todos: escuchar no es barrer. */
    public static final double PASSIVE_SPEED = 0.10;

    // ---------- Firma de grupo ----------
    /**
     * Firma del grupo para detectarlo: firma de la nave × n^0,68. Cada vez que se dobla el número de naves, ×1,6
     * (10 cazas ligeros de 120: 574; 40: 1475). No depende del tamaño de las naves (pequeñas, medianas, grandes).
     */
    public static final double GROUP_EXPONENT = 0.68;

    // ---------- Bonificaciones (puntos de objetivo) ----------
    /**
     * Naves del mejor observador: SHIPS_BONUS_FACTOR × ln(n) puntos, sin techo pero cada vez más despacio (+6 con 5
     * naves, +9 con 10, +14,5 con 40, +18 con 100). El objetivo sigue topado en 100.
     */
    public static final double SHIPS_BONUS_FACTOR = 3.93;
    /** Naves de referencia para mostrar el valor de un reconocimiento: con ellas el valor es el 100 %. */
    public static final int SHIPS_BONUS_REFERENCE = 10;
    /** Cada observador más: +3 puntos el primero (por su calidad), la mitad el siguiente, etc. */
    public static final double SUPPORT_BONUS = 3.0;

    // ---------- Zona: bulto y enmascaramiento (solo los grupos del bando observado en la zona del blanco) ----------
    /** Techo del bulto: estar juntos delata que hay algo (Contacto), no cuántos son ni su tamaño. */
    public static final double ZONE_CEILING = 24.0;
    /** El enmascaramiento solo recorta lo que el grupo pasa de aquí (Posicionando). */
    public static final double MASK_FLOOR = 40.0;
    /** Resolución: claridad = (su tamaño / el del mayor) × frecuencia × esto, como mucho 1. */
    public static final double MASK_RESOLUTION = 1.5;

    // ---------- Potencia del sensor ----------
    /** Potencia de referencia del sensor: con ella y el ajuste Normal, potencia efectiva ×1. */
    public static final double POWER_REFERENCE = 100.0;
    /** Exponente de la emisión con la potencia: emisión × p (la potencia es el multiplicador de la emisión). */
    public static final double POWER_EMISSION_EXPONENT = 1.0;
    /** Potencia efectiva mínima, para no dividir por 0 la firma necesaria. */
    public static final double POWER_MIN = 0.05;

    // ---------- Velocidad y pérdida (por tick de 5 s) ----------
    /** Fracción del camino al objetivo por tick de un radar de cono CONE_REFERENCE en barrido Amplio, con señal 1. */
    public static final double RADAR_SPEED = 0.12;
    /** Cono de referencia de la velocidad. */
    public static final double CONE_REFERENCE = 1000.0;
    /** Exponente del cono en la velocidad: (cono / referencia)^0,25. Cono 3000, ×1,32; 600, ×0,88. */
    public static final double CONE_SPEED_EXPONENT = 0.25;
    /** Pérdida mínima: fracción del exceso sobre el objetivo que se pierde por tick si el objetivo baja un poco. */
    public static final double DECAY_RATE = 0.05;
    /**
     * Pérdida extra según la parte de la ganancia que se ha perdido (1 − objetivo / inteligencia): si el grupo sale del
     * todo del radar (objetivo 0) se pierde un 5 + 30 = 35 % por tick (de Completado a Furtivo en unos 4 ticks).
     */
    public static final double DECAY_LOST_RATE = 0.30;
    /** Tope de la pérdida por tick (con INFO_LOSS): nunca llega al objetivo en el mismo tick. */
    public static final double MAX_DECAY_RATE = 0.8;

    // ---------- Lo que se muestra ----------
    /** Error del número de naves al Posicionar (±20 %), que se estrecha hasta exacto al Evaluar. */
    public static final double COUNT_ERROR_AT_POSITIONING = 0.2;
    /** Error de la firma total con solo Contacto (±40 %), exacta al Analizar. */
    public static final double SIGNATURE_ERROR_AT_CONTACT = 0.4;

    private IntelFormulas() {
    }

    // ================= Piezas =================

    /**
     * Distancia que dobla la firma que necesita el radar: RADAR_DOUBLING_DISTANCE × (referencia / frecuencia)^0,5 ×
     * SENSOR_RANGE. Más frecuencia, menos alcance.
     */
    public static double doublingDistance(double frequency, double rangeFactor) {
        double f = Math.max(FREQUENCY_MIN, frequency);
        return RADAR_DOUBLING_DISTANCE * Math.sqrt(FREQUENCY_REFERENCE / f) * Math.max(0.01, rangeFactor);
    }

    /**
     * Firma que el radar necesita a esa distancia: su cono (ya con la potencia y el barrido) a distancia 0, el doble
     * cada doublingDistance. 0 sin radar (cono 0).
     */
    public static double requiredSignature(double cone, double distance, double frequency, double rangeFactor) {
        if (cone <= 0) {
            return 0;
        }
        return cone * Math.pow(2, Math.abs(distance) / doublingDistance(frequency, rangeFactor));
    }

    /** Techo del radar: hasta qué inteligencia llega con esa frecuencia. 0 sin frecuencia. */
    public static double ceiling(double frequency) {
        if (frequency <= 0) {
            return 0;
        }
        return Math.min(CEILING_MAX, CEILING_BASE + CEILING_PER_FREQUENCY * frequency);
    }

    /**
     * Velocidad de escaneo del radar con señal 1: RADAR_SPEED × (cono / referencia)^0,25 × factor
     * (barrido y modificadores). cone: el del barrido, sin la potencia.
     */
    public static double radarSpeed(double cone, double speedFactor) {
        if (cone <= 0) {
            return 0;
        }
        return RADAR_SPEED * Math.pow(cone / CONE_REFERENCE, CONE_SPEED_EXPONENT) * Math.max(0, speedFactor);
    }

    /**
     * Potencia efectiva del sensor (p): su potencia / POWER_REFERENCE × el ajuste del jugador (SensorPower.factor). En
     * Pasivo no se usa: la potencia vale 1 (CombatEngine.sensorPower). Una potencia
     * sin fijar (0 o menos) cuenta como la de referencia.
     */
    public static double powerFactor(double sensorPower, double setting) {
        double base = sensorPower > 0 ? sensorPower / POWER_REFERENCE : 1.0;
        return Math.max(POWER_MIN, base * Math.max(0, setting));
    }

    /**
     * Emisión que el pasivo necesita a esa distancia: su sensibilidad a distancia 0, el doble cada doubling
     * (× SENSOR_RANGE). 0 sin sensor (sensibilidad 0).
     */
    public static double requiredEmission(double sensitivity, double distance, double doubling, double rangeFactor) {
        if (sensitivity <= 0) {
            return 0;
        }
        return sensitivity * Math.pow(2, Math.abs(distance) / (doubling * Math.max(0.01, rangeFactor)));
    }

    /** Lo que oye el pasivo de una emisión electrónica: señal, velocidad fija y techo ELECTRONIC_CEILING. */
    public static Observation hearElectronic(double distance, double sensitivity, double rangeFactor, double emission,
                                             int ships, double missionPoints) {
        double required = requiredEmission(sensitivity, distance, ELECTRONIC_DOUBLING_DISTANCE, rangeFactor);
        return new Observation(signal(emission, required), PASSIVE_SPEED, ships, missionPoints, 1.0,
                ELECTRONIC_CEILING);
    }

    /** Lo que oye el pasivo de una emisión térmica: señal, velocidad fija y techo THERMAL_CEILING. */
    public static Observation hearThermal(double distance, double sensitivity, double rangeFactor, double emission,
                                          int ships, double missionPoints) {
        double required = requiredEmission(sensitivity, distance, THERMAL_DOUBLING_DISTANCE, rangeFactor);
        return new Observation(signal(emission, required), PASSIVE_SPEED, ships, missionPoints, 1.0, THERMAL_CEILING);
    }

    /** Cono con la potencia: la firma que necesita el radar ÷ p (la señal sube × √p, con su tope). */
    public static double poweredCone(double cone, double power) {
        return cone / Math.max(POWER_MIN, power);
    }

    /** Emisión con la potencia: × p^POWER_EMISSION_EXPONENT. */
    public static double poweredEmission(double emission, double power) {
        return emission * Math.pow(Math.max(0, power), POWER_EMISSION_EXPONENT);
    }

    /** Señal: (firma / firma necesaria)^SIGNAL_EXPONENT, como mucho SIGNAL_MAX. 0 si no hay firma o sensor. */
    public static double signal(double signature, double required) {
        if (signature <= 0 || required <= 0) {
            return 0;
        }
        return Math.min(SIGNAL_MAX, Math.pow(signature / required, SIGNAL_EXPONENT));
    }

    /** Multiplicador de la firma (o la emisión) por el número de naves: n^0,68. 1 ×1, 10 ×4,8, 40 ×12,3. */
    public static double groupFactor(double ships) {
        if (ships <= 0) {
            return 0;
        }
        return Math.pow(ships, GROUP_EXPONENT);
    }

    /** Puntos por las naves del mejor observador: 0 con una nave, +6 con 5, +9 con 10, +14,5 con 40; sin techo. */
    public static double shipsBonus(int ships) {
        return SHIPS_BONUS_FACTOR * Math.log(Math.max(1, ships));
    }

    /** Valor de unas naves frente a las de referencia (1 = SHIPS_BONUS_REFERENCE naves; puede pasar de 1). */
    public static double shipsBonusShare(int ships) {
        return shipsBonus(ships) / shipsBonus(SHIPS_BONUS_REFERENCE);
    }

    /** Puntos por los demás observadores: +3 × su calidad el mejor de ellos, la mitad el siguiente… */
    public static double supportBonus(List<Double> qualities) {
        List<Double> sorted = new ArrayList<>(qualities);
        sorted.sort(Comparator.reverseOrder());
        double total = 0;
        double share = SUPPORT_BONUS;
        for (double q : sorted) {
            total += share * Math.min(1.0, Math.max(0, q));
            share /= 2;
        }
        return total;
    }

    /**
     * Claridad de un grupo junto al mayor de su zona, de 0 a 1: (su tamaño / el del mayor) × frecuencia del observador
     * × MASK_RESOLUTION, como mucho 1. El tamaño es la firma de radar (o la térmica, en el canal térmico). Si es el
     * mayor, 1. La frecuencia alta lo rompe.
     */
    public static double clarity(double ownSize, double biggest, double frequency) {
        if (ownSize >= biggest || biggest <= 0) {
            return 1.0;
        }
        return Math.min(1.0, Math.max(0, ownSize / biggest * frequency * MASK_RESOLUTION));
    }

    /** Lo que el objetivo pasa de MASK_FLOOR se multiplica por la raíz de la claridad (el grande esconde al pequeño). */
    public static double maskedTarget(double target, double clarity) {
        if (target <= MASK_FLOOR) {
            return target;
        }
        return MASK_FLOOR + (target - MASK_FLOOR) * Math.sqrt(Math.min(1.0, Math.max(0, clarity)));
    }

    /** Un canal enmascarado: el mismo desglose con el objetivo recortado por maskedTarget. */
    public static IntelTarget mask(IntelTarget channel, double ownSize, double biggest, double frequency) {
        return channel.withTarget(maskedTarget(channel.target(), clarity(ownSize, biggest, frequency)));
    }

    /** El bulto: el objetivo que da la zona entera como una sola mancha, con techo ZONE_CEILING. */
    public static IntelTarget bulk(IntelTarget zone) {
        return zone.target() <= ZONE_CEILING ? zone : zone.withTarget(ZONE_CEILING);
    }

    /** Objetivo final: el mayor entre el bulto de la zona y lo del propio grupo (con su velocidad y observador). */
    public static IntelTarget withZone(IntelTarget own, IntelTarget bulk) {
        return bulk.target() > own.target() + 1e-12 ? bulk : own;
    }

    // ================= Junta =================

    /**
     * Lo que aporta un observador sobre un blanco: señal (firma frente a lo que necesita su radar), su velocidad de
     * escaneo con señal 1 (radarSpeed: cono, barrido y modificadores, sin la señal), sus naves, los
     * puntos de su misión (INTEL_TARGET), su modo de sensores (calidad) y el techo de su frecuencia.
     */
    public record Observation(double signal, double speed, int ships, double missionPoints, double sensorMode,
                              double ceiling) {
        /** Con los sensores activos (modo ×1) y sin techo (100). */
        public Observation(double signal, double speed, int ships, double missionPoints) {
            this(signal, speed, ships, missionPoints, 1.0, INTEL_MAX);
        }

        public double quality() {
            return signal * sensorMode;
        }

        /** Objetivo que daría él solo (para elegir al mejor), con su techo. */
        double ownTarget() {
            return Math.min(ceiling, (BASE_TARGET + shipsBonus(ships) + missionPoints) * quality() - COUNTERWEIGHT);
        }
    }

    /**
     * Lo que ve un radar de un blanco, a partir de los datos del radar y del blanco. cone: su cono con el barrido, sin
     * la potencia; power: su potencia efectiva (powerFactor); speedFactor: barrido × modificadores de la velocidad.
     * Lo usa SensorProfile, que lo llaman el motor, la tarjeta y la herramienta.
     */
    public static Observation observe(double distance, double cone, double power, double frequency, double rangeFactor,
                                      double targetSignature, double speedFactor, int ships, double missionPoints,
                                      double sensorMode) {
        double required = requiredSignature(poweredCone(cone, power), distance, frequency, rangeFactor);
        return new Observation(signal(targetSignature, required), radarSpeed(cone, speedFactor), ships, missionPoints,
                sensorMode, ceiling(frequency));
    }

    /**
     * Desglose del objetivo y la velocidad de escaneo, para el motor y para la herramienta. bestIndex: posición, en la
     * lista de observaciones, del mejor observador (el que marca objetivo y velocidad); NO_OBSERVER si no hay.
     */
    public record IntelTarget(double base, double shipsBonus, double supportBonus, double missionBonus,
                              double signal, double sensorMode, double ceiling,
                              double counterweight, double target, double scanSpeed, int bestIndex) {
        public double points() {
            return base + shipsBonus + supportBonus + missionBonus;
        }

        /** El mismo desglose con otro objetivo (enmascaramiento, bulto). */
        public IntelTarget withTarget(double newTarget) {
            return new IntelTarget(base, shipsBonus, supportBonus, missionBonus, signal, sensorMode, ceiling,
                    counterweight, newTarget, scanSpeed, bestIndex);
        }

        public double quality() {
            return signal * sensorMode;
        }

        public static final IntelTarget NONE = new IntelTarget(0, 0, 0, 0, 0, 0, 0, 0, 0, 0, NO_OBSERVER);
    }

    /** IntelTarget.bestIndex cuando ningún observador ve el blanco. */
    public static final int NO_OBSERVER = -1;

    /** Posición del mejor observador (el que más objetivo daría él solo); NO_OBSERVER si la lista está vacía. */
    static int bestIndex(List<Observation> observations) {
        int best = NO_OBSERVER;
        for (int i = 0; i < observations.size(); i++) {
            if (best == NO_OBSERVER || observations.get(i).ownTarget() > observations.get(best).ownTarget() + 1e-12) {
                best = i;
            }
        }
        return best;
    }

    /** Objetivo y velocidad de escaneo de un bando sobre un blanco, con sus observadores (un canal). */
    public static IntelTarget target(List<Observation> observations) {
        int bestIndex = bestIndex(observations);
        Observation best = bestIndex == NO_OBSERVER ? null : observations.get(bestIndex);
        if (best == null || best.quality() <= 0) {
            return IntelTarget.NONE;
        }
        List<Double> others = new ArrayList<>();
        boolean skipped = false;
        for (Observation o : observations) {
            if (o == best && !skipped) {
                skipped = true;
                continue;
            }
            others.add(o.quality());
        }
        double ships = shipsBonus(best.ships());
        double support = supportBonus(others);
        double points = BASE_TARGET + ships + support + best.missionPoints();
        double target = Math.min(best.ceiling(), clamp(points * best.quality() - COUNTERWEIGHT));
        double scanSpeed = Math.min(1.0, Math.max(0, best.speed() * best.signal()));
        return new IntelTarget(BASE_TARGET, ships, support, best.missionPoints(), best.signal(),
                best.sensorMode(), best.ceiling(), COUNTERWEIGHT, target, scanSpeed, bestIndex);
    }

    /**
     * Junta los canales (radar, electrónico y térmico, cada uno ya con target()): manda el que da más objetivo, con su
     * velocidad y su mejor observador; los demás que ven algo suman su apoyo (supportBonus por la calidad de cada uno),
     * sin pasar del techo del que manda. NONE si ninguno ve nada.
     */
    public static IntelTarget combine(List<IntelTarget> channels) {
        IntelTarget lead = IntelTarget.NONE;
        for (IntelTarget c : channels) {
            if (c.target() > lead.target() + 1e-12) {
                lead = c;
            }
        }
        if (lead.target() <= 0) {
            return IntelTarget.NONE;
        }
        List<Double> others = new ArrayList<>();
        for (IntelTarget c : channels) {
            if (c != lead && c.target() > 0) {
                others.add(c.quality());
            }
        }
        double support = supportBonus(others);
        double target = Math.min(lead.ceiling(), clamp(lead.target() + support));
        return new IntelTarget(lead.base(), lead.shipsBonus(), lead.supportBonus() + support, lead.missionBonus(),
                lead.signal(), lead.sensorMode(), lead.ceiling(), lead.counterweight(), target,
                lead.scanSpeed(), lead.bestIndex());
    }

    /**
     * Un tick: la inteligencia se acerca a su objetivo, subiendo a la velocidad de escaneo del observador o bajando al
     * ritmo de pérdida (lossRate; lossFactor = INFO_LOSS del grupo).
     */
    public static double step(double intel, double target, double scanSpeed, double lossFactor) {
        double current = clamp(intel);
        double rate = target >= current ? Math.min(1.0, Math.max(0, scanSpeed)) : lossRate(current, target, lossFactor);
        return clamp(current + rate * (target - current));
    }

    /**
     * Fracción del exceso sobre el objetivo que se pierde en un tick: la mínima más la parte de la ganancia perdida
     * (objetivo 0 = toda), × INFO_LOSS, sin pasar del tope (nunca baja al objetivo de golpe).
     */
    public static double lossRate(double intel, double target, double lossFactor) {
        double lost = intel <= 0 ? 0 : Math.max(0, Math.min(1, 1 - Math.max(0, target) / intel));
        return Math.min(MAX_DECAY_RATE, (DECAY_RATE + DECAY_LOST_RATE * lost) * Math.max(0, lossFactor));
    }

    // ================= Lo que se muestra =================

    /** Error relativo del número de naves; -1 si con esa inteligencia todavía no se conoce. */
    public static double countError(double intel) {
        double from = IntelLevel.ANALYZING.threshold();
        double to = IntelLevel.EVALUATING.threshold();
        if (intel < from - 1e-9) {
            return -1;
        }
        if (intel >= to) {
            return 0;
        }
        return COUNT_ERROR_AT_POSITIONING * (1 - (intel - from) / (to - from));
    }

    /** Error relativo de la firma total; -1 sin contacto. */
    public static double signatureError(double intel) {
        double from = IntelLevel.CONTACT.threshold();
        double to = IntelLevel.POSITIONING.threshold();
        if (intel < from - 1e-9) {
            return -1;
        }
        if (intel >= to) {
            return 0;
        }
        return SIGNATURE_ERROR_AT_CONTACT * (1 - (intel - from) / (to - from));
    }

    /**
     * Rango mostrado del número de naves; null si no se conoce. Contiene siempre el valor real, pero NO está centrado
     * en él: 'offset' (0-1, fijo por observador y grupo) decide cuánto cae por debajo.
     */
    public static int[] countRange(int ships, double intel, double offset) {
        return range(ships, countError(intel), offset, 1);
    }

    /** Rango mostrado de la firma total del grupo (firma de la nave × naves); null sin contacto. */
    public static int[] signatureRange(double totalSignature, double intel, double offset) {
        return range(totalSignature, signatureError(intel), offset, 0);
    }

    private static int[] range(double value, double error, double offset, int min) {
        if (error < 0) {
            return null;
        }
        double width = 2 * error * value;
        double u = Math.max(0, Math.min(1, offset));
        int real = (int) Math.round(value);
        int low = Math.max(min, (int) Math.floor(value - width * u + 1e-9));
        int high = Math.max(low, (int) Math.ceil(value + width * (1 - u) - 1e-9));
        return new int[] { Math.min(low, real), Math.max(high, real) };
    }

    /** Número en [0,1) fijo para una batalla, un observador y un grupo: así el rango no cambia de un tick a otro. */
    public static double stableOffset(long battleSeed, long observerSideId, long targetStackId) {
        long mix = battleSeed ^ (observerSideId * 0x9E3779B97F4A7C15L) ^ (targetStackId * 0xC2B2AE3D27D4EB4FL);
        return new SplittableRandom(mix).nextDouble();
    }

    // ---------- Pulso del disparo ----------
    /** Parte del camino hacia el objetivo del pulso que la inteligencia salta de golpe al oír un disparo. */
    public static final double PULSE_JUMP = 0.5;

    /** Emisión de una andanada: la del arma por disparo × disparos^GROUP_EXPONENT (como el factor de naves). */
    public static double volleyEmission(double perShot, long shots) {
        if (perShot <= 0 || shots <= 0) {
            return 0;
        }
        return perShot * Math.pow(shots, GROUP_EXPONENT);
    }

    /**
     * Pulso: la inteligencia salta PULSE_JUMP del camino hacia lo que da la emisión oída (pulseTarget, con el techo de
     * su canal). Si ya sabía más, no cambia. Después se pierde con la pérdida gradual normal.
     */
    public static double pulsed(double intel, double pulseTarget) {
        double current = clamp(intel);
        if (pulseTarget <= current) {
            return current;
        }
        return current + (clamp(pulseTarget) - current) * PULSE_JUMP;
    }

    static double clamp(double intel) {
        return Math.max(0, Math.min(INTEL_MAX, intel));
    }
}
