package com.microgames.fallenempire.colony.view;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Function;
import java.util.function.IntPredicate;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.microgames.fallenempire.colony.Colony;
import com.microgames.fallenempire.colony.ColonyBuilding;
import com.microgames.fallenempire.colony.ColonyBuildingRepository;
import com.microgames.fallenempire.colony.ColonyConstruction;
import com.microgames.fallenempire.colony.ColonyCrews;
import com.microgames.fallenempire.colony.ColonyEconomy;
import com.microgames.fallenempire.colony.ColonyFlows;
import com.microgames.fallenempire.colony.ColonyOutput;
import com.microgames.fallenempire.colony.ColonyConstructionRepository;
import com.microgames.fallenempire.colony.ColonyRepository;
import com.microgames.fallenempire.colony.ColonySites;
import com.microgames.fallenempire.colony.ColonyStock;
import com.microgames.fallenempire.colony.ColonyStocks;
import com.microgames.fallenempire.colony.ColonyStops;
import com.microgames.fallenempire.colony.ColonyStore;
import com.microgames.fallenempire.colony.DistrictBonuses;
import com.microgames.fallenempire.colony.StorageLoss;
import com.microgames.fallenempire.colony.Empire;
import com.microgames.fallenempire.colony.EmpireRepository;
import com.microgames.fallenempire.colony.catalog.ConstructionKind;
import com.microgames.fallenempire.colony.catalog.ConstructionType;
import com.microgames.fallenempire.colony.catalog.ConstructionTypeRepository;
import com.microgames.fallenempire.colony.catalog.DistrictSpecialization;
import com.microgames.fallenempire.colony.catalog.ModifierEffect;
import com.microgames.fallenempire.colony.rules.BuildCosts;
import com.microgames.fallenempire.colony.rules.BuildRules;
import com.microgames.fallenempire.colony.rules.ColonyLayout;
import com.microgames.fallenempire.colony.rules.DistrictBonus;
import com.microgames.fallenempire.colony.rules.EnergyBalance;
import com.microgames.fallenempire.colony.rules.PopulationRules;
import com.microgames.fallenempire.colony.rules.StabilityRules;
import com.microgames.fallenempire.colony.rules.Shares;
import com.microgames.fallenempire.colony.rules.SpecializationRules;
import com.microgames.fallenempire.colony.rules.Workforce;
import com.microgames.fallenempire.colony.rules.ZoneModifiers;
import com.microgames.fallenempire.economy.ReferencePrices;
import com.microgames.fallenempire.economy.catalog.NeedTier;
import com.microgames.fallenempire.economy.catalog.Resource;
import com.microgames.fallenempire.economy.catalog.ResourceRepository;
import com.microgames.fallenempire.game.entities.Game;
import com.microgames.fallenempire.game.entities.GamePlayer;
import com.microgames.fallenempire.game.entities.GameStatus;
import com.microgames.fallenempire.game.repository.GamePlayerRepository;
import com.microgames.fallenempire.game.repository.GameRepository;
import com.microgames.fallenempire.game.rules.ImperialCalendar;
import com.microgames.fallenempire.map.Planet;
import com.microgames.fallenempire.map.PlanetDistrict;
import com.microgames.fallenempire.map.catalog.PlaceCatalog;
import com.microgames.fallenempire.map.catalog.PlaceCatalogLoader;
import com.microgames.fallenempire.map.catalog.DistrictZone;
import com.microgames.fallenempire.map.catalog.PlaceKind;
import com.microgames.fallenempire.map.catalog.RichnessLevel;
import com.microgames.fallenempire.map.catalog.Urbanizability;

/**
 * Pantalla de colonia y resumen del imperio (docs/plan-colonias.md 4.7): solo para el dueño. La colonia enseña su
 * planeta, energía, almacén, distritos con sus ranuras y lo que se puede encargar en cada una, y la cola de obras.
 */
@Service
public class ColonyViewService {

    private final GameRepository games;
    private final GamePlayerRepository players;
    private final EmpireRepository empires;
    private final ColonyRepository colonies;
    private final ColonyBuildingRepository buildings;
    private final ColonyConstructionRepository constructions;
    private final ConstructionTypeRepository types;
    private final ColonySites sites;
    private final ColonyStocks stocks;
    private final ResourceRepository resources;
    private final PlaceCatalogLoader catalogs;
    private final ColonyEconomy economy;
    private final ColonyFlows flows;
    private final ColonyCrews crews;
    private final ColonyStops stops;

    public ColonyViewService(GameRepository games, GamePlayerRepository players, EmpireRepository empires,
                             ColonyRepository colonies, ColonyBuildingRepository buildings,
                             ColonyConstructionRepository constructions, ConstructionTypeRepository types,
                             ColonySites sites, ColonyStocks stocks,
                             ResourceRepository resources, PlaceCatalogLoader catalogs, ColonyEconomy economy,
                             ColonyFlows flows, ColonyCrews crews, ColonyStops stops) {
        this.stops = stops;
        this.crews = crews;
        this.flows = flows;
        this.economy = economy;
        this.games = games;
        this.players = players;
        this.empires = empires;
        this.colonies = colonies;
        this.buildings = buildings;
        this.constructions = constructions;
        this.types = types;
        this.sites = sites;
        this.stocks = stocks;
        this.resources = resources;
        this.catalogs = catalogs;
    }

    /** La pantalla de una colonia del jugador, o vacío si no es suya. */
    @Transactional(readOnly = true)
    public Optional<ColonyViews.ColonyPage> colony(long gameId, long userId, long colonyId) {
        Optional<Owner> owner = owner(gameId, userId);
        Optional<Colony> found = colonies.findById(colonyId)
                .filter(c -> owner.isPresent() && c.getOwner().getId().equals(owner.get().player().getId()));
        if (found.isEmpty()) {
            return Optional.empty();
        }
        Colony colony = found.get();
        PlaceCatalog catalog = catalogs.load();
        Map<String, ConstructionType> byCode = typesByCode();
        Map<String, String> names = resourceNames();
        long now = owner.get().game().currentGameSeconds(Instant.now());
        Planet planet = colony.getPlanet();
        List<Colony> mine = colonies.findByOwnerIdOrderById(owner.get().player().getId());
        List<ColonyConstruction> queue = constructions.findByColonyIdOrderById(colony.getId());
        ColonyEconomy.Catalog eco = economy.catalog();
        ColonyStore store = stocks.open(colony, eco);
        ColonyEconomy.Status status = economy.status(colony, eco);
        EnergyBalance balance = status.energy();
        ColonyFlows.Report report = flows.report(colony, eco);
        FlowCards cards = new FlowCards(report.total(), resources.findAll().stream()
                .collect(Collectors.toMap(Resource::getCode, Function.identity(), (a, b) -> a)))
                .withCredits(taxes(colony) + status.credits(), status.upkeep()).withEnergy(balance);
        Staff staff = new Staff(status, crews.of(colony, eco, status.workforce()), report.buildings(),
                new BuildingCards.Funds(owner.get().empire().getCredits(), stockByCode(colony)),
                stops.ofStore(colony).stream().collect(Collectors.groupingBy(s -> s.building().getId())), cards);
        List<ColonyViews.SiteView> siteViews = siteViews(colony, catalog, byCode, queue, eco, staff, names);
        return Optional.of(new ColonyViews.ColonyPage(head(owner.get()), colony.getId(), colony.getName(),
                planet.getName(), catalog.name(PlaceKind.PLANET, planet.getTypeCode()),
                catalog.name(PlaceKind.SIZE, planet.getSizeCode()), planet.getSystem().getName(),
                catalog.name(PlaceKind.STAR, planet.getSystem().getStarTypeCode()),
                planet.getSystem().getSolarEnergyPercent(), planet.isHabitable(),
                colony.getParent() == null ? null : link(colony.getParent()),
                mine.stream().filter(c -> c.getParent() != null && c.getParent().getId().equals(colony.getId()))
                        .map(ColonyViewService::link).toList(),
                population(colony, status),
                new ColonyViews.Energy(balance.produced(), balance.consumed(), balance.net(),
                        (int) Math.round(balance.coverage() * 100)),
                store(colony, store, cards), siteViews,
                queueViews(queue, byCode, now, names, store), ColonyLayout.MAX_QUEUE,
                colony.isBlockaded(), overview(colony, eco, status, store,
                        new ColonyOverview.Numbers(report.total(), store.ledger(), cards,
                                owner.get().game().getColony().getPulseSeconds()),
                        siteViews, owner.get().empire().getCredits())));
    }

    /** Necesidades, producción, edificios y totales, con el dibujo del planeta. */
    private ColonyViews.Overview overview(Colony colony, ColonyEconomy.Catalog eco, ColonyEconomy.Status status,
                                          ColonyStore store, ColonyOverview.Numbers numbers,
                                          List<ColonyViews.SiteView> siteViews, long credits) {
        Map<NeedTier, Integer> met = Map.of(NeedTier.BASIC, percent(colony.getBasicMet()),
                NeedTier.COMFORT, percent(colony.getComfortMet()), NeedTier.LUXURY, percent(colony.getLuxuryMet()));
        double income = taxes(colony) + status.credits() - status.upkeep();
        ColonyOverview.Power power = new ColonyOverview.Power(status.energy(),
                ColonyStocks.warehouseOf(colony).getEnergyReserve(), store.warehouse().energyReserve());
        return new ColonyViews.Overview(ColonyOverview.needs(eco.needs(), credits, power, numbers, met),
                ColonyOverview.production(eco.needs(), numbers), ColonyOverview.buildings(siteViews),
                ColonyOverview.totals(siteViews), model(colony.getPlanet()), ColonyOverview.signed(income), income < 0);
    }

    private static double taxes(Colony c) {
        return PopulationRules.taxes(c.getPopulation(), c.getLuxuryMet());
    }

    private Map<String, Double> stockByCode(Colony colony) {
        return stocks.stock(colony).stream()
                .collect(Collectors.toMap(ColonyStock::getResourceCode, ColonyStock::getAmount, Double::sum));
    }

    private static ColonyViews.PlanetModel model(Planet p) {
        return new ColonyViews.PlanetModel(AstroVisuals.planetModel(p.getTypeCode()), p.getId(),
                AstroVisuals.star(p.getSystem().getStarTypeCode()), AstroVisuals.planet(p.getTypeCode()));
    }

    private record Owner(Game game, GamePlayer player, Empire empire) {
    }

    private Optional<Owner> owner(long gameId, long userId) {
        Optional<Game> game = games.findById(gameId).filter(g -> g.getColony().hasMap());
        Optional<GamePlayer> player = players.findByGameIdAndUserId(gameId, userId);
        Optional<Empire> empire = player.flatMap(p -> empires.findByPlayerId(p.getId()));
        if (game.isEmpty() || empire.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(new Owner(game.get(), player.get(), empire.get()));
    }

    private static ColonyViews.EmpireHead head(Owner o) {
        Game g = o.game();
        return new ColonyViews.EmpireHead(g.getId(), g.getName(),
                ImperialCalendar.date(g.currentGameSeconds(Instant.now())), o.empire().getCredits(),
                o.empire().getPoints(), g.getStatus() == GameStatus.RUNNING);
    }

    private static ColonyViews.ColonyLink link(Colony c) {
        return new ColonyViews.ColonyLink(c.getId(), c.getName());
    }

    private Map<String, ConstructionType> typesByCode() {
        return types.findAllByOrderByCode().stream()
                .collect(Collectors.toMap(ConstructionType::getCode, Function.identity(), (a, b) -> a,
                        java.util.LinkedHashMap::new));
    }

    private Map<String, String> resourceNames() {
        return resources.findAll().stream()
                .collect(Collectors.toMap(Resource::getCode, Resource::getName, (a, b) -> a));
    }

    private ColonyViews.Store store(Colony colony, ColonyStore store, FlowCards cards) {
        List<ColonyViews.StockLine> lines = stocks.stock(colony).stream()
                .filter(s -> StorageViewService.stock(store.ledger(), s.getResourceCode()) >= 0.5)
                .sorted(Comparator.comparing(ColonyStock::getResourceCode))
                .map(s -> new ColonyViews.StockLine(StorageViewService.number(StorageViewService.stock(store.ledger(), s.getResourceCode())),
                        DomainText.number(StorageViewService.capacity(store.ledger(), s.getResourceCode())),
                        cards.of(s.getResourceCode())))
                .toList();
        return new ColonyViews.Store(Math.round(store.ledger().stored()), store.warehouse().total(),
                colony.getParent() != null, lines);
    }

    private List<ColonyViews.SiteView> siteViews(Colony colony, PlaceCatalog catalog,
                                                 Map<String, ConstructionType> byCode,
                                                 List<ColonyConstruction> queue, ColonyEconomy.Catalog eco,
                                                 Staff staff, Map<String, String> names) {
        List<ColonyBuilding> built = buildings.findByColonyIdOrderById(colony.getId());
        Works works = new Works(byCode, built, queue, DistrictBonuses.of(built, byCode));
        List<ColonyViews.SiteView> out = new ArrayList<>();
        out.add(siteView(colony, new Place(ColonyLayout.ORBITAL_POSITION, "Distrito orbital", List.of(), "",
                ConstructionType.ORBITAL, Map.of()), works, eco, staff, names));
        for (PlanetDistrict d : sites.districts(colony)) {
            Place place = new Place(d.getPosition(), "Distrito " + d.getPosition(),
                    describe(d, catalog, sites.urbanizability(d), works.bonuses().at(d.getPosition())),
                    climate(d, catalog), d.getKindCode(), deposits(d, catalog));
            out.add(siteView(colony, place, works, eco, staff, names));
        }
        return out;
    }

    /** Un distrito para su tarjeta: posición, título, etiquetas, códigos de clima y terreno y yacimientos por ranura. */
    private record Place(int position, String title, List<String> kinds, String climate, String terrain,
                         Map<Integer, Ore> deposits) {
    }

    /** Un yacimiento, con el edificio de producción que lo saca ({@code extractor}). */
    private record Ore(String code, String name, String richness, int stars, String extractor) {

        ColonyViews.Deposit view(boolean covered) {
            return new ColonyViews.Deposit(code, name, richness, stars, covered);
        }
    }

    /** Lo construido y lo encargado en la colonia, con el catálogo de construcciones y lo que da cada gobierno de distrito. */
    private record Works(Map<String, ConstructionType> byCode, List<ColonyBuilding> built,
                         List<ColonyConstruction> queue, DistrictBonuses bonuses) {

        Set<ConstructionKind> present(IntPredicate positions) {
            List<String> codes = new ArrayList<>();
            built.stream().filter(x -> positions.test(x.getPosition())).forEach(x -> codes.add(x.getTypeCode()));
            queue.stream().filter(x -> positions.test(x.getPosition())).forEach(x -> codes.add(x.getTypeCode()));
            return BuildRules.kindsOf(codes, byCode);
        }
    }

    private Map<Integer, Ore> deposits(PlanetDistrict d, PlaceCatalog catalog) {
        Map<Integer, Ore> out = new HashMap<>();
        sites.deposits(d).forEach((slot, s) -> out.put(slot, new Ore(s.getResourceCode(),
                catalog.name(PlaceKind.RESOURCE, s.getResourceCode()),
                catalog.name(PlaceKind.RICHNESS, s.getRichnessCode()), catalog.richness().stream()
                .filter(r -> r.getCode().equals(s.getRichnessCode())).mapToInt(RichnessLevel::getStars).findFirst()
                .orElse(0), sites.extractor(s))));
        return out;
    }

    /** "Templado", "Montaña", "Costa", "Urbanizable: media", "Producción +20 %", "Especialización agrícola +10 %": clima,
     * terreno, características, urbanizabilidad y lo que da su gobierno de distrito. */
    private static List<String> describe(PlanetDistrict d, PlaceCatalog catalog, Urbanizability urbanizability,
                                         DistrictBonus bonus) {
        List<String> out = new ArrayList<>(d.zoneCodes().stream().map(z -> catalog.name(PlaceKind.ZONE, z)).toList());
        out.add(climate(d, catalog).isEmpty() ? 0 : 1, catalog.name(PlaceKind.DISTRICT, d.getKindCode()));
        out.add("Urbanizable: " + urbanizability.getLabel().toLowerCase(java.util.Locale.ROOT));
        if (bonus.general() > 0) {
            out.add("Producción +" + bonus.general() + " %");
        }
        if (bonus.specialization() != null) {
            out.add("Especialización " + lower(bonus.specialization()) + " +" + DistrictBonus.SPECIALIZED_PERCENT + " %");
        }
        return out;
    }

    private static String lower(DistrictSpecialization s) {
        return s.getLabel().toLowerCase(java.util.Locale.ROOT);
    }

    /** Código del clima del distrito (va el primero de sus zonas), o vacío. */
    private static String climate(PlanetDistrict d, PlaceCatalog catalog) {
        return d.zoneCodes().stream().findFirst().flatMap(catalog::zone).filter(DistrictZone::isClimate)
                .map(DistrictZone::getCode).orElse("");
    }

    private ColonyViews.SiteView siteView(Colony colony, Place place, Works works, ColonyEconomy.Catalog eco,
                                          Staff staff, Map<String, String> names) {
        Optional<BuildRules.Site> site = sites.site(colony, place.position());
        int position = place.position();
        OptionContext context = new OptionContext(works.present(p -> true), works.present(p -> p == position),
                eco.modifiers(), governmentLevel(works.built(), works.byCode()), names, staff.funds(),
                works.bonuses().at(position));
        List<ColonyViews.SlotView> slots = new ArrayList<>();
        int capacity = site.map(BuildRules.Site::slots).orElse(0);
        for (int slot = 1; slot <= capacity; slot++) {
            slots.add(slotView(site.get(), slot, place.deposits().get(slot), works, context, eco, staff));
        }
        Set<String> free = slots.stream().filter(s -> s.building().isEmpty() && s.queued().isEmpty())
                .map(ColonyViews.SlotView::menu).collect(Collectors.toCollection(TreeSet::new));
        List<ColonyViews.Menu> menus = free.stream().map(key -> new ColonyViews.Menu(key,
                BuildMenu.of(options(works.byCode(), site.get().withDeposit(key), null, context), works.byCode())))
                .filter(m -> !m.categories().isEmpty()).toList();
        return new ColonyViews.SiteView(position, place.title(), place.kinds(), place.climate(), place.terrain(), slots,
                menus);
    }

    /** Una ranura del sitio, con su yacimiento ({@code ore}, nulo si no tiene). */
    private static ColonyViews.SlotView slotView(BuildRules.Site site, int slot, Ore ore, Works works,
                                                 OptionContext context, ColonyEconomy.Catalog eco, Staff staff) {
        ColonyBuilding b = works.built().stream()
                .filter(x -> x.getPosition() == site.position() && x.getSlot() == slot).findFirst().orElse(null);
        String queued = works.queue().stream()
                .filter(x -> x.getPosition() == site.position() && x.getSlot() == slot).findFirst()
                .map(x -> work(x, works.byCode())).orElse("");
        String extractor = ore == null ? "" : ore.extractor();
        if (b == null) {
            return new ColonyViews.SlotView(slot, 0, "", 0, 0, queued, List.of(), List.of(), "", "", null, null, "", null,
                    List.of(), ore == null ? null : ore.view(false), extractor, null);
        }
        ConstructionType t = works.byCode().get(b.getTypeCode());
        BuildRules.Occupant occupant = new BuildRules.Occupant(b.getTypeCode(), b.getLevel());
        boolean extracting = ore != null && t != null && t.isExtraction() && !t.drawsAmbient();
        return new ColonyViews.SlotView(slot, b.getId(), name(works.byCode(), b.getTypeCode()), b.getLevel(),
                t == null ? 0 : t.getMaxLevel(), queued,
                queued.isEmpty() ? options(works.byCode(), site.withDeposit(extractor), occupant, context) : List.of(),
                recipes(b, t, eco, staff, extracted(t, ore), context.resourceNames()), note(b, t),
                queued.isEmpty() ? limit(t, occupant, context.governmentLevel()) : "", specialization(b, t, eco, queued),
                workers(b, staff.status().workforce()), t == null ? "" : BuildingIcons.of(t),
                BuildingCards.balance(t, b.getLevel(),
                        staff.flows().getOrDefault(b.getId(), ColonyFlows.BuildingFlow.NONE),
                        staff.status().buildings().getOrDefault(b.getId(), ColonyEconomy.Contribution.NONE),
                        staff.cards()),
                BuildingCards.stops(staff.stops().getOrDefault(b.getId(), List.of()), context.resourceNames()),
                ore == null ? null : ore.view(!extracting), extractor, queued.isEmpty() ? demolition(b, t) : null);
    }

    /** Código de lo que saca un extractor en esa ranura (del entorno o de su yacimiento), o vacío. */
    private static String extracted(ConstructionType t, Ore ore) {
        if (t != null && t.drawsAmbient()) {
            return t.getAmbientResource();
        }
        return ore == null ? "" : ore.code();
    }

    /** Demoler el último nivel del edificio, o {@code null} si es de los que no se demuelen. */
    static ColonyViews.Demolition demolition(ColonyBuilding b, ConstructionType t) {
        return t == null || !t.getKind().demolishable() ? null
                : new ColonyViews.Demolition(BuildRules.demolishedLevel(b.getLevel()),
                        ImperialCalendar.duration(BuildCosts.demolitionSeconds(t, b.getLevel())));
    }

    /** Los trabajadores de un edificio, o {@code null} si no tiene espacios de trabajo. */
    private static ColonyViews.Workers workers(ColonyBuilding b, Workforce w) {
        int spaces = w.spaces().getOrDefault(b.getId(), 0);
        return spaces <= 0 ? null
                : new ColonyViews.Workers(w.assignedTo(b.getId()), spaces, b.getWantedWorkers() == null && b.getAllocation().isEmpty());
    }

    /** Lo que enseñan las tarjetas de los edificios: las cuentas de la colonia, los trabajadores de cada receta y lo que
     * produce y gasta cada edificio (por id), lo que hay para pagar obras y lo que tiene parado
     * cada edificio (por id); {@code cards}: las tarjetas flotantes de los recursos. */
    private record Staff(ColonyEconomy.Status status, Map<Long, Map<String, Integer>> crews,
                         Map<Long, ColonyFlows.BuildingFlow> flows, BuildingCards.Funds funds,
                         Map<Long, List<ColonyStops.Stop>> stops, FlowCards cards) {
    }

    private static int governmentLevel(List<ColonyBuilding> built, Map<String, ConstructionType> byCode) {
        return built.stream().filter(b -> byCode.get(b.getTypeCode()) != null
                && byCode.get(b.getTypeCode()).getKind() == ConstructionKind.LOCAL_GOVERNMENT)
                .mapToInt(ColonyBuilding::getLevel).max().orElse(0);
    }

    /** Por qué no se ofrece subir un edificio que aún no está al máximo (el centro de gobierno), o vacío. */
    static String limit(ConstructionType t, BuildRules.Occupant occupant, int governmentLevel) {
        if (t == null || occupant == null || BuildRules.slotProblem(t, occupant) != null) {
            return "";
        }
        String problem = BuildRules.governmentProblem(t, BuildRules.targetLevel(t, occupant), governmentLevel);
        return problem == null ? "" : problem;
    }

    /** La especialización del edificio o, en un gobierno de distrito, la de su distrito; {@code null} si no se especializa. */
    static ColonyViews.Specialization specialization(ColonyBuilding b, ConstructionType t, ColonyEconomy.Catalog eco,
                                                     String queued) {
        if (t != null && DistrictBonus.chosenIn(t)) {
            return districtSpecialization(b, t, queued);
        }
        List<ColonyEconomy.Line> lines = t == null ? List.of() : eco.lines(t.getProductionBuilding());
        if (t == null || !SpecializationRules.available(t, lines.size())) {
            return null;
        }
        boolean open = b.getLevel() >= SpecializationRules.MIN_LEVEL;
        String product = lines.stream().filter(l -> l.code().equals(b.getSpecialization()))
                .map(ColonyEconomy.Line::productName).findFirst().orElse("");
        long cost = SpecializationRules.cost(t, b.getSpecialization());
        String note = !open ? "Se especializa desde el nivel " + SpecializationRules.MIN_LEVEL + "."
                : "+" + percent(SpecializationRules.bonus(b.getLevel())) + " % en la receta elegida"
                        + (cost > 0 ? "; cambiarla cuesta " + cost + " cr." : "; la primera elección es gratis.");
        return new ColonyViews.Specialization(product.isEmpty() ? "" : b.getSpecialization(), product, open, note,
                lines.stream().map(l -> new ColonyViews.Choice(l.code(), l.productName())).toList());
    }

    /** La especialización de un distrito; cerrada mientras haya una obra en su gobierno de distrito. */
    private static ColonyViews.Specialization districtSpecialization(ColonyBuilding office, ConstructionType t,
                                                                     String queued) {
        Optional<DistrictSpecialization> chosen = DistrictSpecialization.parse(office.getSpecialization());
        boolean level = office.getLevel() >= DistrictBonus.MIN_LEVEL;
        String note = !level ? "El distrito se especializa desde el nivel " + DistrictBonus.MIN_LEVEL + "."
                : !queued.isEmpty() ? "Hay una obra en marcha en este edificio."
                : "+" + DistrictBonus.SPECIALIZED_PERCENT + " % para los edificios de la especialización en este distrito"
                        + (chosen.isEmpty() ? "; elegirla cuesta " + DistrictBonus.FIRST_CREDITS + " cr."
                        : "; cambiarla cuesta " + DistrictBonus.changeCost(t) + " cr. y "
                                + ImperialCalendar.duration(DistrictBonus.changeSeconds(t)) + ".");
        return new ColonyViews.Specialization(chosen.map(Enum::name).orElse(""),
                chosen.map(DistrictSpecialization::getLabel).orElse(""), level && queued.isEmpty(), note,
                Arrays.stream(DistrictSpecialization.values()).map(s -> new ColonyViews.Choice(s.name(),
                        s.getLabel() + ": " + s.getBuildings())).toList());
    }

    /** Lo que hace un edificio que no produce: las unidades de defensa en servicio (warfare.rules.DefenseRules) o lo que
     * suma a su distrito; vacío en los demás. */
    private static String note(ColonyBuilding b, ConstructionType type) {
        if (type != null && type.getDistrictProductionPercent() > 0) {
            return "Los edificios de este distrito producen un " + DistrictBonus.general(type, b.getLevel()) + " % más"
                    + DistrictSpecialization.parse(b.getSpecialization()).map(s -> ". Especialización " + lower(s) + ": +"
                            + DistrictBonus.SPECIALIZED_PERCENT + " % en " + s.getBuildings()).orElse("");
        }
        if (type == null || type.getDefenseUnits() <= 0) {
            return "";
        }
        int total = b.getLevel() * type.getDefenseUnits();
        int ready = Math.max(0, total - b.getDefenseLost());
        return ready + " / " + total + " unidades de defensa en servicio";
    }

    private static ColonyViews.Population population(Colony c, ColonyEconomy.Status s) {
        Workforce w = s.workforce();
        int next = (int) Math.ceil((w.groups() + 1) * (double) Workforce.GROUP_SIZE - c.getPopulation());
        return new ColonyViews.Population(Math.round(c.getPopulation()), Math.round(s.capacity()), w.groups(),
                Workforce.groupsOf(s.capacity()), w.workers(), w.idle(), w.totalSpaces(), next, percent(c.getBasicMet()), percent(c.getComfortMet()), percent(c.getLuxuryMet()),
                stability(c), String.format(java.util.Locale.ROOT, "%.1f", taxes(c)),
                String.format(java.util.Locale.ROOT, "%.1f − %.1f", s.credits(), s.upkeep()));
    }

    /** "Produce al 80 %; la población crece × 1. Va hacia 80". */
    static ColonyViews.Stability stability(Colony c) {
        double now = c.getStability();
        double target = StabilityRules.target(c.getBasicMet(), c.getComfortMet(), c.getLuxuryMet());
        double growth = StabilityRules.growth(now);
        String people = growth > 0 ? "la población crece × " + String.format(java.util.Locale.of("es"), "%.1f", growth)
                : "la población no crece";
        String trend = Math.round(target) == Math.round(now) ? "Se mantiene" : "Va hacia " + Math.round(target);
        return new ColonyViews.Stability((int) Math.round(now), "Produce al " + percent(StabilityRules.production(now))
                + " %; " + people + ". " + trend, growth <= 0);
    }

    private static int percent(double v) {
        return (int) Math.round(v * 100);
    }

    /** Las producciones de un edificio, con sus trabajadores y su lote en curso: sus recetas o, si no tiene, lo que extrae
     * ({@code sourceCode}, de su yacimiento o del entorno) o la energía que genera. */
    private static List<ColonyViews.RecipeCrew> recipes(ColonyBuilding b, ConstructionType t,
                                                        ColonyEconomy.Catalog eco, Staff staff,
                                                        String sourceCode, Map<String, String> names) {
        if (t == null || t.getProductionBuilding() == null || t.getProductionBuilding().isEmpty()) {
            return List.of();
        }
        List<ColonyEconomy.Line> lines = t.isExtraction() ? List.of() : eco.lines(t.getProductionBuilding());
        if (lines.isEmpty()) {
            String code = t.isExtraction() ? sourceCode : t.getEnergy() > 0 ? ReferencePrices.ENERGY : "";
            return code.isEmpty() ? List.of() : List.of(new ColonyViews.RecipeCrew("", code,
                    names.getOrDefault(code, code), staff.status().workforce().assignedTo(b.getId()), 0));
        }
        Map<String, Integer> groups = staff.crews().getOrDefault(b.getId(), Map.of());
        Map<String, Double> progress = Shares.parse(b.getProgress());
        return lines.stream().map(l -> new ColonyViews.RecipeCrew(l.code(), l.productCode(), l.productName(),
                groups.getOrDefault(l.code(), 0),
                percent(Math.min(1, progress.getOrDefault(l.code(), 0.0))))).toList();
    }

    /** Lo que se puede encargar: en un espacio libre, lo que va en el sitio; en uno ocupado, subir de nivel. */
    static List<ColonyViews.BuildOption> options(Map<String, ConstructionType> byCode, BuildRules.Site site,
                                                 BuildRules.Occupant occupant, Set<ConstructionKind> present) {
        return options(byCode, site, occupant,
                new OptionContext(present, Set.of(), ZoneModifiers.NONE, Integer.MAX_VALUE, Map.of(), BuildingCards.Funds.NONE,
                        DistrictBonus.NONE));
    }

    /**
     * Lo que hace falta saber de la colonia para sus opciones: las clases que ya tiene y las que ya tiene el distrito
     * ({@code here}), los modificadores de zona, el nivel de su centro de gobierno, los nombres de las mercancías del coste, lo que hay
     * para pagarlo y lo que da el gobierno de distrito.
     */
    record OptionContext(Set<ConstructionKind> present, Set<ConstructionKind> here, ZoneModifiers modifiers, int governmentLevel,
                         Map<String, String> resourceNames, BuildingCards.Funds funds, DistrictBonus district) {
    }

    static List<ColonyViews.BuildOption> options(Map<String, ConstructionType> byCode, BuildRules.Site site,
                                                 BuildRules.Occupant occupant, OptionContext context) {
        List<ColonyViews.BuildOption> out = new ArrayList<>();
        for (ConstructionType t : byCode.values()) {
            if (occupant != null && !occupant.typeCode().equals(t.getCode())) {
                continue;
            }
            if (BuildRules.placeProblem(t, site) != null || BuildRules.slotProblem(t, occupant) != null
                    || BuildRules.insteadProblem(byCode.get(t.getInsteadOf()), site) != null
                    || BuildRules.uniqueProblem(t, occupant, context.present()) != null
                    || BuildRules.uniqueInDistrictProblem(t, occupant, context.here()) != null) {
                continue;
            }
            int level = BuildRules.targetLevel(t, occupant);
            if (BuildRules.governmentProblem(t, level, context.governmentLevel()) != null) {
                continue;
            }
            out.add(new ColonyViews.BuildOption(t.getCode(), occupant == null ? t.getName() : "Subir a nivel " + level,
                    BuildingIcons.of(t), level,
                    BuildingCards.costs(t, level, context.funds(), context.resourceNames()),
                    ImperialCalendar.duration(BuildCosts.seconds(t, level)),
                    effects(context, t, level, site.traits())));
        }
        return out;
    }

    /** " + 15 Acero + 10 Placas metálicas" (vacío sin mercancías). */
    static String goods(Map<String, Integer> goods, Map<String, String> names) {
        StringBuilder sb = new StringBuilder();
        goods.forEach((code, q) -> sb.append(" + ").append(q).append(' ').append(names.getOrDefault(code, code)));
        return sb.toString();
    }

    /** Lo que las zonas y la especialización del distrito le suman o le quitan y lo que suma él a su distrito a ese nivel. */
    private static String effects(OptionContext context, ConstructionType t, int level, Collection<String> zones) {
        List<String> out = new ArrayList<>();
        out.add(zoneEffects(context.modifiers(), t.getCode(), zones));
        for (ModifierEffect e : ModifierEffect.values()) {
            int p = context.district().specialized(t, e);
            out.add(p > 0 ? "especialización +" + p + " %" : "");
        }
        out.add(t.getDistrictProductionPercent() > 0
                ? "producción del distrito +" + DistrictBonus.general(t, level) + " %" : "");
        return out.stream().filter(s -> !s.isEmpty()).collect(Collectors.joining(" · "));
    }

    /** "producción +20 % · energía −10 %": efectos de las zonas del distrito sobre esa construcción (vacío si ninguno). */
    static String zoneEffects(ZoneModifiers modifiers, String code, Collection<String> zones) {
        List<String> out = new ArrayList<>();
        for (ModifierEffect e : ModifierEffect.values()) {
            int p = modifiers.percent(code, e, zones);
            if (p != 0) {
                out.add(e.getLabel().toLowerCase(java.util.Locale.ROOT) + (p > 0 ? " +" : " −") + Math.abs(p) + " %");
            }
        }
        return String.join(" · ", out);
    }

    private List<ColonyViews.QueueView> queueViews(List<ColonyConstruction> queue,
                                                   Map<String, ConstructionType> byCode, long now,
                                                   Map<String, String> names, ColonyStore store) {
        return queue.stream().map(c -> new ColonyViews.QueueView(c.getId(),
                queueLabel(c, byCode),
                where(c.getPosition(), c.getSlot()), c.running(),
                c.running() ? ImperialCalendar.duration(Math.max(0, c.getEndsAtGameSeconds() - now)) : "en espera",
                c.isDemolition() ? "" : c.getCostCredits() + " cr" + goods(paidGoods(c), names),
                StorageLoss.text(store.lost(Shares.parse(c.getCostGoods())), names))).toList();
    }

    /** La obra en su ranura: "Mina → nivel 2", "Demolición → nivel 1", "Demolición", "Especialización → Agrícola". */
    static String work(ColonyConstruction c, Map<String, ConstructionType> byCode) {
        if (c.getSpecialization().isPresent()) {
            return "Especialización → " + c.getSpecialization().get().getLabel();
        }
        String what = c.isDemolition() ? "Demolición" : name(byCode, c.getTypeCode());
        return c.getTargetLevel() > 0 ? what + " → nivel " + c.getTargetLevel() : what;
    }

    /** La obra en la cola: "Mina", "Mina · nivel 2", "Demoler Mina · queda a nivel 1", "Gobierno de distrito · especialización
     * agrícola". */
    static String queueLabel(ColonyConstruction c, Map<String, ConstructionType> byCode) {
        String name = name(byCode, c.getTypeCode());
        if (c.isDemolition()) {
            return "Demoler " + name + (c.getTargetLevel() > 0 ? " · queda a nivel " + c.getTargetLevel() : "");
        }
        if (c.getSpecialization().isPresent()) {
            return name + " · especialización " + lower(c.getSpecialization().get());
        }
        return name + (c.getTargetLevel() > 1 ? " · nivel " + c.getTargetLevel() : "");
    }

    private static Map<String, Integer> paidGoods(ColonyConstruction c) {
        Map<String, Integer> out = new java.util.LinkedHashMap<>();
        Shares.parse(c.getCostGoods()).forEach((code, q) -> out.put(code, (int) Math.round(q)));
        return out;
    }

    static String where(int position, int slot) {
        return (position == ColonyLayout.ORBITAL_POSITION ? "Orbital" : "Distrito " + position) + ", ranura " + slot;
    }

    private static String name(Map<String, ConstructionType> byCode, String code) {
        ConstructionType t = byCode.get(code);
        return t == null ? code : t.getName();
    }
}