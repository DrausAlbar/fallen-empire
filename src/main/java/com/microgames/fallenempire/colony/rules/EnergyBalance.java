package com.microgames.fallenempire.colony.rules;

import java.util.List;

/**
 * Balance de energía de una colonia (docs/plan-colonias.md 6.3): las plantas generan (por nivel, con el factor solar
 * de la estrella, lo que sumen las zonas de su distrito y sus espacios de trabajo cubiertos), el centro de gobierno y la geotérmica generan sin depender del sol y los demás edificios consumen. La energía no se transporta: lo que sobra carga la reserva de
 * emergencia y lo que falta sale de ella ({@code reserve}: lo que tiene guardado). Si tampoco llega, la producción de la
 * colonia rinde en proporción (paso 4.5).
 */
public record EnergyBalance(int produced, int consumed, double reserve) {

    /** Sin reserva. */
    public EnergyBalance(int produced, int consumed) {
        this(produced, consumed, 0);
    }


    /**
     * Energía por nivel de un edificio, su nivel, si lo que genera depende del sol (las plantas; no el gobierno ni la
     * geotérmica), el porcentaje que suman o restan a lo que genera las zonas de su distrito ({@link ZoneModifiers}) y su especialización
     * ({@link DistrictBonus}) y
     * la parte cubierta de sus espacios de trabajo: sin trabajadores una planta no genera (0 a 1).
     */
    public record Source(int energyPerLevel, int level, boolean solar, int zonePercent, double staffing) {

        public Source(int energyPerLevel, int level, boolean solar, int zonePercent) {
            this(energyPerLevel, level, solar, zonePercent, 1);
        }

        public Source(int energyPerLevel, int level, boolean solar) {
            this(energyPerLevel, level, solar, 0);
        }

        public Source(int energyPerLevel, int level) {
            this(energyPerLevel, level, true);
        }

        /** La energía que da (positiva) o gasta (negativa) el edificio, con ese factor solar. */
        public int net(int solarPercent) {
            int e = energyPerLevel * level;
            if (e <= 0) {
                return e;
            }
            int zoned = e * Math.max(0, 100 + zonePercent) / 100;
            int full = solar ? zoned * solarPercent / 100 : zoned;
            return (int) Math.floor(full * staffing + ROUNDING);
        }
    }

    /** Para que 2/3 + 1/3 de una planta no pierda una unidad por los decimales. */
    private static final double ROUNDING = 1e-9;

    public static EnergyBalance of(List<Source> buildings, int solarPercent) {
        int produced = 0;
        int consumed = 0;
        for (Source s : buildings) {
            int net = s.net(solarPercent);
            produced += Math.max(0, net);
            consumed += Math.max(0, -net);
        }
        return new EnergyBalance(produced, consumed);
    }

    public EnergyBalance withReserve(double stored) {
        return new EnergyBalance(produced, consumed, stored);
    }

    /** Lo que producen menos lo que gastan los edificios, sin la reserva. */
    public int net() {
        return produced - consumed;
    }

    /** Lo que saldrá de la reserva en este turno. */
    public double fromReserve() {
        return Math.min(reserve, Math.max(0, consumed - produced));
    }

    /** Fracción de la demanda cubierta con la reserva (1 si sobra o no hay demanda). */
    public double coverage() {
        return consumed == 0 ? 1.0 : Math.min(1.0, (produced + fromReserve()) / consumed);
    }
}