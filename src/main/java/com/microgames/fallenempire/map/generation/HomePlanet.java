package com.microgames.fallenempire.map.generation;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import com.microgames.fallenempire.economy.catalog.Resource;
import com.microgames.fallenempire.map.catalog.DistrictKind;
import com.microgames.fallenempire.map.catalog.GalaxyTemplate;
import com.microgames.fallenempire.map.catalog.PlaceCatalog;
import com.microgames.fallenempire.map.catalog.PlanetSize;
import com.microgames.fallenempire.map.catalog.PlanetType;
import com.microgames.fallenempire.map.catalog.RichnessLevel;
import com.microgames.fallenempire.map.catalog.WeightTable;
import com.microgames.fallenempire.map.generation.GeneratedGalaxy.Source;
import com.microgames.fallenempire.map.generation.Work.Body;
import com.microgames.fallenempire.map.generation.Work.District;

/**
 * Planeta natal de plantilla, igual para todos y sin azar (docs/plan-colonias.md 2.3): el tipo, el tamaño y la riqueza
 * de la plantilla de galaxia, sin rasgos ni lunas y con una fuente de cada recurso extraíble. Cada fuente va en el
 * primer distrito libre de un tipo que la trae (si no caben, el planeta tiene más distritos que su tamaño); los demás
 * tipos se reparten según su % para ese tipo de planeta (los primeros distritos); el de reserva queda en los vacíos.
 */
final class HomePlanet {

    private HomePlanet() {
    }

    static Body build(PlaceCatalog c, GalaxyTemplate g) {
        PlanetType type = c.planet(g.getHomePlanetType()).orElseThrow();
        RichnessLevel level = c.richness().stream().filter(r -> r.getCode().equals(g.getHomeRichness())).findFirst()
                .orElseThrow();
        int size = c.size(g.getHomePlanetSize()).map(PlanetSize::getDistricts).orElse(1);
        Body b = new Body(type.getCode(), g.getHomePlanetSize());
        b.home = true;
        b.habitabilityPercent = type.getHabitabilityPercent();
        List<District> districts = new ArrayList<>();
        for (int i = 0; i < size; i++) {
            districts.add(new District());
        }
        for (Resource r : c.extractable()) {
            DistrictKind kind = c.districts().stream()
                    .filter(k -> k.sourceFamilyCodes().contains(r.getFamily().getCode())).findFirst().orElse(null);
            if (kind != null) {
                District d = firstFree(c, districts, kind);
                d.kinds.add(kind.getCode());
                d.sources.add(new Source(kind.getCode(), r.getCode(), level.getCode(), level.getYieldPercent()));
            }
        }
        for (DistrictKind k : c.districts()) {
            if (k.isFallback() || !k.sourceFamilyCodes().isEmpty()) {
                continue;
            }
            double chance = c.weight(WeightTable.PLANET_DISTRICTS, type.getCode(), k.getCode());
            int count = (int) Math.round(districts.size() * chance / 100.0);
            for (int i = 0, placed = 0; i < districts.size() && placed < count; i++) {
                if (fits(c, districts.get(i), k)) {
                    districts.get(i).kinds.add(k.getCode());
                    placed++;
                }
            }
        }
        c.districts().stream().filter(DistrictKind::isFallback).findFirst().ifPresent(f -> districts.stream()
                .filter(d -> d.kinds.isEmpty()).forEach(d -> d.kinds.add(f.getCode())));
        districts.forEach(d -> d.kinds.sort(Comparator.naturalOrder()));
        b.districts.addAll(districts);
        return b;
    }

    /** Primer distrito que aún no tiene ese tipo y no choca con los suyos; uno nuevo si no hay. */
    private static District firstFree(PlaceCatalog c, List<District> districts, DistrictKind kind) {
        for (District d : districts) {
            if (fits(c, d, kind)) {
                return d;
            }
        }
        District extra = new District();
        districts.add(extra);
        return extra;
    }

    private static boolean fits(PlaceCatalog c, District d, DistrictKind kind) {
        if (d.kinds.contains(kind.getCode())) {
            return false;
        }
        return d.kinds.stream().map(code -> c.district(code).orElseThrow())
                .noneMatch(other -> DistrictRoller.excludes(other, kind));
    }
}
