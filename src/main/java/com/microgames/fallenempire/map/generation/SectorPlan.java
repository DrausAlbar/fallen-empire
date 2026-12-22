package com.microgames.fallenempire.map.generation;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;

import com.microgames.fallenempire.map.catalog.GalaxyTemplate;
import com.microgames.fallenempire.map.catalog.PlaceCatalog;
import com.microgames.fallenempire.map.catalog.PlaceOdds;
import com.microgames.fallenempire.map.catalog.SectorRole;
import com.microgames.fallenempire.map.catalog.SectorType;
import com.microgames.fallenempire.map.generation.Work.SectorSpec;

/**
 * Qué sectores tiene la galaxia, según su plantilla: uno inicial por jugador, el núcleo imperial, las zonas de facción
 * y los neutrales (cuántos, al azar entre el mínimo y el máximo; su tipo, de la mezcla de la plantilla). Los especiales
 * usan el primer tipo de su papel.
 */
final class SectorPlan {

    private SectorPlan() {
    }

    /** Sectores en este orden: iniciales, núcleo, zonas de facción, neutrales. */
    static List<SectorSpec> plan(PlaceCatalog c, GalaxyTemplate g, int players, Random rng) {
        List<SectorSpec> out = new ArrayList<>();
        String start = typeOf(c, SectorRole.PLAYER_START);
        for (int i = 0; i < players; i++) {
            out.add(new SectorSpec(SectorRole.PLAYER_START, start, 0));
        }
        if (g.isImperialCore()) {
            out.add(new SectorSpec(SectorRole.IMPERIAL_CORE, typeOf(c, SectorRole.IMPERIAL_CORE), 0));
        }
        String faction = typeOf(c, SectorRole.FACTION_ZONE);
        for (int z = 1; z <= g.getFactionZones(); z++) {
            out.add(new SectorSpec(SectorRole.FACTION_ZONE, faction, z));
        }
        int neutrals = Picks.between(g.getMinNeutralSectors(), g.getMaxNeutralSectors(), rng);
        Map<String, Double> mix = PlaceOdds.neutralSectors(c, g.getCode());
        String fallback = typeOf(c, SectorRole.NORMAL);
        for (int i = 0; i < neutrals; i++) {
            String type = mix.isEmpty() ? fallback : Picks.pick(mix, rng);
            if (type != null) {
                out.add(new SectorSpec(SectorRole.NORMAL, type, 0));
            }
        }
        return out;
    }

    /** Primer tipo de sector con ese papel (por código); el primero de todos si ninguno lo tiene. */
    static String typeOf(PlaceCatalog c, SectorRole role) {
        return c.sectors().stream().filter(s -> s.getRole() == role).map(SectorType::getCode).findFirst()
                .orElse(c.sectors().isEmpty() ? null : c.sectors().get(0).getCode());
    }
}
