package com.microgames.fallenempire.colony.catalog.seed;

import java.util.List;
import java.util.Optional;

import com.microgames.fallenempire.colony.catalog.ConstructionModifier;
import com.microgames.fallenempire.colony.catalog.ConstructionModifierRepository;
import com.microgames.fallenempire.colony.catalog.ConstructionTypeRepository;
import com.microgames.fallenempire.colony.catalog.ModifierEffect;

/**
 * Bonificaciones de los climas, las características y los terrenos (26-12-2026, decisión del usuario;
 * docs/diseno-distritos.md 5.2): qué edificios rinden más o menos en cada uno. Un clima suele dar ±10 % y una
 * característica o un terreno, ±20 %; los de un mismo distrito se suman. Sin bonificación: atmósfera densa, llanura,
 * asteroides, capas de nubes y actividad geotérmica, que solo permite la planta geotérmica.
 */
final class PlaceBonuses {

    /** Lo que cambia un lugar: el edificio del borrador (código y edificio de producción), qué efecto y cuánto (%). */
    record Bonus(String code, String building, ModifierEffect effect, String place, int percent) {
    }

    /** Bonificaciones de la granja en el borrador anterior. */
    static final int OLD_ARID_FARMING = -30;
    static final int OLD_FERTILE_FARMING = 50;

    private static final String TEMPERATE = "ZON01";
    private static final String SCORCHING = "ZON13";
    private static final String TROPICAL = "ZON15";
    private static final String TOXIC = "ZON17";
    private static final String HILLS = "TER02";
    private static final String MOUNTAIN = "TER03";
    private static final String BASIN = "TER04";
    private static final String FOREST = "TER08";
    private static final String ARCHIPELAGO = "TER09";
    private static final String SWAMP = "TER10";
    private static final String DUNES = "TER11";
    private static final String ICE_CAP = "TER12";
    private static final String CRATER = "TER14";

    private static final String FARM = "CON10";

    static final List<Bonus> ALL = List.of(
            farm(TROPICAL, 10),
            farm(ConstructionVariantsBaseline.ARID, -20),
            farm(ConstructionVariantsBaseline.FERTILE_SOIL, 20),
            farm(ConstructionVariantsBaseline.EXPOSED, -20),
            farm(FOREST, 20),

            solar(ConstructionVariantsBaseline.ARID, 20),
            solar(ConstructionVariantsBaseline.EXPOSED, 20),
            solar(ConstructionVariantsBaseline.AIRLESS, 10),
            solar(ConstructionVariantsBaseline.FROZEN, -10),
            solar(ConstructionVariantsBaseline.GLACIAL, -20),
            geothermal(SCORCHING, 10),
            geothermal(ConstructionVariantsBaseline.VOLCANIC_FIELD, 20),
            geothermal(ConstructionVariantsBaseline.GEYSERS, 20),

            production(ConstructionVariantsBaseline.DEICER_CODE, ConstructionVariantsBaseline.WATER_BUILDING,
                    ConstructionVariantsBaseline.FROZEN, 10),
            production(ConstructionVariantsBaseline.DEICER_CODE, ConstructionVariantsBaseline.WATER_BUILDING,
                    ConstructionVariantsBaseline.GLACIAL, 20),
            production(ConstructionVariantsBaseline.DEICER_CODE, ConstructionVariantsBaseline.WATER_BUILDING,
                    ICE_CAP, 20),
            production(ConstructionVariantsBaseline.DESALINATION_CODE, ConstructionVariantsBaseline.WATER_BUILDING,
                    ARCHIPELAGO, 20),
            production("CON29", ConstructionCatalogBaseline.ATMOSPHERIC_BUILDING, TEMPERATE, 10),

            production("CON07", ConstructionVariantsBaseline.MINE_BUILDING, MOUNTAIN, 20),
            production("CON07", ConstructionVariantsBaseline.MINE_BUILDING, CRATER, 20),
            production("CON07", ConstructionVariantsBaseline.MINE_BUILDING, ConstructionVariantsBaseline.UNSTABLE, 10),
            production("CON08", ConstructionVariantsBaseline.QUARRY_BUILDING, HILLS, 20),
            production("CON08", ConstructionVariantsBaseline.QUARRY_BUILDING, DUNES, 20),
            production("CON08", ConstructionVariantsBaseline.QUARRY_BUILDING, ConstructionVariantsBaseline.UNSTABLE, 10),
            production("CON09", ConstructionVariantsBaseline.GAS_BUILDING, TOXIC, 10),
            production("CON09", ConstructionVariantsBaseline.GAS_BUILDING, BASIN, 20),
            production("CON09", ConstructionVariantsBaseline.GAS_BUILDING, SWAMP, 20),

            production("CON12", "BLD008", TOXIC, 10),
            production("CON13", "BLD009", ConstructionVariantsBaseline.AIRLESS, 10),
            production("CON15", "BLD011", ConstructionVariantsBaseline.COAST, 10),
            production("CON20", "BLD016", ConstructionVariantsBaseline.IRRADIATED, 10));

    private PlaceBonuses() {
    }

    /** Pone las que falten, solo en los edificios del borrador; no cambia las que ya haya. */
    static void seed(ConstructionTypeRepository types, ConstructionModifierRepository modifiers) {
        for (Bonus b : ALL) {
            ConstructionVariantsBaseline.draft(types, b.code(), b.building()).ifPresent(t ->
                    ConstructionVariantsBaseline.modifier(modifiers, t.getCode(), b.place(), b.effect(), b.percent()));
        }
    }

    /**
     * Pasa un catálogo ya cargado, una sola vez: mientras la granja siga con el +{@value #OLD_FERTILE_FARMING} % del
     * suelo fértil del borrador anterior, que se cambia lo último.
     */
    static void ensure(ConstructionTypeRepository types, ConstructionModifierRepository modifiers) {
        Optional<ConstructionModifier> fertile = farmModifier(types, modifiers,
                ConstructionVariantsBaseline.FERTILE_SOIL, OLD_FERTILE_FARMING);
        if (fertile.isEmpty()) {
            return;
        }
        farmModifier(types, modifiers, ConstructionVariantsBaseline.ARID, OLD_ARID_FARMING)
                .ifPresent(m -> change(modifiers, m));
        seed(types, modifiers);
        change(modifiers, fertile.get());
    }

    /** El modificador de la granja en ese lugar, si sigue con ese porcentaje. */
    private static Optional<ConstructionModifier> farmModifier(ConstructionTypeRepository types,
                                                               ConstructionModifierRepository modifiers, String place,
                                                               int percent) {
        return ConstructionVariantsBaseline.draft(types, FARM, ConstructionCatalogBaseline.FARM_BUILDING).stream()
                .flatMap(t -> modifiers.findByConstructionCode(t.getCode()).stream())
                .filter(m -> m.getZoneCode().equals(place) && m.getEffect() == ModifierEffect.PRODUCTION
                        && m.getPercent() == percent)
                .findFirst();
    }

    private static void change(ConstructionModifierRepository modifiers, ConstructionModifier m) {
        ALL.stream().filter(b -> b.code().equals(m.getConstructionCode()) && b.place().equals(m.getZoneCode())
                && b.effect() == m.getEffect()).findFirst().ifPresent(b -> {
                    m.setPercent(b.percent());
                    modifiers.save(m);
                });
    }

    // ---------- Piezas ----------

    private static Bonus farm(String place, int percent) {
        return production(FARM, ConstructionCatalogBaseline.FARM_BUILDING, place, percent);
    }

    private static Bonus solar(String place, int percent) {
        return new Bonus("CON06", ConstructionVariantsBaseline.POWER_BUILDING, ModifierEffect.ENERGY, place, percent);
    }

    private static Bonus geothermal(String place, int percent) {
        return new Bonus(ConstructionVariantsBaseline.GEOTHERMAL_CODE, ConstructionVariantsBaseline.POWER_BUILDING,
                ModifierEffect.ENERGY, place, percent);
    }

    private static Bonus production(String code, String building, String place, int percent) {
        return new Bonus(code, building, ModifierEffect.PRODUCTION, place, percent);
    }
}
