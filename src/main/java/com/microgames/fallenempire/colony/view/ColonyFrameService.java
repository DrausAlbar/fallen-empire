package com.microgames.fallenempire.colony.view;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.microgames.fallenempire.colony.Colony;
import com.microgames.fallenempire.colony.ColonyRepository;
import com.microgames.fallenempire.colony.ColonyStops;
import com.microgames.fallenempire.map.MapControl;
import com.microgames.fallenempire.fleet.ShipyardOrders;
import com.microgames.fallenempire.map.Planet;
import com.microgames.fallenempire.map.catalog.PlaceCatalog;
import com.microgames.fallenempire.map.catalog.PlaceCatalogLoader;
import com.microgames.fallenempire.map.catalog.PlaceKind;

/**
 * Marco común de las páginas de una colonia (la suya, su almacén, su logística y su comercio; docs/web-colonias.md): el de
 * {@link DomainFrameService} con el planeta de la colonia como lugar de la cabecera (imagen del planeta, tipo, tamaño,
 * si es habitable, sistema y quién domina el sector) y sus enlaces en la barra lateral. Solo para el dueño de la colonia.
 */
@Service
public class ColonyFrameService {

    private final DomainFrameService frames;
    private final ColonyRepository colonies;
    private final PlaceCatalogLoader catalogs;
    private final MapControl control;
    private final DomainSides sides;
    private final ShipyardOrders shipyards;
    private final ColonyStops stops;

    public ColonyFrameService(DomainFrameService frames, ColonyRepository colonies, PlaceCatalogLoader catalogs,
                              MapControl control, DomainSides sides, ShipyardOrders shipyards,
                              ColonyStops stops) {
        this.stops = stops;
        this.sides = sides;
        this.shipyards = shipyards;
        this.frames = frames;
        this.colonies = colonies;
        this.catalogs = catalogs;
        this.control = control;
    }

    /** El marco de una página ({@code section}) de una colonia del jugador, o vacío si no es suya. */
    @Transactional(readOnly = true)
    public Optional<DomainFrame> frame(long gameId, long userId, long colonyId, DomainSides.ColonySection section) {
        Optional<DomainFrameService.Owner> owner = frames.owner(gameId, userId);
        if (owner.isEmpty()) {
            return Optional.empty();
        }
        DomainFrameService.Owner o = owner.get();
        Optional<Colony> colony = colonies.findById(colonyId)
                .filter(c -> c.getOwner().getId().equals(o.player().getId()));
        if (colony.isEmpty()) {
            return Optional.empty();
        }
        Map<Long, String> names = control.owners(gameId, userId).names();
        DomainFrame.Place place = place(colony.get(), catalogs.load(), o.player().getId(), names,
                frames.alliances(o.game()));
        return Optional.of(frames.frame(o, DomainNav.Page.COLONIES, place,
                sides.colony(o, colony.get(), section, shipyards.level(colony.get()) > 0,
                        stopped(colony.get()))));
    }

    /** Recursos de su almacén que tienen algún edificio parado. */
    private int stopped(Colony c) {
        return (int) stops.ofStore(c).stream().map(ColonyStops.Stop::code).distinct().count();
    }

    /** La colonia como lugar: su planeta (o luna), el sistema y quién domina el sector. */
    static DomainFrame.Place place(Colony c, PlaceCatalog catalog, long me, Map<Long, String> names,
                                   Map<Long, String> alliances) {
        Planet p = c.getPlanet();
        Long ruler = p.getSystem().getSector().getControllerId();
        String rulerName = ruler == null ? "nadie" : ruler == me ? "tú" : names.getOrDefault(ruler, "otro jugador");
        String body = catalog.name(PlaceKind.PLANET, p.getTypeCode()) + " · "
                + catalog.name(PlaceKind.SIZE, p.getSizeCode()) + " · " + (p.isHabitable() ? "habitable" : "no habitable");
        return new DomainFrame.Place("planeta", p.isMoon() ? "Colonia · luna" : "Colonia", c.getName(),
                List.of(body, "Sistema " + p.getSystem().getName() + " · Sector " + p.getSystem().getSector().getName()),
                AstroVisuals.planetModel(p.getTypeCode()), p.getId(), "Domina el sector:", rulerName,
                ruler == null ? "" : alliances.getOrDefault(ruler, ""));
    }
}
