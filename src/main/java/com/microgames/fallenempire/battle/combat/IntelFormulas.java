package com.microgames.fallenempire.battle.combat;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.SplittableRandom;

import com.microgames.fallenempire.battle.entities.ShipSize;

/**
 * Inteligencia que un bando tiene de cada grupo enemigo (0-100). Funciones puras; constantes PROVISIONALES (falta
 * calibrar cuánto se gana y cuánto se pierde).
 *
 * Cada tick se calcula, por separado, un OBJETIVO de inteligencia y una VELOCIDAD, y la inteligencia se acerca al
 * objetivo (step):
 *
 *   objetivo = puntos × calidad − contrapeso, entre 0 y 100
 *     puntos  = base (70) + naves del mejor observador + otros observadores + misión (INTEL_TARGET) + actividad de la zona
 *     calidad = foco (distancia) × señal × modo de los sensores (SensorMode: los pasivos ven peor)
 *               (la del mejor observador)
 *     señal   = (firma de detección del blanco / firma que el sensor necesita a esa distancia)^0,5, como mucho ×1,5;
 *               la que necesita es su amplitud modulada ÷ potencia en el foco, el doble cada 600 unidades más
 *               lejos y la mitad cada 600 más cerca. Mayor que 1 si el blanco se deja ver más de lo que el sensor necesita.
 *   velocidad de escaneo = frecuencia de onda × potencia del mejor observador × señal × actividad
 *   potencia (p) = potencia del sensor / 100 × ajuste del jugador (SensorPower: Baja ×0,5, Normal, Alta ×1,25; solo
 *               en Activo). Sube la frecuencia (× p) y la señal (firma necesaria ÷ p) y multiplica la emisión (× p).
 *
 * Si el objetivo está por encima, sube a esa velocidad de escaneo; si está por debajo (el grupo sale del radar o baja su firma),
 * baja al ritmo de pérdida (lossRate: más deprisa cuanto más se ha perdido de lo que daba la inteligencia, × INFO_LOSS). Bajar la firma no resta inteligencia directamente:
 * baja el objetivo, y la inteligencia cae hacia él poco a poco. Disparar es un pulso aparte (CombatEngine.reveal).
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

    // ---------- Foco: distancia (unidades del eje, 0-3000) a la que el sensor trabaja mejor ----------
    /** Tolerancia por debajo del foco (más cerca): con esta diferencia la calidad baja al 61 %. */
    public static final double FOCUS_TOLERANCE_NEAR = 900.0;
    /** Tolerancia por encima del foco (más lejos). */
    public static final double FOCUS_TOLERANCE_FAR = 600.0;

    // ---------- Señal: firma del blanco frente a la que necesita el sensor (amplitud modulada y distancia) ----------
    /** Exponente de la señal: (firma / firma necesaria)^0,5. El doble de firma, ×1,41; la mitad, ×0,71. */
    public static final double SIGNAL_EXPONENT = 0.5;
    /** Tope de la señal: por mucho que se deje ver, como mucho ×1,5. */
    public static final double SIGNAL_MAX = 1.5;
    /** Distancia (unidades del eje) que dobla la firma que el sensor necesita, más allá de su foco (× SENSOR_RANGE). */
    public static final double SIGNAL_DOUBLING_DISTANCE = 600.0;
    /**
     * Firma del grupo para detectarlo: firma de la nave × (n / referencia)^0,5. Con el número de naves de referencia de
     * su tamaño, la de una nave; 4 veces más naves, el doble de firma.
     */
    public static final double GROUP_SIGNATURE_EXPONENT = 0.5;
    public static final int GROUP_REFERENCE_SMALL = 10;
    public static final int GROUP_REFERENCE_MEDIUM = 5;
    public static final int GROUP_REFERENCE_LARGE = 2;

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

    // ---------- Actividad de la zona: suma de las firmas de grupo de todos los grupos de la zona ----------
    /** Firma a la que la actividad llega al 63 % de su efecto. */
    public static final double ACTIVITY_SCALE = 20000.0;
    /** Puntos de objetivo con la actividad al máximo. */
    public static final double ACTIVITY_TARGET_BONUS = 10.0;
    /** Velocidad extra con la actividad al máximo (+50 %). */
    public static final double ACTIVITY_SPEED_BONUS = 0.5;

    // ---------- Potencia del sensor ----------
    /** Potencia de referencia del sensor: con ella y el ajuste Normal, potencia efectiva ×1. */
    public static final double POWER_REFERENCE = 100.0;
    /** Exponente de la emisión con la potencia: emisión × p (la potencia es el multiplicador de la emisión). */
    public static final double POWER_EMISSION_EXPONENT = 1.0;
    /** Potencia efectiva mínima, para no dividir por 0 la firma necesaria. */
    public static final double POWER_MIN = 0.05;

    // ---------- Velocidad y pérdida (por tick de 5 s) ----------
    /**
     * Frecuencia de onda → fracción del camino al objetivo por tick: frecuencia 3 (sensor de combate) = 12 % por tick,
     * así que tarda unos 7-8 ticks en llegar a Posicionando (40) con un objetivo de 65; el de reconocimiento (6), 3-4.
     */
    public static final double FREQUENCY_SCALE = 0.04;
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

    /** Curva de ajuste: 1 en el óptimo y campana hacia cada lado con su tolerancia (gaussiana). */
    public static double tuning(double value, double optimum, double toleranceBelow, double toleranceAbove) {
        double tolerance = value < optimum ? toleranceBelow : toleranceAbove;
        if (tolerance <= 0) {
            return value == optimum ? 1.0 : 0.0;
        }
        double z = (value - optimum) / tolerance;
        return Math.exp(-0.5 * z * z);
    }

    /** Foco: calidad según la distancia al blanco (unidades del eje). rangeFactor = SENSOR_RANGE. */
    public static double focusMatch(double distance, double focus, double rangeFactor) {
        if (focus < 0) {
            return 0;
        }
        double k = Math.max(0, rangeFactor);
        return tuning(Math.abs(distance), focus, FOCUS_TOLERANCE_NEAR * k, FOCUS_TOLERANCE_FAR * k);
    }

    /**
     * Firma que el sensor necesita a esa distancia: su amplitud modulada en el foco, el doble cada
     * SIGNAL_DOUBLING_DISTANCE más lejos y la mitad cada tanto más cerca. rangeFactor = SENSOR_RANGE (alarga la distancia).
     */
    public static double requiredSignature(double amplitude, double distance, double focus, double rangeFactor) {
        if (amplitude <= 0) {
            return 0;
        }
        double doubling = SIGNAL_DOUBLING_DISTANCE * Math.max(0.01, rangeFactor);
        return amplitude * Math.pow(2, (Math.abs(distance) - focus) / doubling);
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

    /** Frecuencia con la potencia: × p. */
    public static double poweredFrequency(double frequency, double power) {
        return frequency * power;
    }

    /** Amplitud con la potencia: la firma que necesita el sensor ÷ p (la señal sube × √p, con su tope). */
    public static double poweredAmplitude(double amplitude, double power) {
        return amplitude / Math.max(POWER_MIN, power);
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

    /** Naves de referencia del tamaño: con ellas la firma del grupo es la de una nave. */
    public static int groupReference(ShipSize size) {
        if (size == null) {
            return GROUP_REFERENCE_MEDIUM;
        }
        return switch (size) {
            case SMALL -> GROUP_REFERENCE_SMALL;
            case MEDIUM -> GROUP_REFERENCE_MEDIUM;
            case LARGE -> GROUP_REFERENCE_LARGE;
        };
    }

    /** Multiplicador de la firma por el número de naves: (n / referencia)^0,5. Cazas: 1 ×0,32, 10 ×1, 40 ×2. */
    public static double groupSignatureFactor(ShipSize size, int ships) {
        return groupSignatureFactor(size, (double) ships);
    }

    /** Igual, con un número de naves no entero (los grupos de igual valor de la herramienta). */
    public static double groupSignatureFactor(ShipSize size, double ships) {
        if (ships <= 0) {
            return 0;
        }
        return Math.pow(ships / groupReference(size), GROUP_SIGNATURE_EXPONENT);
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

    /** Actividad de la zona, de 0 a casi 1: 1 − e^(−firmas / ACTIVITY_SCALE). */
    public static double activityLevel(double activity) {
        return activity <= 0 ? 0 : 1 - Math.exp(-activity / ACTIVITY_SCALE);
    }

    public static double activityBonus(double activity) {
        return ACTIVITY_TARGET_BONUS * activityLevel(activity);
    }

    public static double activitySpeedFactor(double activity) {
        return 1 + ACTIVITY_SPEED_BONUS * activityLevel(activity);
    }

    // ================= Junta =================

    /**
     * Lo que aporta un observador sobre un blanco: foco (distancia), señal (firma frente a lo que necesita su sensor),
     * su frecuencia (con sus modificadores, sin la señal ni la actividad), sus naves, los puntos de su misión
     * (INTEL_TARGET) y su modo de sensores (calidad).
     */
    public record Observation(double focus, double signal, double frequency, int ships, double missionPoints,
                              double sensorMode) {
        /** Con los sensores activos (modo ×1). */
        public Observation(double focus, double signal, double frequency, int ships, double missionPoints) {
            this(focus, signal, frequency, ships, missionPoints, 1.0);
        }

        public double quality() {
            return focus * signal * sensorMode;
        }

        /** Objetivo que daría él solo (para elegir al mejor), antes del contrapeso. */
        double ownPoints() {
            return (BASE_TARGET + shipsBonus(ships) + missionPoints) * quality();
        }
    }

    /**
     * Lo que ve un sensor de un blanco: junta foco y señal a partir de los datos del sensor y del blanco. Lo usan el
     * motor, la tarjeta de la batalla y la herramienta, para que todos calculen igual.
     */
    public static Observation observe(double distance, double focus, double amplitude, double rangeFactor,
                                      double targetSignature, double frequency, int ships, double missionPoints,
                                      double sensorMode) {
        double required = requiredSignature(amplitude, distance, focus, rangeFactor);
        return new Observation(focusMatch(distance, focus, rangeFactor), signal(targetSignature, required), frequency,
                ships, missionPoints, sensorMode);
    }

    /**
     * Desglose del objetivo y la velocidad de escaneo, para el motor y para la herramienta. bestIndex: posición, en la
     * lista de observaciones, del mejor observador (el que marca objetivo y velocidad); NO_OBSERVER si no hay.
     */
    public record IntelTarget(double base, double shipsBonus, double supportBonus, double missionBonus,
                              double activityBonus, double focus, double signal, double sensorMode,
                              double counterweight, double target, double scanSpeed, int bestIndex) {
        public double points() {
            return base + shipsBonus + supportBonus + missionBonus + activityBonus;
        }

        public double quality() {
            return focus * signal * sensorMode;
        }

        public static final IntelTarget NONE = new IntelTarget(0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, NO_OBSERVER);
    }

    /** IntelTarget.bestIndex cuando ningún observador ve el blanco. */
    public static final int NO_OBSERVER = -1;

    /** Posición del mejor observador (el que más objetivo daría él solo); NO_OBSERVER si la lista está vacía. */
    static int bestIndex(List<Observation> observations) {
        int best = NO_OBSERVER;
        for (int i = 0; i < observations.size(); i++) {
            if (best == NO_OBSERVER || observations.get(i).ownPoints() > observations.get(best).ownPoints() + 1e-12) {
                best = i;
            }
        }
        return best;
    }

    /** Objetivo y velocidad de escaneo de un bando sobre un blanco, con sus observadores y la actividad de su zona. */
    public static IntelTarget target(List<Observation> observations, double activity) {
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
        double activityPts = activityBonus(activity);
        double points = BASE_TARGET + ships + support + best.missionPoints() + activityPts;
        double target = clamp(points * best.quality() - COUNTERWEIGHT);
        double scanSpeed = Math.min(1.0, Math.max(0, best.frequency() * FREQUENCY_SCALE * best.signal()
                * activitySpeedFactor(activity)));
        return new IntelTarget(BASE_TARGET, ships, support, best.missionPoints(), activityPts, best.focus(),
                best.signal(), best.sensorMode(), COUNTERWEIGHT, target, scanSpeed, bestIndex);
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

    /**
     * Delación de una andanada: cada disparo cierra gainPercent % de lo que le falta a la inteligencia del enemigo
     * para llegar al tope. Satura: muchos disparos acercan mucho al tope sin pasarlo, y un disparo suelto apenas
     * delata. Si ya sabía más que el tope, no cambia.
     */
    public static double revealed(double intel, double cap, double gainPercent, long shots) {
        if (intel >= cap || shots <= 0 || gainPercent <= 0) {
            return intel;
        }
        double perShot = Math.min(1.0, gainPercent / 100.0);
        double closed = 1.0 - Math.pow(1.0 - perShot, shots);
        return intel + (cap - intel) * closed;
    }

    static double clamp(double intel) {
        return Math.max(0, Math.min(INTEL_MAX, intel));
    }
}
