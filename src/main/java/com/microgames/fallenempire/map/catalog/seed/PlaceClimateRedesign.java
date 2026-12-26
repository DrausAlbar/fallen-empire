package com.microgames.fallenempire.map.catalog.seed;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import com.microgames.fallenempire.map.catalog.DistrictKind;
import com.microgames.fallenempire.map.catalog.DistrictRules;
import com.microgames.fallenempire.map.catalog.DistrictZone;
import com.microgames.fallenempire.map.catalog.GalaxyTemplate;
import com.microgames.fallenempire.map.catalog.HomeLayout;
import com.microgames.fallenempire.map.catalog.OrbitBand;
import com.microgames.fallenempire.map.catalog.PlaceCatalogLoader;
import com.microgames.fallenempire.map.catalog.PlaceEntry;
import com.microgames.fallenempire.map.catalog.PlaceWeight;
import com.microgames.fallenempire.map.catalog.PlanetType;
import com.microgames.fallenempire.map.catalog.TraitType;
import com.microgames.fallenempire.map.catalog.WeightTable;

/**
 * Pasa una sola vez un catálogo ya cargado al modelo del 25-12-2026 (docs/diseno-distritos.md): los planetas son
 * habitables o no, cada clima es de unos o de otros, el terreno sale del clima de cada distrito y los yacimientos van en
 * los cupos. Añade los climas y terrenos nuevos y rellena lo nuevo de los que había; los porcentajes que cambian de
 * sentido los borra, y los vuelve a cargar {@link PlaceCatalogBaseline#seedMissingWeights}. Solo toca el catálogo: los
 * mapas de las partidas ya creadas se quedan como están.
 */
final class PlaceClimateRedesign {

    static final String RADIOACTIVE = "RAS07";
    static final int OLD_RADIOACTIVE_POINTS = -30;
    static final String OLD_COAST_EXCLUDES = "ZON02,ZON09,ZON13,ZON14";
    static final String OLD_FERTILE_EXCLUDES = "ZON03,ZON07,ZON09,ZON13,ZON14";
    /** Los climas que no existían. */
    static final Set<String> NEW_CLIMATES = Set.of(PlaceCatalogBaseline.TROPICAL, PlaceCatalogBaseline.GLACIAL,
            PlaceCatalogBaseline.TOXIC);
    /** Tablas que cambian de sentido: se borran y se vuelven a cargar enteras. */
    private static final Set<WeightTable> RELOADED = Set.of(WeightTable.PLANET_CLIMATES, WeightTable.PLANET_DISTRICTS);

    private PlaceClimateRedesign() {
    }

    /** Un catálogo recién sembrado aún no tiene porcentajes; uno ya pasado tiene terrenos por clima. */
    static void ensure(PlaceCatalogLoader.Repos r) {
        List<PlaceWeight> weights = r.weights().findAll();
        if (weights.isEmpty() || weights.stream().anyMatch(w -> w.getTable() == WeightTable.CLIMATE_TERRAINS)) {
            return;
        }
        terrains(r);
        zones(r);
        planets(r);
        traits(r);
        home(r);
        r.weights().deleteAll(weights.stream().filter(w -> RELOADED.contains(w.getTable())).toList());
        BeltsAndGiants.noOxygen(r, weights);
        orbitFactors(r, weights);
    }

    private static void terrains(PlaceCatalogLoader.Repos r) {
        Map<String, DistrictKind> present = byCode(r.districts().findAll());
        for (DistrictKind draft : PlaceCatalogBaseline.terrains()) {
            DistrictKind d = present.get(draft.getCode());
            if (d == null) {
                r.districts().save(draft);
                continue;
            }
            d.setMinDeposits(draft.getMinDeposits());
            d.setMaxDeposits(draft.getMaxDeposits());
            d.setFixedFeature(draft.getFixedFeature());
            d.setNotes(draft.getNotes());
            r.districts().save(d);
        }
    }

    private static void zones(PlaceCatalogLoader.Repos r) {
        Map<String, DistrictZone> present = byCode(r.zones().findAll());
        for (DistrictZone draft : PlaceCatalogBaseline.zones()) {
            DistrictZone z = present.get(draft.getCode());
            if (z == null) {
                r.zones().save(draft);
                continue;
            }
            z.setHabitable(draft.isHabitable());
            if (Set.of(OLD_COAST_EXCLUDES, OLD_FERTILE_EXCLUDES).contains(z.getExcludes())) {
                z.setExcludes(draft.getExcludes());
            }
            z.setNotes(draft.getNotes());
            z.setBlockedFamily(draft.getBlockedFamily());
            r.zones().save(z);
        }
    }

    /** La probabilidad de ser habitable de cada tipo y lo que la multiplica cada órbita. */
    private static void planets(PlaceCatalogLoader.Repos r) {
        for (PlanetType p : r.planets().findAll()) {
            p.setHabitableChancePercent(PlaceCatalogBaseline.HABITABLE_CHANCE.getOrDefault(p.getCode(), 0));
            r.planets().save(p);
        }
        for (OrbitBand b : r.orbits().findAll()) {
            b.setHabitableFactorPercent(PlaceCatalogBaseline.ORBIT_HABITABLE.getOrDefault(b.getCode(), 100));
            r.orbits().save(b);
        }
    }

    private static void traits(PlaceCatalogLoader.Repos r) {
        for (TraitType t : r.traits().findAll()) {
            if (t.getCode().equals(RADIOACTIVE) && t.getModifierPercent() == OLD_RADIOACTIVE_POINTS) {
                t.setModifierPercent(DistrictRules.NEVER_HABITABLE);
                r.traits().save(t);
            }
        }
    }

    /** El natal escrito con un yacimiento por distrito pasa al nuevo. */
    private static void home(PlaceCatalogLoader.Repos r) {
        for (GalaxyTemplate g : r.galaxies().findAll()) {
            if (HomeLayout.malformed(g.getHomeDistricts())) {
                g.setHomeDistricts(PlaceCatalogBaseline.HOME_DISTRICTS);
                r.galaxies().save(g);
            }
        }
    }

    /**
     * Lo que cambia la órbita en los climas nuevos; los de siempre se quedan como estén (si la tabla está vacía, se carga
     * después entera).
     */
    private static void orbitFactors(PlaceCatalogLoader.Repos r, List<PlaceWeight> present) {
        Set<String> cells = present.stream().filter(w -> w.getTable() == WeightTable.ORBIT_ZONES)
                .map(w -> w.getRowCode() + w.getColumnCode()).collect(Collectors.toSet());
        if (r.weights().findAll().stream().noneMatch(w -> w.getTable() == WeightTable.ORBIT_ZONES)) {
            return;
        }
        r.weights().saveAll(PlaceCatalogBaseline.weights().stream()
                .filter(w -> w.getTable() == WeightTable.ORBIT_ZONES && NEW_CLIMATES.contains(w.getColumnCode())
                        && !cells.contains(w.getRowCode() + w.getColumnCode())).toList());
    }

    private static <T extends PlaceEntry> Map<String, T> byCode(List<T> list) {
        return list.stream().collect(Collectors.toMap(PlaceEntry::getCode, Function.identity()));
    }
}
