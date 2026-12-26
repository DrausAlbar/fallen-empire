package com.microgames.fallenempire.colony.catalog.seed;

import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.microgames.fallenempire.colony.catalog.ConstructionModifierRepository;
import com.microgames.fallenempire.colony.catalog.ConstructionTypeRepository;

/** Catálogo de construcciones inicial: solo si está vacío; después manda la herramienta. Luego, sus variantes y los pasos a terrenos, a los climas nuevos y a dónde van la energía, el agua, los extractores, los edificios de los gaseosos, los cultivos, la industria, el gobierno de distrito y la batería. */
@Configuration
public class ConstructionCatalogSeeder {

    @Bean
    CommandLineRunner seedConstructionCatalog(ConstructionTypeRepository types,
                                              ConstructionModifierRepository modifiers) {
        return args -> {
            ConstructionCatalogBaseline.seed(types);
            ConstructionVariantsBaseline.seed(types, modifiers);
            ConstructionTerrainRedesign.ensure(types, modifiers);
            ConstructionClimateRedesign.ensure(types);
            EnergyWaterPlacement.ensure(types, modifiers);
            ExtractorPlacement.ensure(types, modifiers);
            GasGiantPlacement.ensure(types);
            CultivationPlacement.ensure(types);
            IndustryPlacement.ensure(types);
            OfficeBatteryPlacement.ensure(types);
            PlaceBonuses.ensure(types, modifiers);
            DistrictOfficeLevels.ensure(types);
        };
    }
}
