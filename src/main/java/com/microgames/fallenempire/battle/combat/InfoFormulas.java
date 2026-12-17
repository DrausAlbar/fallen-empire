package com.microgames.fallenempire.battle.combat;

import java.util.SplittableRandom;

import com.microgames.fallenempire.battle.entities.ShipSize;

/**
 * Información que un bando tiene de cada grupo enemigo (0-100). Funciones puras y constantes PROVISIONALES.
 *
 * Toda batalla empieza en el suelo. Cada turno la información gana y pierde a la vez, según
 *   I' = I + G × (1 - (I / 100)^2) - P × I, entre el suelo y 100
 * (nextInfo la aplica de forma estable: se acerca al equilibrio a la velocidad P + G / 100).
 * G (ganancia) la dan los sensores del mejor observador activo del bando: potencia × factor de onda (firma del blanco
 * frente al tipo de onda del sensor) × alcance^distancia × cercanía, más lo que sume el reconocimiento. P (pérdida)
 * es el 20 % por turno, con sus modificadores (INFO_LOSS). El freno (1 - (I/100)^2) hace que nunca se llegue a 100:
 * si nada cambia, la información se equilibra donde la ganancia iguala a la pérdida (equilibrium). Retroceder y
 * disparar son pulsos aparte (afterRetreat, CombatEngine.reveal).
 */
public final class InfoFormulas {

    public static final double INFO_FLOOR = 10.0;   // siempre se sabe al menos la zona y el tamaño del grupo
    public static final double INFO_MAX = 100.0;
    // Ganancia y pérdida por turno
    public static final double INFO_LOSS_RATE = 0.20;          // pérdida base: fracción de lo que se sabe
    public static final double GAIN_SCALE = 0.2;               // ganancia por punto de potencia de los sensores
    public static final double GAIN_BRAKE_EXPONENT = 2.0;      // freno: G × (1 - (I/100)^2)
    // Cercanía: de cerca se gana más deprisa (como el antiguo ritmo de aproximación: 35 %, 22 % y 15 %).
    public static final double PROXIMITY_GAIN_SAME_ZONE = 7.0 / 3.0;
    public static final double PROXIMITY_GAIN_ADJACENT = 1.47;

    // Bajo STEALTH_INFO el grupo es furtivo: no sale en el mapa (si ya se le vio, queda su último contacto).
    public static final double STEALTH_INFO = 15.0;
    // Umbrales de lo que se sabe. Bajo POSITION_INFO, solo contacto: la zona y el tamaño del grupo.
    public static final double POSITION_INFO = 30.0;     // nivel 1: posición fijada, número de naves (aproximado)
    public static final double IDENTIFIED_INFO = 60.0;   // nivel 2: identificado, clase de nave
    public static final double STATUS_INFO = 75.0;       // estado: número exacto, casco y escudo
    public static final double FULL_INFO = 90.0;         // información completa: enfriamiento de sus armas

    // Margen de error del número de naves: ±20 % al fijar la posición (30), se estrecha hasta exacto en el estado (75)
    public static final double COUNT_ERROR_AT_IDENTIFIED = 0.2;

    private InfoFormulas() {
    }

    /**
     * Factor de onda (0-1): lo bien que un tipo de onda ve una firma. 4/3 / (1 + onda / (3 × firma)), como mucho 1:
     * con la firma igual a la onda, 1; con la mitad, 0,8; con un cuarto, 0,57. Una onda corta lo ve todo; una
     * profunda, solo las naves grandes.
     */
    public static double waveFactor(double wavelength, double signature) {
        if (signature <= 0) {
            return 0;
        }
        if (wavelength <= 0) {
            return 1;
        }
        return Math.min(1.0, (4.0 / 3.0) / (1.0 + wavelength / (3.0 * signature)));
    }

    /** Multiplicador de la ganancia por cercanía: misma zona ×7/3, a 1 zona ×1,47, más lejos ×1. */
    public static double proximityGain(int distance) {
        if (distance == 0) {
            return PROXIMITY_GAIN_SAME_ZONE;
        }
        if (distance == 1) {
            return PROXIMITY_GAIN_ADJACENT;
        }
        return 1.0;
    }

    /** Número de naves de referencia del observador: con 5 naves su ganancia es la de sus sensores (×1). */
    public static final int OBSERVER_REFERENCE_SHIPS = 5;
    /** Lo rápido que se apaga la ventaja de tener más naves observando (naves). */
    public static final double OBSERVER_SHIPS_SCALE = 3.0;
    /** Lo que suma cada observador después del mejor: el 15 %, luego la mitad (7,5 %), etc. */
    public static final double OBSERVER_SUPPORT_SHARE = 0.15;

    /**
     * Ventaja del número de naves del grupo observador: 1 + (1 - e^(-(n-1)/3)), normalizada a 5 naves. Arranca fuerte
     * y se apaga deprisa: 1 nave ×0,58, 2 ×0,74, 3 ×0,86, 5 ×1, 10 ×1,12 y nunca más de ×1,15 (×1,152). La red de mando
     * (capital) no depende del número de naves: commandNetwork → ×1.
     */
    /** Clase cuyos sensores no dependen del número de naves (la capital: es una sola nave al mando de la flota). */
    public static final String COMMAND_SHIP_CODE = "CAPITAL";

    public static double observerShipsFactor(int ships, boolean commandNetwork) {
        if (commandNetwork) {
            return 1.0;
        }
        return rawShipsFactor(ships) / rawShipsFactor(OBSERVER_REFERENCE_SHIPS);
    }

    private static double rawShipsFactor(int ships) {
        return 2 - Math.exp(-(Math.max(1, ships) - 1) / OBSERVER_SHIPS_SCALE);
    }

    /**
     * Ganancia del bando con varios observadores: el mejor cuenta entero y cada uno de los siguientes, de mayor a
     * menor, suma una parte cada vez menor de la suya (15 %, 7,5 %, 3,75 %...). Ayuda tener varios, sobre todo si ven
     * distinto, pero muchos grupos iguales apenas añaden.
     */
    public static double combinedGain(java.util.List<Double> gains) {
        java.util.List<Double> sorted = new java.util.ArrayList<>(gains);
        sorted.sort(java.util.Comparator.reverseOrder());
        double total = 0;
        double share = 1.0;
        for (int i = 0; i < sorted.size(); i++) {
            total += sorted.get(i) * share;
            share = i == 0 ? OBSERVER_SUPPORT_SHARE : share / 2;
        }
        return total;
    }

    /**
     * Ganancia por turno de un observador sobre un objetivo: 0,2 × potencia × factor de onda × alcance^distancia ×
     * cercanía. signature es la firma efectiva del objetivo (con sus modificadores).
     */
    public static double passiveGain(double power, double falloff, double wavelength, double signature, int distance) {
        if (power <= 0) {
            return 0;
        }
        return GAIN_SCALE * power * waveFactor(wavelength, signature)
                * Math.pow(Math.max(0, falloff), Math.max(0, distance)) * proximityGain(distance);
    }

    /** Eficacia del reconocimiento según cuántos cazas lo hacen: 1 - e^(-n / RECON_SHIPS_SCALE). */
    public static final double RECON_SHIPS_SCALE = 8.0;
    /**
     * Firma del grupo para detectarlo: firma de la nave × (n / referencia)^GROUP_SIGNATURE_EXPONENT. Con el número de
     * naves de referencia de su tamaño, la de una nave; con menos se esconde mejor y con más se le ve más (4 veces más
     * naves, el doble de firma). Solo para la detección: para acertar cuenta la firma de la nave.
     */
    public static final double GROUP_SIGNATURE_EXPONENT = 0.5;
    public static final int GROUP_REFERENCE_SMALL = 10;
    public static final int GROUP_REFERENCE_MEDIUM = 5;
    public static final int GROUP_REFERENCE_LARGE = 2;

    /**
     * Eficacia de un reconocimiento hecho por n naves (0 a 1): crece deprisa al principio y se aplana. Una nave sola
     * apenas sirve (12 %), 5 dan un 46 %, 10 un 71 % y 20 un 92 %. Multiplica lo que suma y el tope al que llega.
     */
    public static double reconEfficiency(int ships) {
        if (ships <= 0) {
            return 0;
        }
        return 1 - Math.exp(-ships / RECON_SHIPS_SCALE);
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

    /**
     * Multiplicador de la firma por el número de naves del grupo: (n / referencia)^0,5. Cazas (referencia 10): 1 nave
     * ×0,32, 5 ×0,71, 10 ×1, 20 ×1,41, 40 ×2.
     */
    public static double groupSignatureFactor(ShipSize size, int ships) {
        if (ships <= 0) {
            return 0;
        }
        return Math.pow((double) ships / groupReference(size), GROUP_SIGNATURE_EXPONENT);
    }

    /** Lo que suma el reconocimiento en la segunda zona por delante: esta fracción de lo de la siguiente. */
    public static final double RECON_FAR_ZONE_FACTOR = 0.5;

    /** Reconocimiento sobre la zona siguiente: escala con el factor de onda del grupo que lo hace. */
    public static double reconNextZoneGain(double baseGain, double wavelength, double signature) {
        if (baseGain <= 0) {
            return 0;
        }
        return baseGain * waveFactor(wavelength, signature);
    }

    /**
     * Un turno: la información se acerca a su equilibrio (equilibrium) a la velocidad pérdida + ganancia / 100 (como
     * mucho, todo el camino). Es la forma estable de I' = I + G × (1 - (I/100)²) - P × I: mismo equilibrio y más
     * deprisa cuanto más potentes los sensores, sin oscilar con ganancias grandes.
     */
    public static double nextInfo(double info, double gain, double lossRate) {
        double current = clamp(info);
        double target = equilibrium(gain, lossRate);
        double speed = Math.min(1.0, Math.max(0, lossRate) + Math.max(0, gain) / INFO_MAX);
        return clamp(current + speed * (target - current));
    }

    /**
     * Información en la que se equilibra un objetivo con esa ganancia y esa pérdida si nada cambia: 100 × x, con
     * r (1 - x²) = x y r = G / (100 × P). Relación r de cada nivel: 0,15 furtivo, 0,33 posición fijada, 0,94
     * identificado, 1,7 estado, 4,7 información completa.
     */
    public static double equilibrium(double gain, double lossRate) {
        if (gain <= 0) {
            return INFO_FLOOR;
        }
        if (lossRate <= 0) {
            return INFO_MAX;
        }
        double r = gain / (INFO_MAX * lossRate);
        double x = (-1 + Math.sqrt(1 + 4 * r * r)) / (2 * r);
        return clamp(INFO_MAX * x);
    }

    /** El objetivo retrocede 'zones' zonas hacia su lado: se pierde información según su tamaño. Avanzar no resta. */
    public static double afterRetreat(double info, ShipSize size, int zones) {
        if (zones <= 0) {
            return info;
        }
        return clamp(info * Math.pow(retention(size), zones));
    }

    /** Fracción de la información que se conserva por cada zona que retrocede el objetivo. */
    public static double retention(ShipSize size) {
        if (size == null) {
            return retention(ShipSize.MEDIUM);
        }
        return switch (size) {
            case SMALL -> 0.4;
            case MEDIUM -> 0.7;
            case LARGE -> 0.9;
        };
    }

    /** Nivel de visibilidad que usan las armas (minVisibility): 0 solo contacto, 1 posición, 2 identificado. */
    public static int level(double info) {
        if (info >= IDENTIFIED_INFO - 1e-9) {
            return 2;
        }
        if (info >= POSITION_INFO - 1e-9) {
            return 1;
        }
        return 0;
    }

    /** Margen de error relativo del número de naves; -1 si con esa información todavía no se conoce. */
    public static double countError(double info) {
        if (info < POSITION_INFO - 1e-9) {
            return -1;
        }
        if (info >= STATUS_INFO) {
            return 0;
        }
        double t = (info - POSITION_INFO) / (STATUS_INFO - POSITION_INFO);
        return COUNT_ERROR_AT_IDENTIFIED * (1 - t);
    }

    /**
     * Rango mostrado del número de naves; null si no se conoce. El rango contiene siempre el valor real,
     * pero NO está centrado en él: 'offset' (0-1, fijo por observador y grupo) decide cuánto cae por debajo.
     */
    public static int[] countRange(int ships, double info, double offset) {
        double error = countError(info);
        if (error < 0) {
            return null;
        }
        double width = 2 * error * ships;
        double u = Math.max(0, Math.min(1, offset));
        int low = Math.max(1, (int) Math.floor(ships - width * u + 1e-9));
        int high = Math.max(low, (int) Math.ceil(ships + width * (1 - u) - 1e-9));
        return new int[] { Math.min(low, ships), Math.max(high, ships) };
    }

    /** Número en [0,1) fijo para una batalla, un observador y un grupo: así el rango no cambia de un turno a otro. */
    public static double stableOffset(long battleSeed, long observerSideId, long targetStackId) {
        long mix = battleSeed ^ (observerSideId * 0x9E3779B97F4A7C15L) ^ (targetStackId * 0xC2B2AE3D27D4EB4FL);
        return new SplittableRandom(mix).nextDouble();
    }

    static double clamp(double info) {
        return Math.max(INFO_FLOOR, Math.min(INFO_MAX, info));
    }
}
