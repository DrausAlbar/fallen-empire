package com.microgames.fallenempire.colony.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.microgames.fallenempire.colony.ColonyRepository;
import com.microgames.fallenempire.economy.ReferencePrices;
import com.microgames.fallenempire.economy.catalog.RecipeInputRepository;
import com.microgames.fallenempire.economy.catalog.RecipeOutputRepository;
import com.microgames.fallenempire.economy.catalog.RecipeRepository;
import com.microgames.fallenempire.economy.catalog.ResourceRepository;
import com.microgames.fallenempire.factions.Markets;
import com.microgames.fallenempire.factions.TradeRoute;
import com.microgames.fallenempire.factions.TradeRouteRepository;
import com.microgames.fallenempire.factions.catalog.FactionRepository;
import com.microgames.fallenempire.factions.rules.TradeKind;
import com.microgames.fallenempire.factions.rules.TradeRouteRules;
import com.microgames.fallenempire.map.GalaxyRepository;
import com.microgames.fallenempire.map.StarSystemRepository;
import com.microgames.fallenempire.testsupport.MemoryTable;

/** Página de comercio: lo que cabe, lo que hay para vender y las rutas ocupadas. */
class TradeViewServiceTest {

    private static final String METAL = "RES063";

    private final DomainViewFixture x = new DomainViewFixture();
    private final MemoryTable<TradeRoute> routes = new MemoryTable<>("fe_trade_route", 1);
    private final TradeViewService service;

    TradeViewServiceTest() {
        ResourceRepository resources = x.f.catalog.economy.resources.repository(ResourceRepository.class);
        Markets markets = new Markets(x.f.galaxies.repository(GalaxyRepository.class),
                x.f.systems.repository(StarSystemRepository.class), x.factions.repository(FactionRepository.class),
                resources, new ReferencePrices(resources, x.f.catalog.economy.recipes.repository(RecipeRepository.class),
                        x.f.catalog.economy.inputs.repository(RecipeInputRepository.class),
                        x.f.catalog.economy.outputs.repository(RecipeOutputRepository.class)));
        service = new TradeViewService(x.f.colonies.repository(ColonyRepository.class), x.f.warehouse, resources, markets,
                routes.repository(TradeRouteRepository.class));
        x.f.put(x.ana, METAL, 250.7);
    }

    private TradeView.Page page() {
        return service.page(owner(), x.ana.getId()).orElseThrow();
    }

    private DomainFrameService.Owner owner() {
        return x.frames.owner(x.f.game.getId(), DomainViewFixture.ANA).orElseThrow();
    }

    private static List<TradeView.Good> goods(List<TradeView.Group> groups) {
        return groups.stream().flatMap(g -> g.goods().stream()).toList();
    }

    @Test
    void itOffersWhatTheEmpireTradesAndSellsOnlyWhatThereIs() {
        TradeView.Page page = page();
        assertEquals(List.of(METAL), goods(page.sell()).stream().map(TradeView.Good::code).toList());
        assertEquals(250, goods(page.sell()).get(0).max(), "solo unidades enteras");
        TradeView.Good buy = goods(page.buy()).stream().filter(g -> g.code().equals(METAL)).findFirst().orElseThrow();
        assertEquals(TradeRouteRules.CAPACITY, buy.max(), "cabe más, pero es lo que lleva una ruta");
        assertTrue(buy.price() > goods(page.sell()).get(0).price());
        assertTrue(goods(page.buy()).stream().anyMatch(g -> g.max() == 0), "también lo que no tiene sitio");
        assertFalse(goods(page.buy()).stream().anyMatch(g -> g.code().equals("RES000")), "el agua no se comercia");
    }

    @Test
    void theBusyRoutesShowWhatTheyCarry() {
        routes.repository(TradeRouteRepository.class)
                .save(new TradeRoute(x.f.game, x.ana.getOwner(), x.ana, TradeKind.BUY, METAL, 200, 900, 0));
        TradeView.Page page = page();
        assertEquals(2, page.free());
        TradeView.Route r = page.routes().get(0);
        assertTrue(r.buying() && r.here());
        assertEquals("200", r.amount());
        assertEquals("900", r.credits());
        assertEquals("Ciclo 1 · Jornada 2", r.ends());
    }

    @Test
    void onlyForTheOwner() {
        assertTrue(service.page(owner(), x.berto.getId()).isEmpty());
        assertEquals(x.ana.getId(), service.first(owner()).orElseThrow());
    }
}
