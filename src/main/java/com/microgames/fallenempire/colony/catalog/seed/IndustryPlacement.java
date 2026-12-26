package com.microgames.fallenempire.colony.catalog.seed;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import com.microgames.fallenempire.colony.catalog.ConstructionType;
import com.microgames.fallenempire.colony.catalog.ConstructionTypeRepository;

/**
 * Pasa un catálogo de construcciones ya cargado a dónde va la industria desde el 25-12-2026 (docs/diseno-distritos.md
 * 5.1): ninguna en las capas de nubes; la pesada, solo en distritos naturales; la ligera, también en el orbital. Una sola
 * vez: mientras la ligera siga sin poder ir en el orbital.
 */
final class IndustryPlacement {

    /** Industria ligera del borrador (alimentaria, electrónica y civil) y su edificio de producción. */
    private static final String[][] LIGHT_INDUSTRY = {{"CON15", "BLD011"}, {"CON17", "BLD013"}, {"CON21", "BLD017"}};
    /** Terrenos de la industria pesada antes del cambio: con las capas de nubes, y en tres fábricas también el orbital. */
    private static final Set<String> OLD_HEAVY = Set.of("TER01", "TER04", "TER05", "TER06", "TER07", "TER11", "TER14");
    private static final Set<String> OLD_HEAVY_ORBITAL = Stream.concat(OLD_HEAVY.stream(),
            Stream.of(ConstructionType.ORBITAL)).collect(Collectors.toUnmodifiableSet());

    private IndustryPlacement() {
    }

    static void ensure(ConstructionTypeRepository types) {
        List<ConstructionType> light = light(types);
        if (light.isEmpty() || !light.stream().allMatch(t -> t.getDistricts().equals(ConstructionCatalogBaseline.ANY))) {
            return;
        }
        types.findAll().stream().filter(IndustryPlacement::oldHeavy).forEach(t -> {
            t.setDistricts(ConstructionCatalogBaseline.HEAVY);
            types.save(t);
        });
        noLightInClouds(types);
        light(types).forEach(t -> {
            t.setDistricts(ConstructionCatalogBaseline.ANY_ORBITAL);
            types.save(t);
        });
    }

    /** La ligera va en cualquier distrito, así que las capas de nubes se le excluyen. */
    static void noLightInClouds(ConstructionTypeRepository types) {
        light(types).forEach(t -> {
            ConstructionVariantsBaseline.exclude(t, ConstructionVariantsBaseline.DENSE_ATMOSPHERE);
            types.save(t);
        });
    }

    private static List<ConstructionType> light(ConstructionTypeRepository types) {
        return Stream.of(LIGHT_INDUSTRY).map(l -> ConstructionVariantsBaseline.draft(types, l[0], l[1]))
                .flatMap(Optional::stream).toList();
    }

    private static boolean oldHeavy(ConstructionType t) {
        Set<String> districts = Set.copyOf(t.districtCodes());
        return districts.equals(OLD_HEAVY) || districts.equals(OLD_HEAVY_ORBITAL);
    }
}
