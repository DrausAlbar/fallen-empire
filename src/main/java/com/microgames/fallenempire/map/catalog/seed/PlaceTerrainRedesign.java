package com.microgames.fallenempire.map.catalog.seed;

import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.microgames.fallenempire.map.catalog.DistrictKind;
import com.microgames.fallenempire.map.catalog.DistrictZone;
import com.microgames.fallenempire.map.catalog.GalaxyTemplate;
import com.microgames.fallenempire.map.catalog.PlaceCatalogLoader;
import com.microgames.fallenempire.map.catalog.PlaceWeight;
import com.microgames.fallenempire.map.catalog.TraitTarget;
import com.microgames.fallenempire.map.catalog.TraitType;
import com.microgames.fallenempire.map.catalog.WeightTable;

/**
 * Pasa una sola vez un catálogo con los tipos de distrito Habitable, Minero y Yermo al modelo de climas, terrenos y
 * urbanizabilidad (docs/diseno-distritos.md, 24-12-2026): cambia los tipos por los terrenos, las zonas por los climas y
 * características, y vuelve a cargar sus porcentajes; los productos agrícolas dejan de ser yacimientos (rasgos, riqueza
 * y recursos sin la familia agrícola); el natal, con terrenos. No toca lo demás. Los porcentajes que borra los vuelve a
 * cargar {@link PlaceCatalogBaseline#seedMissingWeights}.
 */
final class PlaceTerrainRedesign {

    static final String OLD_PREFIX = "DIS";
    static final String OLD_MICROGRAVITY = "ZON10";
    static final String OLD_FARM_FAMILY = "FAM05";
    /** Vegetal, animal y productos agrícolas: los cultiva la granja, sin yacimiento. */
    static final Set<String> FARM_RESOURCES = Set.of("RES013", "RES014", "RES015");

    /** Nombres de las zonas del modelo anterior: los que sigan igual toman el nuevo. */
    static final Map<String, String> OLD_ZONE_NAMES = Map.of("ZON01", "Templada", "ZON02", "Árida", "ZON03", "Helada",
            "ZON05", "Geotérmica", "ZON06", "Expuesta", "ZON07", "Irradiada");

    /** Tablas que dependen de los terrenos, los climas o las características. */
    private static final Set<WeightTable> RELOADED = EnumSet.of(WeightTable.PLANET_DISTRICTS,
            WeightTable.PLANET_CLIMATES, WeightTable.PLANET_ZONES, WeightTable.ORBIT_ZONES, WeightTable.STAR_ZONES);

    private PlaceTerrainRedesign() {
    }

    static void ensure(PlaceCatalogLoader.Repos r) {
        List<DistrictKind> old = r.districts().findAll().stream().filter(d -> d.getCode().startsWith(OLD_PREFIX))
                .toList();
        if (old.isEmpty()) {
            return;
        }
        r.weights().deleteAll(r.weights().findAll().stream().filter(PlaceTerrainRedesign::stale).toList());
        zones(r);
        traits(r);
        for (GalaxyTemplate g : r.galaxies().findAll()) {
            if (g.getHomeDistricts().contains(OLD_PREFIX)) {
                g.setHomeDistricts(PlaceCatalogBaseline.HOME_DISTRICTS);
                r.galaxies().save(g);
            }
        }
        // Los tipos viejos, lo último: mientras quede alguno, un arranque cortado a medias vuelve a empezar.
        if (r.districts().findAll().size() == old.size()) {
            PlaceCatalogBaseline.seedDistricts(r);
        }
        r.districts().deleteAll(old);
    }

    private static boolean stale(PlaceWeight w) {
        return RELOADED.contains(w.getTable()) || w.getColumnCode().equals(OLD_FARM_FAMILY)
                || FARM_RESOURCES.contains(w.getColumnCode());
    }

    /** Los climas y características del borrador sobre las fichas que ya hay, con el nombre que les haya puesto el personal. */
    private static void zones(PlaceCatalogLoader.Repos r) {
        List<DistrictZone> present = r.zones().findAll();
        for (DistrictZone draft : PlaceCatalogBaseline.zones()) {
            DistrictZone z = present.stream().filter(x -> x.getCode().equals(draft.getCode())).findFirst()
                    .orElse(null);
            if (z == null) {
                r.zones().save(draft);
                continue;
            }
            if (z.getName().equals(OLD_ZONE_NAMES.get(z.getCode()))) {
                z.setName(draft.getName());
            }
            z.setClimate(draft.isClimate());
            z.setHabitable(draft.isHabitable());
            z.setUrbanizability(draft.getUrbanizability());
            z.setPolar(draft.isPolar());
            z.setUrbanSteps(draft.getUrbanSteps());
            z.setSlotsDelta(draft.getSlotsDelta());
            z.setDepositResource(draft.getDepositResource());
            z.setExcludes(draft.getExcludes());
            z.setNotes(draft.getNotes());
            z.setBlockedFamily(draft.getBlockedFamily());
            r.zones().save(z);
        }
        present.stream().filter(z -> z.getCode().equals(OLD_MICROGRAVITY)).forEach(r.zones()::delete);
    }

    /** Los rasgos que cambiaban la riqueza agrícola pasan a cambiar la probabilidad de Suelo fértil. */
    private static void traits(PlaceCatalogLoader.Repos r) {
        for (TraitType t : r.traits().findAll()) {
            if (t.getTarget() == TraitTarget.FAMILY_RICHNESS && OLD_FARM_FAMILY.equals(t.getFamily())) {
                PlaceCatalogBaseline.makeFertility(t, t.getModifierPercent() < 0 ? PlaceCatalogBaseline.HOSTILE_TRAIT
                        : PlaceCatalogBaseline.FERTILE_TRAIT);
                r.traits().save(t);
            }
        }
    }
}
