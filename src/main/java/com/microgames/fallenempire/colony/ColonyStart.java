package com.microgames.fallenempire.colony;

import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import org.springframework.stereotype.Component;

import com.microgames.fallenempire.colony.catalog.ConstructionKind;
import com.microgames.fallenempire.colony.catalog.ConstructionType;
import com.microgames.fallenempire.colony.catalog.ConstructionTypeRepository;
import com.microgames.fallenempire.colony.rules.BuildRules;
import com.microgames.fallenempire.colony.rules.ColonyLayout;
import com.microgames.fallenempire.map.DistrictSource;
import com.microgames.fallenempire.map.PlanetDistrict;

/**
 * Edificios con los que nace una colonia (docs/diseno-distritos.md): toda colonia, sus edificios permanentes
 * ({@link ConstructionKind#PERMANENT}: centro de gobierno local y astillero) a nivel 1 en el distrito orbital; la natal, además, un extractor a nivel 1 por cada recurso distinto de sus yacimientos (minas,
 * pozo) y {@value #HOME_FARMS} granjas en los primeros distritos que las admiten. Sin coste ni obra. Si el catálogo no
 * tiene el edificio, o no cabe, no pone nada.
 */
@Component
public class ColonyStart {

    /** Granjas de la natal: lo que come su población al empezar. */
    static final int HOME_FARMS = 2;

    private final ConstructionTypeRepository types;
    private final ColonyBuildingRepository buildings;
    private final ColonySites sites;

    public ColonyStart(ConstructionTypeRepository types, ColonyBuildingRepository buildings, ColonySites sites) {
        this.types = types;
        this.buildings = buildings;
        this.sites = sites;
    }

    /** Toda colonia: en el orbital, los edificios permanentes que aún no tiene. */
    public void found(Colony colony) {
        List<ConstructionType> all = catalog();
        ConstructionKind.PERMANENT.forEach(kind -> permanent(colony, kind, all));
    }

    private void permanent(Colony colony, ConstructionKind kind, List<ConstructionType> all) {
        Set<String> codes = all.stream().filter(t -> t.getKind() == kind).map(ConstructionType::getCode)
                .collect(Collectors.toSet());
        boolean has = buildings.findByColonyIdOrderById(colony.getId()).stream()
                .anyMatch(b -> codes.contains(b.getTypeCode()));
        if (!has) {
            all.stream().filter(t -> t.getKind() == kind).findFirst()
                    .ifPresent(t -> placeFree(colony, ColonyLayout.ORBITAL_POSITION, t));
        }
    }

    /** La colonia natal: además, un extractor por recurso y sus granjas. */
    public void home(Colony colony) {
        found(colony);
        extractors(colony);
        farms(colony);
    }

    /** El extractor (el primero del catálogo que va ahí) del primer yacimiento de cada recurso, encima de él. */
    private void extractors(Colony colony) {
        List<ConstructionType> extractors = catalog().stream().filter(ConstructionType::isExtraction).toList();
        Set<String> working = new HashSet<>();
        for (PlanetDistrict d : sites.districts(colony)) {
            for (Map.Entry<Integer, DistrictSource> e : sites.deposits(d).entrySet()) {
                String resource = e.getValue().getResourceCode();
                if (working.contains(resource)) {
                    continue;
                }
                Optional<BuildRules.Site> site = sites.site(colony, d.getPosition(), e.getKey());
                Optional<ConstructionType> type = site.flatMap(s -> extractors.stream()
                        .filter(t -> BuildRules.placeProblem(t, s) == null).findFirst());
                if (type.isPresent()) {
                    buildings.save(new ColonyBuilding(colony, d.getPosition(), e.getKey(), type.get().getCode(), 1));
                    working.add(resource);
                }
            }
        }
    }

    /** Una granja (el primer edificio de producción al aire libre) en cada uno de los primeros sitios que la admiten. */
    private void farms(Colony colony) {
        catalog().stream().filter(t -> t.getKind() == ConstructionKind.PRODUCTION && t.isOpenAir()).findFirst()
                .ifPresent(farm -> sites.districts(colony).stream()
                        .map(d -> sites.site(colony, d.getPosition())).flatMap(Optional::stream)
                        .filter(s -> BuildRules.placeProblem(farm, s) == null).limit(HOME_FARMS)
                        .forEach(s -> placeFree(colony, s.position(), farm)));
    }

    private List<ConstructionType> catalog() {
        return types.findAll().stream().sorted(Comparator.comparing(ConstructionType::getCode)).toList();
    }

    /** A nivel 1 en la primera ranura libre del sitio; mejor una sin yacimiento, para no taparlo. */
    private void placeFree(Colony colony, int position, ConstructionType type) {
        List<Integer> free = freeSlots(colony, position);
        free.stream().filter(slot -> sites.deposit(colony, position, slot).isEmpty()).findFirst()
                .or(() -> free.stream().findFirst())
                .ifPresent(slot -> buildings.save(new ColonyBuilding(colony, position, slot, type.getCode(), 1)));
    }

    private List<Integer> freeSlots(Colony colony, int position) {
        int capacity = sites.site(colony, position).map(BuildRules.Site::slots).orElse(0);
        return IntStream.rangeClosed(1, capacity).boxed()
                .filter(slot -> buildings.findByColonyIdAndPositionAndSlot(colony.getId(), position, slot).isEmpty())
                .toList();
    }
}
