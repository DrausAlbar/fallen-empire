package com.microgames.fallenempire.battle.combat;

import java.util.SplittableRandom;

import com.microgames.fallenempire.battle.entities.ShipSize;

/**
 * Información que un bando tiene de cada grupo enemigo (0-100). Funciones puras y constantes PROVISIONALES.
 *
 * Toda batalla empieza en el suelo. Cada turno: retroceso del objetivo (pierde según su tamaño) → se acerca una
 * fracción (APPROACH_RATE) a su tope, subiendo o bajando → suma del reconocimiento → revelado por disparar →
 * límites [suelo, 100]. El tope es lo que permite ver el mejor observador del bando (potencia de sus sensores,
 * caída por zona de su tipo de sensores, detectabilidad del objetivo y distancia); el reconocimiento lo sube a 100.
 * Cuanto más cerca, más alto el tope y más rápido se gana; lejos del tope por arriba, la información decae hacia él.
 */
public final class InfoFormulas {

    public static final double INFO_FLOOR = 10.0;   // siempre se sabe al menos la zona y el tamaño del grupo
    public static final double INFO_MAX = 100.0;
    public static final double APPROACH_RATE = 0.2; // fracción de la diferencia con el tope que se recorre cada turno
    // De cerca la información cambia más rápido: fracción por turno según la distancia del observador más cercano.
    public static final double APPROACH_RATE_SAME_ZONE = 0.45;
    public static final double APPROACH_RATE_ADJACENT = 0.3;

    // Umbrales de lo que se sabe. Bajo POSITION_INFO, solo contacto: la zona y el tamaño del grupo.
    public static final double POSITION_INFO = 30.0;     // nivel 1: posición fijada y clase de nave
    public static final double IDENTIFIED_INFO = 60.0;   // nivel 2: identificado, número de naves (aproximado)
    public static final double STATUS_INFO = 75.0;       // estado: número exacto, casco y escudo
    public static final double FULL_INFO = 90.0;         // información completa: enfriamiento de sus armas

    // Tope pasivo: potencia de sensores x detectabilidad x caída^distancia. La detectabilidad comprime la firma de la
    // clase, (firma / 100)^EXPONENTE: un acorazado (100) se ve 1,4 veces mejor que un caza ligero (10), no 10 veces.
    public static final double DETECTABILITY_EXPONENT = 0.15;
    public static final double REFERENCE_SIGNATURE = 100.0;

    // Margen de error del número de naves: ±20 % al identificarlo (60), se estrecha hasta exacto en el estado (75)
    public static final double COUNT_ERROR_AT_IDENTIFIED = 0.2;

    private InfoFormulas() {
    }

    /** Lo fácil que es detectar una clase según su firma: (firma / 100)^DETECTABILITY_EXPONENT. */
    public static double detectability(double classSignature) {
        if (classSignature <= 0) {
            return 0;
        }
        return Math.pow(classSignature / REFERENCE_SIGNATURE, DETECTABILITY_EXPONENT);
    }

    /**
     * Tope de información que un observador permite sobre un objetivo: potencia x detectabilidad x caída^distancia x
     * multiplicador de firma (tránsito, reconocimiento, artillería...: firma efectiva / firma de la clase, sin
     * comprimir), entre el suelo y 100.
     */
    public static double passiveCap(double sensors, double falloff, double classSignature, double signatureMultiplier,
                                    int distance) {
        if (sensors <= 0) {
            return INFO_FLOOR;
        }
        return clamp(sensors * detectability(classSignature) * Math.max(0, signatureMultiplier)
                * Math.pow(Math.max(0, falloff), Math.max(0, distance)));
    }

    /** Eficacia del reconocimiento según cuántos cazas lo hacen: 1 - e^(-n / RECON_SHIPS_SCALE). */
    public static final double RECON_SHIPS_SCALE = 8.0;
    /** Más cazas, más fáciles de ver: el sigilo de la orden se multiplica por (n / 10)^0,3. */
    public static final double RECON_DETECTION_REFERENCE_SHIPS = 10.0;
    public static final double RECON_DETECTION_EXPONENT = 0.3;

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

    /** Cuánto más se le ve a un grupo de reconocimiento por ser grande: 5 naves x0,81, 10 x1, 20 x1,23. */
    public static double reconDetectionScale(int ships) {
        if (ships <= 0) {
            return 0;
        }
        return Math.pow(ships / RECON_DETECTION_REFERENCE_SHIPS, RECON_DETECTION_EXPONENT);
    }

    /** Lo que suma el reconocimiento en la segunda zona por delante: esta fracción de lo de la siguiente. */
    public static final double RECON_FAR_ZONE_FACTOR = 0.5;

    /** Reconocimiento sobre la zona siguiente: escala con la detectabilidad del objetivo. */
    public static double reconNextZoneGain(double baseGain, double classSignature) {
        if (baseGain <= 0) {
            return 0;
        }
        return baseGain * detectability(classSignature);
    }

    /** Un turno: se acerca una fracción a su tope (subiendo o bajando) y suma lo que aporte el reconocimiento. */
    public static double nextInfo(double info, double cap, double bonus) {
        return nextInfo(info, cap, bonus, APPROACH_RATE);
    }

    public static double nextInfo(double info, double cap, double bonus, double rate) {
        double current = clamp(info);
        return clamp(current + rate * (clamp(cap) - current) + Math.max(0, bonus));
    }

    /**
     * Rapidez con la que la información se acerca a su tope, según la distancia del observador activo más cercano:
     * 45 % en la misma zona, 30 % a 1 zona y 20 % más lejos (o sin observadores).
     */
    public static double approachRate(int closestDistance) {
        if (closestDistance == 0) {
            return APPROACH_RATE_SAME_ZONE;
        }
        if (closestDistance == 1) {
            return APPROACH_RATE_ADJACENT;
        }
        return APPROACH_RATE;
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
        if (info < IDENTIFIED_INFO - 1e-9) {
            return -1;
        }
        if (info >= STATUS_INFO) {
            return 0;
        }
        double t = (info - IDENTIFIED_INFO) / (STATUS_INFO - IDENTIFIED_INFO);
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
