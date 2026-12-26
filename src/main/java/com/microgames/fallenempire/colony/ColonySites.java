package com.microgames.fallenempire.colony;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;

import org.springframework.stereotype.Component;

import com.microgames.fallenempire.colony.catalog.ConstructionType;
import com.microgames.fallenempire.colony.rules.BuildRules;
import com.microgames.fallenempire.colony.rules.ColonyLayout;
import com.microgames.fallenempire.colony.rules.ProductionRules;
import com.microgames.fallenempire.economy.catalog.ProductionBuilding;
import com.microgames.fallenempire.economy.catalog.Resource;
import com.microgames.fallenempire.economy.catalog.ResourceRepository;
import com.microgames.fallenempire.map.DistrictSource;
import com.microgames.fallenempire.map.DistrictSourceRepository;
import com.microgames.fallenempire.map.PlanetDistrict;
import com.microgames.fallenempire.map.PlanetDistrictRepository;
import com.microgames.fallenempire.map.catalog.DistrictKindRepository;
import com.microgames.fallenempire.map.catalog.DistrictRules;
import com.microgames.fallenempire.map.catalog.DistrictZone;
import com.microgames.fallenempire.map.catalog.DistrictZoneRepository;
import com.microgames.fallenempire.map.catalog.Urbanizability;

/** Los sitios de una colonia donde se construye: su distrito orbital y sus distritos naturales, con sus yacimientos. */
@Component
public class ColonySites {

    private final PlanetDistrictRepository districts;
    private final DistrictSourceRepository sources;
    private final ResourceRepository resources;
    private final DistrictKindRepository terrains;
    private final DistrictZoneRepository zones;

    public ColonySites(PlanetDistrictRepository districts, DistrictSourceRepository sources,
                       ResourceRepository resources, DistrictKindRepository terrains, DistrictZoneRepository zones) {
        this.terrains = terrains;
        this.zones = zones;
        this.districts = districts;
        this.sources = sources;
        this.resources = resources;
    }

    /** Los distritos naturales del planeta de la colonia, por posición. */
    public List<PlanetDistrict> districts(Colony colony) {
        return districts.findByPlanetIdOrderByPosition(colony.getPlanet().getId());
    }

    /** El sitio de esa posición (0 = orbital) sin mirar sus yacimientos, o vacío si el planeta no tiene ese distrito. */
    public Optional<BuildRules.Site> site(Colony colony, int position) {
        if (position == ColonyLayout.ORBITAL_POSITION) {
            return Optional.of(new BuildRules.Site(position, "", Set.of(), "", DistrictRules.ORBITAL_SLOTS));
        }
        return district(colony, position).map(d -> new BuildRules.Site(position, d.getKindCode(),
                new LinkedHashSet<>(d.zoneCodes()), "", d.getSlots(), urbanizability(d), openAir(d)));
    }

    /** El sitio de esa ranura, con el yacimiento que tenga en ella; vacío si no existe. */
    public Optional<BuildRules.Site> site(Colony colony, int position, int slot) {
        return site(colony, position).filter(s -> s.hasSlot(slot))
                .map(s -> s.withDeposit(deposit(colony, position, slot).map(this::extractor).orElse("")));
    }

    /** El yacimiento de esa ranura, si tiene (también si hay otro edificio encima). */
    public Optional<DistrictSource> deposit(Colony colony, int position, int slot) {
        return district(colony, position).map(d -> deposits(d).get(slot));
    }

    /** Lo que saca un edificio de extracción: el recurso y cuánto rinde (100 = normal). */
    public record Extraction(String resourceCode, int yieldPercent) {
    }

    /** Lo que saca ese edificio: su recurso del entorno o el yacimiento de su ranura; vacío si no es un extractor o no tiene. */
    public Optional<Extraction> extraction(Colony colony, ColonyBuilding b, ConstructionType t) {
        if (!t.isExtraction()) {
            return Optional.empty();
        }
        return t.drawsAmbient()
                ? Optional.of(new Extraction(t.getAmbientResource(), ProductionRules.AMBIENT_YIELD_PERCENT))
                : deposit(colony, b.getPosition(), b.getSlot())
                        .map(s -> new Extraction(s.getResourceCode(), s.getYieldPercent()));
    }

    /** Los códigos de todo lo que sale de ese extractor: lo que saca y su coproducto. */
    public List<String> extractedCodes(Colony colony, ColonyBuilding b, ConstructionType t) {
        return extraction(colony, b, t).map(e -> t.getExtractionCoproduct().isEmpty() ? List.of(e.resourceCode())
                : List.of(e.resourceCode(), t.getExtractionCoproduct())).orElse(List.of());
    }

    /** Los yacimientos de un distrito por su ranura, en orden. */
    public Map<Integer, DistrictSource> deposits(PlanetDistrict d) {
        Map<Integer, DistrictSource> out = new TreeMap<>();
        sources.findByDistrictIdOrderBySlotAscIdAsc(d.getId()).forEach(s -> out.putIfAbsent(s.getSlot(), s));
        return out;
    }

    /** El edificio de producción que saca ese yacimiento, o vacío si nadie lo saca. */
    public String extractor(DistrictSource source) {
        return resources.findByCode(source.getResourceCode()).map(Resource::getExtractionBuilding)
                .map(ProductionBuilding::getCode).orElse("");
    }

    /** Cuánto se puede urbanizar ese distrito. */
    public Urbanizability urbanizability(PlanetDistrict d) {
        return DistrictRules.urbanizability(terrains.findByCode(d.getKindCode()).orElse(null), zonesOf(d));
    }

    private boolean openAir(PlanetDistrict d) {
        return zonesOf(d).stream().anyMatch(z -> z.isClimate() && z.isHabitable());
    }

    private List<DistrictZone> zonesOf(PlanetDistrict d) {
        return d.zoneCodes().stream().map(zones::findByCode).flatMap(Optional::stream).toList();
    }

    private Optional<PlanetDistrict> district(Colony colony, int position) {
        return districts(colony).stream().filter(d -> d.getPosition() == position).findFirst();
    }
}
