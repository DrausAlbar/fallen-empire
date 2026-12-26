package com.microgames.fallenempire.colony.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;

import com.microgames.fallenempire.map.catalog.DistrictRules;
import com.microgames.fallenempire.colony.Colony;
import com.microgames.fallenempire.colony.ColonyBuilding;
import com.microgames.fallenempire.colony.ColonyBuildingRepository;
import com.microgames.fallenempire.colony.ColonyConstructionRepository;
import com.microgames.fallenempire.colony.ColonyFixture;
import com.microgames.fallenempire.colony.ColonyRepository;
import com.microgames.fallenempire.colony.EmpireRepository;
import com.microgames.fallenempire.colony.catalog.ConstructionCategory;
import com.microgames.fallenempire.colony.catalog.ConstructionType;
import com.microgames.fallenempire.colony.catalog.ConstructionTypeRepository;
import com.microgames.fallenempire.colony.rules.BuildRules;
import com.microgames.fallenempire.colony.rules.ColonyLayout;
import com.microgames.fallenempire.economy.catalog.ResourceFamilyRepository;
import com.microgames.fallenempire.economy.catalog.ResourceRepository;
import com.microgames.fallenempire.game.entities.Game;
import com.microgames.fallenempire.game.repository.GamePlayerRepository;
import com.microgames.fallenempire.game.repository.GameRepository;
import com.microgames.fallenempire.game.rules.ColonyRules;
import com.microgames.fallenempire.map.DistrictSourceRepository;
import com.microgames.fallenempire.map.catalog.DistrictKindRepository;
import com.microgames.fallenempire.map.catalog.GalaxyTemplateRepository;
import com.microgames.fallenempire.map.catalog.PlaceCatalogLoader;
import com.microgames.fallenempire.map.catalog.PlaceWeightRepository;
import com.microgames.fallenempire.map.catalog.PlanetSizeRepository;
import com.microgames.fallenempire.map.catalog.PlanetTypeRepository;
import com.microgames.fallenempire.map.catalog.RichnessLevelRepository;
import com.microgames.fallenempire.map.catalog.SectorTypeRepository;
import com.microgames.fallenempire.map.catalog.StarTypeRepository;
import com.microgames.fallenempire.map.catalog.TraitTypeRepository;
import com.microgames.fallenempire.testsupport.MemoryTable;

/** Pantalla de colonia y resumen del imperio: solo para el dueño, con sus ranuras, opciones y cola. */
class ColonyViewServiceTest {

    private static final String HEMATITE = "RES002";
    private static final String MINE = "CON07";

    private final ColonyFixture f = new ColonyFixture(2);
    private final Colony home = f.homeColony(100);
    private final ColonyViewService views = service();

    private ColonyViewService service() {
        MemoryTable<Game> games = new MemoryTable<>("fe_game", 1);
        games.repository(GameRepository.class).save(f.game);
        var c = f.catalog;
        PlaceCatalogLoader loader = c.loader();
        return new ColonyViewService(games.repository(GameRepository.class),
                f.players.repository(GamePlayerRepository.class), f.empires.repository(EmpireRepository.class),
                f.colonies.repository(ColonyRepository.class), f.buildings.repository(ColonyBuildingRepository.class),
                f.constructions.repository(ColonyConstructionRepository.class),
                f.types.repository(ConstructionTypeRepository.class), f.sites, f.warehouse,
                c.economy.resources.repository(ResourceRepository.class), loader, f.economy, f.flows, f.crews, f.stops);
    }

    @Test
    void theColonyIsOnlyForItsOwner() {
        var page = views.colony(ColonyFixture.GAME_ID, 100, home.getId()).orElseThrow();
        assertEquals(ColonyRules.STANDARD_STARTING_CREDITS, page.head().credits());
        assertTrue(views.colony(ColonyFixture.GAME_ID, 999, home.getId()).isEmpty());
    }

    @Test
    void theColonyShowsItsOrbitalFirstAndWhatEachSlotAllows() {
        var page = views.colony(ColonyFixture.GAME_ID, 100, home.getId()).orElseThrow();
        var orbital = page.sites().get(0);
        assertEquals(ColonyLayout.ORBITAL_POSITION, orbital.position());
        assertEquals(DistrictRules.ORBITAL_SLOTS, orbital.slots().size());
        assertFalse(menuCodes(orbital).contains(MINE));
        int ore = f.positionWithSource(home, HEMATITE);
        var district = page.sites().stream().filter(s -> s.position() == ore).findFirst().orElseThrow();
        assertEquals(List.of(HEMATITE, HEMATITE), district.deposits().stream().map(ColonyViews.Deposit::code).toList());
        assertTrue(district.deposits().stream().allMatch(d -> d.stars() > 0 && !d.covered()));
        assertTrue(menuCodes(district).contains(MINE));
        assertEquals(List.of("BLD003", "BLD003", ""),
                district.slots().stream().limit(3).map(ColonyViews.SlotView::menu).toList());
        assertFalse(codes(menu(district, "")).contains(MINE), "en un espacio sin yacimiento, sin mina");
        assertTrue(codes(menu(district, "BLD003")).containsAll(codes(menu(district, ""))), "lo demás, igual");
        assertTrue(district.slots().get(0).options().isEmpty(), "lo de un espacio libre está en el menú del distrito");
        assertEquals(List.of("Templado", "Colinas", "Urbanizable: alta"), district.kinds(), "clima, terreno y límite");
        assertEquals("ZON01 TER02", district.climate() + " " + district.terrain(), "los códigos de sus colores");
        assertEquals(" ORB", orbital.climate() + " " + orbital.terrain(), "sin clima, con su paisaje");
        assertEquals("Suelo fértil", page.sites().get(1).kinds().get(2), "las características, después del terreno");
        assertEquals(1 + f.districts.rows().stream().filter(d -> d.getPlanet() == home.getPlanet()).count(),
                page.sites().size());
    }

    private static List<String> menuCodes(ColonyViews.SiteView site) {
        return site.menus().stream().flatMap(m -> codes(m.categories()).stream()).toList();
    }

    private static List<String> codes(List<ColonyViews.BuildCategory> menu) {
        return menu.stream().flatMap(c -> c.options().stream()).map(ColonyViews.BuildOption::code).toList();
    }

    private static List<ColonyViews.BuildCategory> menu(ColonyViews.SiteView site, String key) {
        return site.menus().stream().filter(m -> m.key().equals(key)).findFirst().orElseThrow().categories();
    }

    @Test
    void theBuildMenuGroupsTheBuildingsByCategory() {
        int ore = f.positionWithSource(home, HEMATITE);
        var page = views.colony(ColonyFixture.GAME_ID, 100, home.getId()).orElseThrow();
        var menu = menu(page.sites().stream().filter(s -> s.position() == ore).findFirst().orElseThrow(), "BLD003");
        List<String> order = java.util.Arrays.stream(ConstructionCategory.values()).map(Enum::name).toList();
        List<String> codes = menu.stream().map(ColonyViews.BuildCategory::code).toList();
        assertEquals(codes.stream().sorted(java.util.Comparator.comparing(order::indexOf)).toList(), codes);
        assertTrue(menu.stream().noneMatch(c -> c.options().isEmpty()), "sin categorías vacías");
        var extraction = menu.stream().filter(c -> c.code().equals("EXTRACTION")).findFirst().orElseThrow();
        assertEquals("Extracción y generación", extraction.label());
        var mine = extraction.options().stream().filter(o -> o.code().equals(MINE)).findFirst().orElseThrow();
        assertEquals("Mina", mine.name());
        assertEquals("edificios.svg#edi-mina", mine.icon());
        assertEquals("1500", item(mine.costs(), BuildingCards.CREDITS).amount());
    }

    @Test
    void aFullDistrictHasNoBuildMenu() {
        ColonyBuildingRepository built = f.buildings.repository(ColonyBuildingRepository.class);
        int slots = views.colony(ColonyFixture.GAME_ID, 100, home.getId()).orElseThrow().sites().get(1).slots().size();
        for (int i = 1; i <= slots; i++) {
            built.save(new ColonyBuilding(home, 1, i, "CON03", 1));
        }
        var site = views.colony(ColonyFixture.GAME_ID, 100, home.getId()).orElseThrow().sites().get(1);
        assertEquals(slots, site.built());
        assertTrue(site.menus().isEmpty());
    }

    @Test
    void anOrderAppearsInItsSlotAndInTheQueue() {
        f.supply(home);
        int ore = f.positionWithSource(home, HEMATITE);
        assertEquals(List.of(), f.orders.order(f.game, home.getOwner(), home, ore, 1, MINE, 0));
        var page = views.colony(ColonyFixture.GAME_ID, 100, home.getId()).orElseThrow();
        var slot = page.sites().stream().filter(s -> s.position() == ore).findFirst().orElseThrow().slots().get(0);
        assertTrue(slot.options().isEmpty());
        assertTrue(slot.queued().startsWith("Mina"));
        assertEquals(1, page.queue().size());
        assertTrue(page.queue().get(0).running());
        assertEquals("1500 cr + 15 Metal", page.queue().get(0).cost());
        assertEquals(ColonyViewService.where(ore, 1), page.queue().get(0).where());
    }

    @Test
    void aCoveredDepositADemolitionAndADistrictOfficeAreShown() {
        int ore = f.positionWithSource(home, HEMATITE);
        ColonyBuildingRepository built = f.buildings.repository(ColonyBuildingRepository.class);
        ColonyBuilding store = built.save(new ColonyBuilding(home, ore, 1, "CON03", 2));
        built.save(new ColonyBuilding(home, ore, 2, MINE, 1));
        built.save(new ColonyBuilding(home, ore, 3, "CON47", 1));
        var site = site(ore);
        assertEquals(List.of(true, false), site.deposits().stream().map(ColonyViews.Deposit::covered).toList());
        assertTrue(site.kinds().contains("Producción +10 %"), site.kinds().toString());
        assertEquals("Los edificios de este distrito producen un 10 % más", site.slots().get(2).note());
        assertEquals(1, site.slots().get(0).demolition().level());
        assertEquals(0, site.slots().get(1).demolition().level());
        assertFalse(menuCodes(site).contains("CON47"), "uno por distrito");
        assertTrue(menuCodes(site(1)).contains("CON47"));

        assertEquals(List.of(), f.orders.demolish(f.game, home.getOwner(), store, 0));
        assertEquals("Demolición → nivel 1", site(ore).slots().get(0).queued());
        assertEquals(null, site(ore).slots().get(0).demolition(), "ya encargada");
        var queued = views.colony(ColonyFixture.GAME_ID, 100, home.getId()).orElseThrow().queue().get(0);
        assertEquals("Demoler Almacén general · queda a nivel 1", queued.label());
        assertEquals("", queued.cost());
    }

    @Test
    void theSpecializationOfADistrictIsChosenInItsOffice() {
        ColonyBuildingRepository built = f.buildings.repository(ColonyBuildingRepository.class);
        ColonyBuilding office = built.save(new ColonyBuilding(home, 1, 1, "CON47", 2));
        assertFalse(site(1).slots().get(0).specialization().open());
        office.setLevel(3);
        var choice = site(1).slots().get(0).specialization();
        assertTrue(choice.open());
        assertEquals(5, choice.choices().size());
        assertTrue(choice.note().contains("elegirla cuesta 500 cr."), choice.note());
        office.setSpecialization("FARMING");
        var site = site(1);
        assertTrue(site.kinds().contains("Especialización agrícola +10 %"), site.kinds().toString());
        assertEquals("Agrícola", site.slots().get(0).specialization().label());
        assertTrue(site.slots().get(0).specialization().note().contains("9600 cr."),
                site.slots().get(0).specialization().note());
        var farm = site.menus().stream().flatMap(m -> m.categories().stream()).flatMap(c -> c.options().stream())
                .filter(o -> o.code().equals("CON10")).findFirst().orElseThrow();
        assertTrue(farm.effects().endsWith("especialización +10 %"), farm.effects());

        var type = f.types.rows().stream().filter(t -> t.getCode().equals("CON47")).findFirst().orElseThrow();
        f.empires.rows().get(0).setCredits(1_000_000);
        assertEquals(List.of(), f.orders.specializeDistrict(f.game, home.getOwner(), office, type, "ENERGY", 0));
        assertEquals("Especialización → Energética", site(1).slots().get(0).queued());
        assertFalse(site(1).slots().get(0).specialization().open(), "con el cambio en marcha");
        var queued = views.colony(ColonyFixture.GAME_ID, 100, home.getId()).orElseThrow().queue().get(0);
        assertEquals("Gobierno de distrito · especialización energética", queued.label());
        assertEquals("9600 cr", queued.cost());
    }

    private ColonyViews.SiteView site(int position) {
        return views.colony(ColonyFixture.GAME_ID, 100, home.getId()).orElseThrow().sites().stream()
                .filter(s -> s.position() == position).findFirst().orElseThrow();
    }

    @Test
    void theGovernmentLimitAndTheSpecializationAreShown() {
        f.government(home, 1);
        ColonyBuildingRepository built = f.buildings.repository(ColonyBuildingRepository.class);
        built.save(new ColonyBuilding(home, 1, 1, "CON11", 3));
        built.save(new ColonyBuilding(home, 1, 2, "CON11", 1));
        var slots = views.colony(ColonyFixture.GAME_ID, 100, home.getId()).orElseThrow().sites().stream()
                .filter(s -> s.position() == 1).findFirst().orElseThrow().slots();
        assertTrue(slots.get(0).options().isEmpty());
        assertTrue(slots.get(0).limit().startsWith("El centro de gobierno local limita"));
        assertTrue(slots.get(0).specialization().open());
        assertTrue(slots.get(0).specialization().note().contains("+30 %"), slots.get(0).specialization().note());
        assertFalse(slots.get(1).specialization().open(), "a nivel 1 aún no");
        assertEquals("", slots.get(2).limit(), "una ranura libre no tiene límite que enseñar");
    }

    @Test
    void theOverviewShowsNeedsProductionAndTotals() {
        f.starter.founded(f.game, f.empires.rows().get(0), 0);
        var page = views.colony(ColonyFixture.GAME_ID, 100, home.getId()).orElseThrow();
        var o = page.overview();
        assertEquals(List.of("Básicas", "Confort", "Lujo"), o.needs().stream().map(ColonyViews.NeedGroup::label).toList());
        var basic = o.needs().get(0).rows();
        assertEquals(List.of("Créditos", "Energía", "Agua", "Alimentos procesados"),
                basic.stream().map(r -> r.flow().name()).toList());
        assertEquals(o.income(), basic.get(0).flow().balance(), "los créditos, los primeros");
        assertEquals("", basic.get(0).capacity(), "los créditos no se guardan en el almacén");
        assertEquals("500", basic.get(1).capacity(), "la reserva de energía del centro de gobierno");
        assertEquals("300", basic.get(3).capacity());
        assertEquals("0", basic.get(3).flow().produced());
        assertEquals("0,6", basic.get(3).flow().consumed(), "300 habitantes × 2 / 1000");
        assertEquals("mal", basic.get(3).flow().state(), "nadie los fabrica todavía");
        assertTrue(o.notices().contains(basic.get(3)), "el aviso sale también bajo los recursos");
        assertTrue(o.notices().stream().noneMatch(r -> r.note().isEmpty()));
        assertTrue(basic.get(3).note().startsWith("se agota en"), basic.get(3).note());
        var ore = o.production().stream().filter(r -> r.flow().name().equals("Hematita")).findFirst().orElseThrow();
        assertEquals("0", ore.flow().consumed(), "nadie la gasta");
        assertEquals("+" + ore.flow().produced(), ore.flow().balance());
        assertEquals("100", ore.capacity(), "el depósito de la mina");
        assertEquals(f.buildings.rows().stream().filter(b -> b.getColony() == home).count(), o.totals().buildings());
        assertEquals(o.totals().buildings(), o.buildings().size());
        var mine = o.buildings().stream().filter(b -> b.name().equals("Mina")).findFirst().orElseThrow();
        assertEquals("edificios.svg#edi-mina", mine.icon());
        assertEquals("Hematita", mine.balance().produces().get(0).name());
        assertEquals(ore.flow(), mine.balance().produces().get(0).flow(), "la misma tarjeta que arriba");
        assertEquals(List.of("Energía", "Mantenimiento"),
                mine.balance().consumes().stream().map(ColonyViews.Item::name).toList());
        assertEquals(page.sites().size() - 1, o.totals().districts());
        assertTrue(o.totals().slots() > o.totals().buildings());
    }

    /** La tarjeta de la refinería del distrito 1, ranura 2. */
    private ColonyViews.SlotView refineryCard() {
        return views.colony(ColonyFixture.GAME_ID, 100, home.getId()).orElseThrow().sites().stream()
                .filter(s -> s.position() == 1).findFirst().orElseThrow().slots().get(1);
    }

    private static ColonyViews.Item item(List<ColonyViews.Item> items, String code) {
        return items.stream().filter(i -> i.code().equals(code)).findFirst().orElseThrow();
    }

    @Test
    void theCardShowsWhatTheBuildingMakesSpendsAndCosts() {
        f.starter.founded(f.game, f.empires.rows().get(0), 0);
        f.buildings.rows().stream().filter(b -> b.getColony() == home && b.getTypeCode().equals("CON27"))
                .forEach(b -> b.setLevel(2));
        ColonyBuilding refinery = new ColonyBuilding(home, 1, 2, "CON11", 1);
        refinery.setAllocation("REC001=2");
        refinery.setWantedWorkers(2);
        f.buildings.repository(ColonyBuildingRepository.class).save(refinery);

        var starved = refineryCard();
        assertEquals("edificios.svg#edi-metalurgia", starved.icon());
        assertEquals("mal", item(starved.balance().produces(), "RES016").state(), "sin carbono no hay acero");
        assertEquals("mal", item(starved.balance().consumes(), "RES012").state());
        assertEquals("", item(starved.balance().consumes(), "RES063").state(), "hay metal en el almacén");
        assertEquals("4", item(starved.balance().consumes(), "RES001").amount(), "energía");
        assertEquals("5", item(starved.balance().consumes(), BuildingCards.CREDITS).amount(), "mantenimiento");

        f.put(home, "RES012", 1000);
        assertEquals("", item(refineryCard().balance().produces(), "RES016").state());

        var upgrade = refineryCard().options().get(0);
        assertEquals(2, upgrade.level());
        assertEquals("4500", item(upgrade.costs(), BuildingCards.CREDITS).amount());
        assertEquals("", item(upgrade.costs(), BuildingCards.CREDITS).state());
        assertEquals("mal", item(upgrade.costs(), "RES029").state(), "no hay placas metálicas");
    }

    @Test
    void aBuildingWithoutRecipesNamesWhatItsWorkersMake() {
        f.starter.founded(f.game, f.empires.rows().get(0), 0);
        var mine = views.colony(ColonyFixture.GAME_ID, 100, home.getId()).orElseThrow().sites().stream()
                .flatMap(s -> s.slots().stream()).filter(s -> s.building().equals("Mina")).findFirst().orElseThrow();
        assertEquals(1, mine.recipes().size());
        assertEquals("", mine.recipes().get(0).code());
        assertEquals(mine.workers().assigned(), mine.recipes().get(0).groups());
        assertEquals(mine.recipes().get(0).productCode(), mine.balance().produces().get(0).code());
    }

    @Test
    void amountsReadWell() {
        assertEquals("0,6", ColonyOverview.amount(0.6));
        assertEquals("0,02", ColonyOverview.amount(0.015));
        assertEquals("18", ColonyOverview.amount(18.02));
        assertEquals("125", ColonyOverview.amount(125.4));
        assertEquals("+36,5", ColonyOverview.signed(36.5));
        assertEquals("−80", ColonyOverview.signed(-80));
        assertEquals("0", ColonyOverview.signed(0.001));
    }

    @Test
    void anOccupiedSlotOnlyOffersToUpgradeItsBuilding() {
        ConstructionType mine = f.types.rows().stream().filter(t -> t.getCode().equals(MINE)).findFirst()
                .orElseThrow();
        Map<String, ConstructionType> byCode = new LinkedHashMap<>();
        f.types.rows().forEach(t -> byCode.put(t.getCode(), t));
        var site = new BuildRules.Site(3, "TER03", Set.of(), mine.getProductionBuilding(), 3);
        var options = ColonyViewService.options(byCode, site, new BuildRules.Occupant(MINE, 1), Set.of());
        assertEquals(1, options.size());
        assertTrue(options.get(0).name().equals("Subir a nivel 2"));
        assertTrue(ColonyViewService.options(byCode, site, new BuildRules.Occupant(MINE, mine.getMaxLevel()), Set.of())
                .isEmpty());
    }
}
