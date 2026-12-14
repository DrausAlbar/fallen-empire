package com.microgames.fallenempire.battle.combat;

import java.util.SplittableRandom;

import com.microgames.fallenempire.battle.entities.ShipSize;

/**
 * Información que un bando tiene de cada grupo enemigo (0-100). Funciones puras y constantes PROVISIONALES.
 *
 * Cada turno: retroceso del objetivo (pierde según su tamaño) → decaimiento proporcional → ganancias (pasiva y
 * reconocimiento) → revelado por disparar → límites [suelo, 100].
 * Con decaimiento proporcional, una ganancia pasiva constante g lleva la información a un nivel de reposo g / DECAY:
 * lo pasivo marca ese nivel, el reconocimiento lo supera y luego la información vuelve a bajar hacia él.
 */
public final class InfoFormulas {

    public static final double INFO_FLOOR = 10.0;   // siempre se sabe al menos la zona y el tamaño del grupo
    public static final double INFO_MAX = 100.0;
    public static final double DECAY = 0.15;        // fracción que se pierde cada turno

    // Umbrales de lo que se sabe
    public static final double POSITION_INFO = 30.0;     // nivel 1: posición fijada y número aproximado de naves
    public static final double IDENTIFIED_INFO = 60.0;   // nivel 2: clase identificada
    public static final double EXACT_COUNT_INFO = 75.0;  // número exacto de naves
    public static final double FULL_INFO = 90.0;         // estado de casco y escudo

    /** Disparar delata: el enemigo queda identificado hasta el turno siguiente. */
    public static final double REVEAL_INFO = IDENTIFIED_INFO;

    // Ganancia pasiva: sensores x firma / 100 x ESCALA x FACTOR^distancia
    public static final double PASSIVE_SCALE = 5.0;
    public static final double PASSIVE_DISTANCE_FACTOR = 0.5;

    /** Firma de referencia del reconocimiento en la zona siguiente: firma / (firma + REF). */
    public static final double RECON_SIGNATURE_REF = 20.0;

    // Margen de error del número de naves: ±50 % en 30, ±10 % en 60, exacto en 75
    public static final double COUNT_ERROR_AT_POSITION = 0.5;
    public static final double COUNT_ERROR_AT_IDENTIFIED = 0.1;

    private InfoFormulas() {
    }

    /** Lo que gana por turno un observador sobre un objetivo sin hacer nada especial. */
    public static double passiveGain(double sensors, double signature, int distance) {
        if (sensors <= 0 || signature <= 0) {
            return 0;
        }
        return sensors * signature / 100.0 * PASSIVE_SCALE * Math.pow(PASSIVE_DISTANCE_FACTOR, Math.max(0, distance));
    }

    /** Reconocimiento sobre la zona siguiente: los grupos grandes se ven bien, los cazas apenas. */
    public static double reconNextZoneGain(double baseGain, double signature) {
        if (baseGain <= 0 || signature <= 0) {
            return 0;
        }
        return baseGain * signature / (signature + RECON_SIGNATURE_REF);
    }

    /**
     * Primera vez que se calcula: el nivel de reposo de la ganancia pasiva (lo visto durante la aproximación)
     * más lo que aporte el reconocimiento de este turno.
     */
    public static double initialInfo(double passiveGain, double reconGain) {
        return clamp(Math.max(0, passiveGain) / DECAY + Math.max(0, reconGain));
    }

    /** Un turno: decae y suma lo ganado. */
    public static double nextInfo(double info, double gain) {
        return clamp(info * (1 - DECAY) + Math.max(0, gain));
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
        if (info < POSITION_INFO) {
            return -1;
        }
        if (info >= EXACT_COUNT_INFO) {
            return 0;
        }
        if (info <= IDENTIFIED_INFO) {
            double t = (info - POSITION_INFO) / (IDENTIFIED_INFO - POSITION_INFO);
            return COUNT_ERROR_AT_POSITION + (COUNT_ERROR_AT_IDENTIFIED - COUNT_ERROR_AT_POSITION) * t;
        }
        double t = (info - IDENTIFIED_INFO) / (EXACT_COUNT_INFO - IDENTIFIED_INFO);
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
