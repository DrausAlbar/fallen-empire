package com.microgames.fallenempire.colony.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.microgames.fallenempire.colony.Colony;
import com.microgames.fallenempire.colony.ColonyBuilding;
import com.microgames.fallenempire.colony.ColonyFixture;
import com.microgames.fallenempire.colony.rules.ColonyLayout;
import com.microgames.fallenempire.game.rules.ColonyRules;

/** Mis colonias y el marco común de la web de colonias: datos reales del dueño, y nada para quien no tiene dominio. */
class ColoniesViewServiceTest {

    private static final long USER = DomainViewFixture.ANA;

    private final DomainViewFixture d = new DomainViewFixture();
    private final Colony home = d.ana;
    private final ColoniesViewService views = d.colonies;

    @Test
    void theOwnerSeesHisColoniesInsideTheDomainFrame() {
        var page = views.page(ColonyFixture.GAME_ID, USER).orElseThrow();
        assertEquals(1, page.colonies().size());
        var card = page.colonies().get(0);
        assertEquals(home.getId(), card.id());
        assertEquals(home.getPlanet().getId(), card.seed());
        assertEquals(AstroVisuals.planetModel(home.getPlanet().getTypeCode()), card.model());
        assertTrue(card.tags().stream().anyMatch(t -> t.text().equals("Capital")));
        assertTrue(card.place().contains(home.getPlanet().getSystem().getName()));

        DomainFrame frame = page.frame();
        assertEquals("Ana", frame.player().name());
        assertEquals("", frame.player().alliance());
        assertEquals(DomainFrameService.DEFAULT_DOMAIN_NAME, frame.domainName());
        assertEquals("dominio", frame.place().kind());
        assertEquals("Dominio de Ana", frame.place().name());
        assertEquals(DomainText.number(ColonyRules.STANDARD_STARTING_CREDITS), frame.resources().get(0).value());
        assertTrue(frame.nav().menus().stream().anyMatch(DomainNav.Menu::active));
        assertEquals("1", page.figures().get(0).value());
        assertEquals("colonia", page.figures().get(0).label());
    }

    @Test
    void whoeverHasNoDomainGetsNothing() {
        assertTrue(views.page(ColonyFixture.GAME_ID, 999).isEmpty());
    }

    @Test
    void districtsInUseCountEachDistrictOnceAndNeverTheOrbital() {
        List<ColonyBuilding> built = List.of(
                new ColonyBuilding(home, ColonyLayout.ORBITAL_POSITION, 1, "CON01", 1),
                new ColonyBuilding(home, 2, 1, "CON07", 1),
                new ColonyBuilding(home, 2, 2, "CON07", 2),
                new ColonyBuilding(home, 5, 1, "CON07", 1));
        assertEquals("2 / 11", ColoniesViewService.districts(built, 11));
    }
}
