package com.microgames.fallenempire.colony;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.springframework.stereotype.Component;

import com.microgames.fallenempire.colony.rules.BuildRules;
import com.microgames.fallenempire.colony.rules.ColonyLayout;
import com.microgames.fallenempire.economy.catalog.ProductionBuilding;
import com.microgames.fallenempire.economy.catalog.Resource;
import com.microgames.fallenempire.economy.catalog.ResourceRepository;
import com.microgames.fallenempire.map.DistrictSourceRepository;
import com.microgames.fallenempire.map.PlanetDistrict;
import com.microgames.fallenempire.map.PlanetDistrictRepository;

/** Los sitios de una colonia donde se construye: su distrito orbital y sus distritos naturales, con su fuente. */
@Component
public class ColonySites {

    private final PlanetDistrictRepository districts;
    private final DistrictSourceRepository sources;
    private final ResourceRepository resources;

    public ColonySites(PlanetDistrictRepository districts, DistrictSourceRepository sources,
                       ResourceRepository resources) {
        this.districts = districts;
        this.sources = sources;
        this.resources = resources;
    }

    /** Los distritos naturales del planeta de la colonia, por posición. */
    public List<PlanetDistrict> districts(Colony colony) {
        return districts.findByPlanetIdOrderByPosition(colony.getPlanet().getId());
    }

    /** El sitio de esa posición (0 = orbital), o vacío si el planeta no tiene ese distrito. */
    public Optional<BuildRules.Site> site(Colony colony, int position) {
        if (position == ColonyLayout.ORBITAL_POSITION) {
            return Optional.of(new BuildRules.Site(position, Set.of(), ""));
        }
        return districts(colony).stream().filter(d -> d.getPosition() == position).findFirst()
                .map(d -> new BuildRules.Site(position, new HashSet<>(d.kindCodes()), sourceBuilding(d)));
    }

    /** El edificio que saca la fuente del distrito (vacío si no tiene fuente). */
    private String sourceBuilding(PlanetDistrict d) {
        return sources.findByDistrictIdOrderById(d.getId()).stream().findFirst()
                .flatMap(s -> resources.findByCode(s.getResourceCode()))
                .map(Resource::getExtractionBuilding).map(ProductionBuilding::getCode).orElse("");
    }
}