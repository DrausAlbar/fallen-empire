package com.microgames.fallenempire.colony.rules;

import com.microgames.fallenempire.colony.catalog.ConstructionKind;
import com.microgames.fallenempire.colony.catalog.ConstructionType;
import com.microgames.fallenempire.colony.catalog.DistrictSpecialization;
import com.microgames.fallenempire.colony.catalog.ModifierEffect;

/**
 * Lo que da un gobierno de distrito a los edificios del suyo (docs/diseno-distritos.md 5.5): {@code general}, el % de
 * producción para todos, que crece con su nivel ({@link #general}), y {@value #SPECIALIZED_PERCENT} % más para los de la especialización elegida ({@code null} = ninguna),
 * en lo que ella mejora. Se elige desde el nivel {@link #MIN_LEVEL}: la primera vez, al momento y por {@value #FIRST_CREDITS} créditos; cambiarla es una
 * obra que cuesta los créditos y el tiempo de la mejora a ese nivel. Pura.
 */
public record DistrictBonus(int general, DistrictSpecialization specialization) {

    public static final int MIN_LEVEL = 3;
    public static final int SPECIALIZED_PERCENT = 10;
    /** Créditos de la primera elección. */
    public static final long FIRST_CREDITS = 500;

    public static final DistrictBonus NONE = new DistrictBonus(0, null);

    /** Lo que da un gobierno de distrito a ese nivel, con esa especialización guardada (o vacía). */
    public static DistrictBonus of(ConstructionType office, int level, String specialization) {
        return new DistrictBonus(general(office, level),
                level >= MIN_LEVEL ? DistrictSpecialization.parse(specialization).orElse(null) : null);
    }

    /**
     * % de producción que da a todo su distrito a ese nivel: la mitad del de su ficha a nivel 1 y a partes iguales hasta darlo
     * entero al máximo (20 % con 3 niveles: 10, 15 y 20).
     */
    public static int general(ConstructionType office, int level) {
        int full = office.getDistrictProductionPercent();
        int max = office.getMaxLevel();
        if (level <= 0) {
            return 0;
        }
        return level >= max ? full : (int) Math.round(full * (0.5 + 0.5 * (level - 1) / (max - 1)));
    }

    /** Si en ese edificio se elige la especialización del distrito (a partir del nivel mínimo). */
    public static boolean chosenIn(ConstructionType t) {
        return t.getKind() == ConstructionKind.DISTRICT_OFFICE && t.getMaxLevel() >= MIN_LEVEL;
    }

    /** % que suma a ese edificio en ese efecto. */
    public int percent(ConstructionType t, ModifierEffect effect) {
        return (effect == ModifierEffect.PRODUCTION ? general : 0) + specialized(t, effect);
    }

    /** La parte de la especialización: solo para los edificios que mejora. */
    public int specialized(ConstructionType t, ModifierEffect effect) {
        return specialization != null && specialization.getEffect() == effect
                && DistrictSpecialization.of(t).filter(s -> s == specialization).isPresent() ? SPECIALIZED_PERCENT : 0;
    }

    /** Créditos de cambiar la especialización ya elegida. */
    public static long changeCost(ConstructionType office) {
        return BuildCosts.credits(office, MIN_LEVEL);
    }

    /** Segundos de juego que tarda en cambiarse. */
    public static long changeSeconds(ConstructionType office) {
        return BuildCosts.seconds(office, MIN_LEVEL);
    }
}
