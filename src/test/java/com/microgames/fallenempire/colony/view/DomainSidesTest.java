package com.microgames.fallenempire.colony.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

import com.microgames.fallenempire.colony.Colony;
import com.microgames.fallenempire.colony.ColonyFixture;
import com.microgames.fallenempire.colony.ColonyRepository;
import com.microgames.fallenempire.colony.view.DomainSides.ColonySection;
import com.microgames.fallenempire.colony.view.DomainSides.DiplomacySection;
import com.microgames.fallenempire.colony.view.DomainSides.SummarySection;
import com.microgames.fallenempire.fleet.MapFleet;
import com.microgames.fallenempire.fleet.MapFleetRepository;
import com.microgames.fallenempire.map.Planet;
import com.microgames.fallenempire.map.StarSystem;

/** Barra lateral de la web de colonias: en cada lugar, los enlaces de ese lugar, con la página actual marcada. */
class DomainSidesTest {

    private static final String BASE = "/games/" + ColonyFixture.GAME_ID;

    private final DomainViewFixture d = new DomainViewFixture();
    private final DomainFrameService.Owner owner = d.frames.owner(ColonyFixture.GAME_ID, DomainViewFixture.ANA)
            .orElseThrow();
    private final StarSystem home = d.ana.getPlanet().getSystem();

    private Colony colony(Planet planet, Colony parent, String name) {
        return d.f.colonies.repository(ColonyRepository.class)
                .save(new Colony(d.f.game, d.ana.getOwner(), planet, parent, name, 0));
    }

    /** Un planeta de otro sistema, sin ser de Berto. */
    private Planet elsewhere() {
        return d.f.planets.rows().stream().filter(p -> !p.isMoon() && !p.getSystem().getId().equals(home.getId())
                && !p.getSystem().getId().equals(d.berto.getPlanet().getSystem().getId())).findFirst().orElseThrow();
    }

    private static List<String> labels(DomainNav.Group g) {
        return g.links().stream().map(DomainNav.Link::label).toList();
    }

    private static List<String> active(List<DomainNav.Group> side) {
        return links(side).filter(DomainNav.Link::active).map(DomainNav.Link::label).toList();
    }

    private static Stream<DomainNav.Link> links(List<DomainNav.Group> side) {
        return side.stream().flatMap(g -> g.links().stream());
    }

    private static DomainNav.Link link(List<DomainNav.Group> side, String label) {
        return links(side).filter(l -> l.label().equals(label)).findFirst().orElseThrow();
    }

    @Test
    void aColonyLinksItsOwnPagesAndTheOtherColonies() {
        Colony second = colony(elsewhere(), null, "Segunda");
        List<DomainNav.Group> side = d.sides.colony(owner, d.ana, ColonySection.STORAGE, false, 0);
        assertEquals(List.of(d.ana.getName(), "Dominio", "Tus colonias"), side.stream().map(DomainNav.Group::title).toList());
        assertEquals(List.of("Planeta", "Almacén", "Logística", "Comercio", "Sistema " + home.getName(), "Producción", "Población",
                "Construcciones"), labels(side.get(0)));
        assertEquals(BASE + "/colonies/" + d.ana.getId(), link(side, "Planeta").href());
        assertEquals(BASE + "/storage/" + d.ana.getId(), link(side, "Almacén").href());
        assertEquals(BASE + "/colonies/" + d.ana.getId() + "/logistics", link(side, "Logística").href());
        assertEquals(BASE + "/trade/" + d.ana.getId(), link(side, "Comercio").href());
        assertEquals(BASE + "/systems/" + home.getId(), link(side, "Sistema " + home.getName()).href());
        assertEquals(BASE + "/storage", link(side, "Inventario").href(), "lo de todo el dominio");
        assertFalse(link(side, "Población").available());
        assertEquals(List.of("Almacén", d.ana.getName()), active(side));
        assertEquals(BASE + "/storage/" + second.getId(), link(side, "Segunda").href(), "al cambiar, la misma sección");
        assertEquals(BASE + "/colonies/" + second.getId(),
                link(d.sides.colony(owner, d.ana, ColonySection.PLANET, false, 0), "Segunda").href());
    }

    @Test
    void theStorageLinkCountsWhatIsMissingOrDoesNotFit() {
        assertNull(link(d.sides.colony(owner, d.ana, ColonySection.PLANET, false, 0), "Almacén").badge());
        assertEquals(new DomainNav.Badge("2", SummaryView.WARNING, "2 recursos que faltan o no caben"),
                link(d.sides.colony(owner, d.ana, ColonySection.PLANET, false, 2), "Almacén").badge());
    }

    @Test
    void theShipyardOnlyIfTheColonyHasOne() {
        assertEquals(BASE + "/colonies/" + d.ana.getId() + "#co-shipyard",
                link(d.sides.colony(owner, d.ana, ColonySection.PLANET, true, 0), "Astillero").href());
    }

    @Test
    void aMoonSharesTheStorageOfItsPlanet() {
        Planet rock = d.f.planets.rows().stream().filter(Planet::isMoon).findFirst().orElseThrow();
        Colony moon = colony(rock, d.ana, "Luna uno");
        List<DomainNav.Group> side = d.sides.colony(owner, moon, ColonySection.PLANET, false, 0);
        assertEquals("Luna", side.get(0).links().get(0).label());
        assertEquals(BASE + "/storage/" + d.ana.getId(), link(side, "Almacén").href());
        assertEquals(BASE + "/trade/" + d.ana.getId(), link(side, "Comercio").href());
        assertEquals(List.of(d.ana.getName(), "Luna uno"), labels(side.get(2)));
        assertEquals(List.of(d.ana.getName()),
                labels(d.sides.resources(owner, DomainNav.Page.STORAGE).get(1)), "no tiene almacén propio");
    }

    @Test
    void theDomainPagesListWhatTheyShow() {
        colony(elsewhere(), null, "Segunda");
        List<DomainNav.Group> colonies = d.sides.domain(owner, DomainNav.Page.COLONIES);
        assertEquals("Dominio", colonies.get(0).title());
        assertEquals(List.of("Colonias"), active(colonies));
        assertEquals(List.of(d.ana.getName(), "Segunda"), labels(colonies.get(1)));
        List<DomainNav.Group> systems = d.sides.domain(owner, DomainNav.Page.SYSTEMS);
        assertEquals(List.of(home.getName(), elsewhere().getSystem().getName()), labels(systems.get(1)));
        List<DomainNav.Group> sectors = d.sides.domain(owner, DomainNav.Page.SECTORS);
        assertEquals("Tus sectores", sectors.get(1).title());
        assertEquals(BASE + "/domain#sector-" + home.getSector().getId(), sectors.get(1).links().get(0).href());
    }

    @Test
    void aSystemLinksTheColoniesInItAndTheOtherSystems() {
        List<DomainNav.Group> mine = d.sides.system(owner, home);
        assertEquals("Colonias en " + home.getName(), mine.get(0).title());
        assertEquals(List.of(d.ana.getName()), labels(mine.get(0)));
        assertEquals(List.of(home.getName()), active(mine));
        StarSystem foreign = d.berto.getPlanet().getSystem();
        List<DomainNav.Group> other = d.sides.system(owner, foreign);
        assertEquals("Sistema", other.get(0).title());
        assertEquals(List.of(foreign.getName()), active(other));
        assertEquals(List.of(home.getName()), labels(other.get(1)));
    }

    @Test
    void theResourcePagesLinkTheSameOfEachColony() {
        List<DomainNav.Group> logistics = d.sides.resources(owner, DomainNav.Page.LOGISTICS);
        assertEquals(List.of("Logística"), active(logistics));
        assertEquals(BASE + "/colonies/" + d.ana.getId() + "/logistics", link(logistics, d.ana.getName()).href());
        assertEquals(BASE + "/storage/" + d.ana.getId(),
                link(d.sides.resources(owner, DomainNav.Page.STORAGE), d.ana.getName()).href());
    }

    @Test
    void theFleetsLeadToTheirCard() {
        assertTrue(d.sides.fleets(owner).get(1).links().isEmpty());
        MapFleet f = d.fleets.repository(MapFleetRepository.class)
                .save(new MapFleet(d.f.game, d.ana.getOwner(), home, "Primera"));
        List<DomainNav.Group> side = d.sides.fleets(owner);
        assertEquals(List.of("Todas las flotas"), active(side));
        assertEquals(BASE + "/fleets#fleet-" + f.getId(), link(side, "Primera").href());
    }

    @Test
    void theSummaryAndDiplomacySectionsCarryTheirCount() {
        List<DomainNav.Group> summary = d.sides.summary(owner, SummarySection.LOG, 3, 0);
        assertEquals(List.of("Registro", "Combates y ataques", "Comercio y rutas", "Sectores"), labels(summary.get(0)));
        assertEquals(BASE + "/summary", link(summary, "Registro").href());
        assertEquals(new DomainNav.Badge("3", SummaryView.INFO, "3 sucesos nuevos"), link(summary, "Registro").badge());
        assertNull(link(summary, "Combates y ataques").badge());
        List<DomainNav.Group> diplomacy = d.sides.diplomacy(owner, DiplomacySection.TREATIES, 0, 1);
        assertEquals(List.of("Tratados"), active(diplomacy));
        assertEquals("1 propuesta", link(diplomacy, "Tratados").badge().label());
        assertFalse(link(diplomacy, "Facción").available());
    }

    @Test
    void everySummaryLinkOpensItsSection() {
        for (SummarySection s : SummarySection.values()) {
            String href = links(d.sides.summary(owner, s, 0, 0)).filter(DomainNav.Link::active).findFirst()
                    .orElseThrow().href();
            assertEquals(Optional.of(s), SummarySection.of(href.replaceFirst(BASE + "/summary/?", "")));
        }
        assertTrue(SummarySection.of("otra").isEmpty());
    }
}
