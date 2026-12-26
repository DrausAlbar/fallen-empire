package com.microgames.fallenempire.economy.catalog.seed;

import java.util.List;

import com.microgames.fallenempire.economy.catalog.ProductionBuildingRepository;
import com.microgames.fallenempire.economy.catalog.Resource;
import com.microgames.fallenempire.economy.catalog.ResourceRepository;

/**
 * La mina saca las menas y la cantera, los minerales (25-12-2026, decisión del usuario): el azufre y el grafito, que
 * salían de la mina, pasan a la cantera con el cuarzo. Solo mientras los dos sigan en la mina.
 */
final class QuarryMinerals {

    private static final String MINE = "BLD003";
    private static final String QUARRY = "BLD004";
    private static final String SULFUR = "RES006";
    private static final String GRAPHITE = "RES007";

    private QuarryMinerals() {
    }

    static void ensure(ProductionBuildingRepository buildings, ResourceRepository resources) {
        List<Resource> mined = resources.findAll().stream()
                .filter(r -> r.getCode().equals(SULFUR) || r.getCode().equals(GRAPHITE))
                .filter(r -> r.getExtractionBuilding() != null
                        && buildings.findByCode(MINE).map(b -> b.getId().equals(r.getExtractionBuilding().getId()))
                                .orElse(false))
                .toList();
        if (mined.size() < 2) {
            return;
        }
        buildings.findByCode(QUARRY).ifPresent(quarry -> mined.forEach(r -> {
            r.setExtractionBuilding(quarry);
            resources.save(r);
        }));
    }
}
