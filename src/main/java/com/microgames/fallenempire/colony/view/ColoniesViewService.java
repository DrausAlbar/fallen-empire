package com.microgames.fallenempire.colony.view;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.microgames.fallenempire.colony.rules.Workforce;
import com.microgames.fallenempire.colony.Colony;
import com.microgames.fallenempire.colony.ColonyBuilding;
import com.microgames.fallenempire.colony.ColonyBuildingRepository;
import com.microgames.fallenempire.colony.ColonyConstructionRepository;
import com.microgames.fallenempire.colony.ColonyEconomy;
import com.microgames.fallenempire.colony.ColonyRepository;
import com.microgames.fallenempire.colony.ColonyStocks;
import com.microgames.fallenempire.colony.ColonyStore;
import com.microgames.fallenempire.colony.rules.ColonyLayout;
import com.microgames.fallenempire.map.Planet;
import com.microgames.fallenempire.map.catalog.PlaceCatalog;
import com.microgames.fallenempire.map.catalog.PlaceCatalogLoader;
import com.microgames.fallenempire.map.catalog.PlaceKind;
import com.microgames.fallenempire.victory.rules.ControlRules;

/**
 * Página "Colonias" (docs/web-colonias.md): el marco común con el dominio como lugar, las cifras del conjunto y
 * una tarjeta por colonia (planeta, población, distritos en uso, poder político, energía, almacén, edificios y obras).
 * Solo para quien tiene dominio en la partida.
 */
@Service
public class ColoniesViewService {

    private final DomainFrameService frames;
    private final ColonyRepository colonies;
    private final ColonyBuildingRepository buildings;
    private final ColonyConstructionRepository constructions;
    private final ColonyStocks stocks;
    private final ColonyEconomy economy;
    private final PlaceCatalogLoader catalogs;
    private final DomainSides sides;

    public ColoniesViewService(DomainFrameService frames, ColonyRepository colonies,
                               ColonyBuildingRepository buildings, ColonyConstructionRepository constructions,
                               ColonyStocks stocks, ColonyEconomy economy, PlaceCatalogLoader catalogs,
                               DomainSides sides) {
        this.sides = sides;
        this.frames = frames;
        this.colonies = colonies;
        this.buildings = buildings;
        this.constructions = constructions;
        this.stocks = stocks;
        this.economy = economy;
        this.catalogs = catalogs;
    }

    /** La página del jugador, o vacío si no tiene dominio en la partida. */
    @Transactional(readOnly = true)
    public Optional<ColoniesView.Page> page(long gameId, long userId) {
        Optional<DomainFrameService.Owner> owner = frames.owner(gameId, userId);
        if (owner.isEmpty()) {
            return Optional.empty();
        }
        DomainFrameService.Owner o = owner.get();
        List<Colony> mine = colonies.findByOwnerIdOrderById(o.player().getId());
        PlaceCatalog catalog = catalogs.load();
        ColonyEconomy.Catalog eco = economy.catalog();
        Long capital = o.empire().getHomePlanet() == null ? null : o.empire().getHomePlanet().getId();
        List<ColoniesView.ColonyCard> cards = new ArrayList<>();
        for (Colony c : mine) {
            cards.add(card(c, catalog, eco, capital));
        }
        DomainFrame frame = frames.general(o, DomainNav.Page.COLONIES,
                sides.domain(o, DomainNav.Page.COLONIES));
        return Optional.of(new ColoniesView.Page(frame, figures(mine), cards));
    }

    /** Colonias, grupos de población y sistemas de todo el dominio. */
    static List<ColoniesView.Figure> figures(List<Colony> mine) {
        Set<Long> systems = new LinkedHashSet<>();
        long groups = 0;
        for (Colony c : mine) {
            systems.add(c.getPlanet().getSystem().getId());
            groups += Workforce.groupsOf(c.getPopulation());
        }
        return List.of(
                new ColoniesView.Figure(DomainText.number(mine.size()), mine.size() == 1 ? "colonia" : "colonias"),
                new ColoniesView.Figure(DomainText.number(groups),
                        groups == 1 ? "grupo de población" : "grupos de población"),
                new ColoniesView.Figure(DomainText.number(systems.size()),
                        systems.size() == 1 ? "sistema" : "sistemas"));
    }

    private ColoniesView.ColonyCard card(Colony c, PlaceCatalog catalog, ColonyEconomy.Catalog eco, Long capital) {
        Planet p = c.getPlanet();
        List<ColonyBuilding> built = buildings.findByColonyIdOrderById(c.getId());
        int levels = built.stream().mapToInt(ColonyBuilding::getLevel).sum();
        int energy = economy.status(c, eco).energy().net();
        long power = Math.round(ControlRules.colonyPower(c.getPopulation(), levels));
        String planet = catalog.name(PlaceKind.PLANET, p.getTypeCode()) + " · "
                + catalog.name(PlaceKind.SIZE, p.getSizeCode());
        String place = "Sistema " + p.getSystem().getName() + " · Sector " + p.getSystem().getSector().getName();
        ColonyStore open = stocks.open(c, eco);
        String store = DomainText.number(Math.round(open.ledger().stored())) + " / "
                + DomainText.number(open.warehouse().total());
        return new ColoniesView.ColonyCard(c.getId(), c.getName(), AstroVisuals.planet(p.getTypeCode()),
                AstroVisuals.planetModel(p.getTypeCode()), p.getId(), tags(c, capital), place, planet,
                DomainText.count(Workforce.groupsOf(c.getPopulation()), "grupo", "grupos"), districts(built, p.getDistrictCount()),
                DomainText.number(power), DomainText.signed(energy), energy < 0, store,
                DomainText.number(built.size()),
                DomainText.number(constructions.findByColonyIdOrderById(c.getId()).size()));
    }

    /** Distritos con algún edificio frente a los que tiene el planeta (el orbital no cuenta: siempre está). Pura. */
    static String districts(List<ColonyBuilding> built, int total) {
        long used = built.stream().mapToInt(ColonyBuilding::getPosition)
                .filter(pos -> pos != ColonyLayout.ORBITAL_POSITION).distinct().count();
        return DomainText.number(used) + " / " + DomainText.number(total);
    }

    /** Capital (su planeta natal), luna y bloqueada. Pura. */
    static List<ColoniesView.Tag> tags(Colony c, Long capital) {
        List<ColoniesView.Tag> out = new ArrayList<>();
        if (capital != null && capital.equals(c.getPlanet().getId())) {
            out.add(new ColoniesView.Tag("Capital", ""));
        }
        if (c.getPlanet().isMoon()) {
            out.add(new ColoniesView.Tag("Luna", "info"));
        }
        if (c.isBlockaded()) {
            out.add(new ColoniesView.Tag("Bloqueada", "peligro"));
        }
        return out;
    }
}
