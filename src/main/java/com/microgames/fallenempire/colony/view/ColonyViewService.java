package com.microgames.fallenempire.colony.view;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.microgames.fallenempire.colony.Colony;
import com.microgames.fallenempire.colony.ColonyBuilding;
import com.microgames.fallenempire.colony.ColonyBuildingRepository;
import com.microgames.fallenempire.colony.ColonyConstruction;
import com.microgames.fallenempire.colony.ColonyEconomy;
import com.microgames.fallenempire.colony.ColonyConstructionRepository;
import com.microgames.fallenempire.colony.ColonyRepository;
import com.microgames.fallenempire.colony.ColonySites;
import com.microgames.fallenempire.colony.ColonyStock;
import com.microgames.fallenempire.colony.ColonyStocks;
import com.microgames.fallenempire.colony.Empire;
import com.microgames.fallenempire.colony.EmpireRepository;
import com.microgames.fallenempire.colony.catalog.ConstructionType;
import com.microgames.fallenempire.colony.catalog.ConstructionTypeRepository;
import com.microgames.fallenempire.colony.rules.BuildRules;
import com.microgames.fallenempire.colony.rules.ColonyLayout;
import com.microgames.fallenempire.colony.rules.EnergyBalance;
import com.microgames.fallenempire.colony.rules.PopulationRules;
import com.microgames.fallenempire.colony.rules.Shares;
import com.microgames.fallenempire.economy.catalog.Resource;
import com.microgames.fallenempire.economy.catalog.ResourceRepository;
import com.microgames.fallenempire.game.entities.Game;
import com.microgames.fallenempire.game.entities.GamePlayer;
import com.microgames.fallenempire.game.entities.GameStatus;
import com.microgames.fallenempire.game.repository.GamePlayerRepository;
import com.microgames.fallenempire.game.repository.GameRepository;
import com.microgames.fallenempire.game.rules.ImperialCalendar;
import com.microgames.fallenempire.map.DistrictSource;
import com.microgames.fallenempire.map.DistrictSourceRepository;
import com.microgames.fallenempire.map.Planet;
import com.microgames.fallenempire.map.PlanetDistrict;
import com.microgames.fallenempire.map.catalog.PlaceCatalog;
import com.microgames.fallenempire.map.catalog.PlaceCatalogLoader;
import com.microgames.fallenempire.map.catalog.PlaceKind;
import com.microgames.fallenempire.map.catalog.RichnessLevel;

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
    private final DistrictSourceRepository sources;
    private final ResourceRepository resources;
    private final PlaceCatalogLoader catalogs;
    private final ColonyEconomy economy;

    public ColonyViewService(GameRepository games, GamePlayerRepository players, EmpireRepository empires,
                             ColonyRepository colonies, ColonyBuildingRepository buildings,
                             ColonyConstructionRepository constructions, ConstructionTypeRepository types,
                             ColonySites sites, ColonyStocks stocks, DistrictSourceRepository sources,
                             ResourceRepository resources, PlaceCatalogLoader catalogs, ColonyEconomy economy) {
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
        this.sources = sources;
        this.resources = resources;
        this.catalogs = catalogs;
    }

    /** El resumen del imperio del jugador, o vacío si no tiene imperio en la partida. */
    @Transactional(readOnly = true)
    public Optional<ColonyViews.EmpirePage> empire(long gameId, long userId) {
        Optional<Owner> owner = owner(gameId, userId);
        if (owner.isEmpty()) {
            return Optional.empty();
        }
        ColonyEconomy.Catalog eco = economy.catalog();
        List<ColonyViews.ColonyRow> rows = new ArrayList<>();
        for (Colony c : colonies.findByOwnerIdOrderById(owner.get().player().getId())) {
            Planet p = c.getPlanet();
            rows.add(new ColonyViews.ColonyRow(c.getId(), c.getName(), p.getName(), p.getSystem().getName(),
                    p.isMoon(), buildings.findByColonyIdOrderById(c.getId()).size(),
                    constructions.findByColonyIdOrderById(c.getId()).size(), economy.status(c, eco).energy().net(),
                    Math.round(stocks.stored(c)), stocks.capacity(c)));
        }
        Empire e = owner.get().empire();
        return Optional.of(new ColonyViews.EmpirePage(head(owner.get()), e.getHomeSector().getName(),
                e.getHomePlanet().getName(), rows));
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
        long now = owner.get().game().currentGameSeconds(Instant.now());
        Planet planet = colony.getPlanet();
        List<Colony> mine = colonies.findByOwnerIdOrderById(owner.get().player().getId());
        List<ColonyConstruction> queue = constructions.findByColonyIdOrderById(colony.getId());
        ColonyEconomy.Catalog eco = economy.catalog();
        ColonyEconomy.Status status = economy.status(colony, eco);
        EnergyBalance balance = status.energy();
        return Optional.of(new ColonyViews.ColonyPage(head(owner.get()), colony.getId(), colony.getName(),
                planet.getName(), catalog.name(PlaceKind.PLANET, planet.getTypeCode()),
                catalog.name(PlaceKind.SIZE, planet.getSizeCode()), planet.getSystem().getName(),
                catalog.name(PlaceKind.STAR, planet.getSystem().getStarTypeCode()),
                planet.getSystem().getSolarEnergyPercent(), planet.getHabitabilityPercent(),
                colony.getParent() == null ? null : link(colony.getParent()),
                mine.stream().filter(c -> c.getParent() != null && c.getParent().getId().equals(colony.getId()))
                        .map(ColonyViewService::link).toList(),
                population(colony, status),
                new ColonyViews.Energy(balance.produced(), balance.consumed(), balance.net(),
                        (int) Math.round(balance.coverage() * 100)),
                store(colony), siteViews(colony, catalog, byCode, queue, eco),
                queueViews(queue, byCode, now), ColonyLayout.MAX_QUEUE,
                mine.stream().filter(c -> !c.getId().equals(colony.getId())).map(ColonyViewService::link).toList(),
                colony.isBlockaded()));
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

    private ColonyViews.Store store(Colony colony) {
        Map<String, String> names = resources.findAll().stream()
                .collect(Collectors.toMap(Resource::getCode, Resource::getName, (a, b) -> a));
        List<ColonyViews.StockLine> lines = stocks.stock(colony).stream().filter(s -> s.getAmount() >= 0.5)
                .sorted(Comparator.comparing(ColonyStock::getResourceCode))
                .map(s -> new ColonyViews.StockLine(names.getOrDefault(s.getResourceCode(), s.getResourceCode()),
                        Math.round(s.getAmount())))
                .toList();
        return new ColonyViews.Store(Math.round(stocks.stored(colony)), stocks.capacity(colony),
                colony.getParent() != null, lines);
    }

    private List<ColonyViews.SiteView> siteViews(Colony colony, PlaceCatalog catalog,
                                                 Map<String, ConstructionType> byCode,
                                                 List<ColonyConstruction> queue, ColonyEconomy.Catalog eco) {
        List<ColonyBuilding> built = buildings.findByColonyIdOrderById(colony.getId());
        List<ColonyViews.SiteView> out = new ArrayList<>();
        out.add(siteView(colony, ColonyLayout.ORBITAL_POSITION, "Distrito orbital", List.of(), "", 0, byCode, built,
                queue, eco));
        for (PlanetDistrict d : sites.districts(colony)) {
            Optional<DistrictSource> source = sources.findByDistrictIdOrderById(d.getId()).stream().findFirst();
            String sourceText = source.map(s -> catalog.name(PlaceKind.RESOURCE, s.getResourceCode()) + " · "
                    + catalog.name(PlaceKind.RICHNESS, s.getRichnessCode())).orElse("");
            int stars = source.map(s -> catalog.richness().stream()
                    .filter(r -> r.getCode().equals(s.getRichnessCode())).mapToInt(RichnessLevel::getStars)
                    .findFirst().orElse(0)).orElse(0);
            List<String> kinds = d.kindCodes().stream().map(k -> catalog.name(PlaceKind.DISTRICT, k)).toList();
            out.add(siteView(colony, d.getPosition(), "Distrito " + d.getPosition(), kinds, sourceText, stars,
                    byCode, built, queue, eco));
        }
        return out;
    }

    private ColonyViews.SiteView siteView(Colony colony, int position, String title, List<String> kinds,
                                          String source, int stars, Map<String, ConstructionType> byCode,
                                          List<ColonyBuilding> built, List<ColonyConstruction> queue,
                                          ColonyEconomy.Catalog eco) {
        Optional<BuildRules.Site> site = sites.site(colony, position);
        List<ColonyViews.SlotView> slots = new ArrayList<>();
        for (int slot = 1; slot <= ColonyLayout.slots(position); slot++) {
            int s = slot;
            Optional<ColonyBuilding> b = built.stream().filter(x -> x.getPosition() == position && x.getSlot() == s)
                    .findFirst();
            Optional<ColonyConstruction> q = queue.stream()
                    .filter(x -> x.getPosition() == position && x.getSlot() == s).findFirst();
            BuildRules.Occupant occupant = b.map(x -> new BuildRules.Occupant(x.getTypeCode(), x.getLevel()))
                    .orElse(null);
            List<ColonyViews.BuildOption> options = q.isPresent() || site.isEmpty() ? List.of()
                    : options(byCode, site.get(), occupant);
            ConstructionType bt = b.map(x -> byCode.get(x.getTypeCode())).orElse(null);
            slots.add(new ColonyViews.SlotView(slot, b.map(ColonyBuilding::getId).orElse(0L),
                    b.map(x -> name(byCode, x.getTypeCode())).orElse(""),
                    b.map(ColonyBuilding::getLevel).orElse(0), bt == null ? 0 : bt.getMaxLevel(),
                    q.map(x -> name(byCode, x.getTypeCode()) + " → nivel " + x.getTargetLevel()).orElse(""),
                    options, b.map(x -> recipes(x, bt, eco)).orElse(List.of()),
                    b.map(x -> defense(x, bt)).orElse("")));
        }
        return new ColonyViews.SiteView(position, title, kinds, source, stars, slots);
    }

    /** Unidades de defensa en servicio de un edificio de defensa (warfare.rules.DefenseRules), o vacío. */
    private static String defense(ColonyBuilding b, ConstructionType type) {
        if (type == null || type.getDefenseUnits() <= 0) {
            return "";
        }
        int total = b.getLevel() * type.getDefenseUnits();
        int ready = Math.max(0, total - b.getDefenseLost());
        return ready + " / " + total + " unidades de defensa en servicio";
    }

    private static ColonyViews.Population population(Colony c, ColonyEconomy.Status s) {
        return new ColonyViews.Population(Math.round(c.getPopulation()), Math.round(s.capacity()), Math.round(s.jobs()),
                percent(s.staffing()), percent(c.getBasicMet()), percent(c.getComfortMet()), percent(c.getLuxuryMet()),
                percent(s.stability()), String.format(java.util.Locale.ROOT, "%.1f",
                        PopulationRules.taxes(c.getPopulation(), c.getLuxuryMet())));
    }

    private static int percent(double v) {
        return (int) Math.round(v * 100);
    }

    /** Las recetas de un edificio de producción (no las de extracción), con su parte y su lote en curso. */
    private static List<ColonyViews.RecipeShare> recipes(ColonyBuilding b, ConstructionType t,
                                                         ColonyEconomy.Catalog eco) {
        if (t == null || t.isExtraction() || t.getProductionBuilding() == null || t.getProductionBuilding().isEmpty()) {
            return List.of();
        }
        List<ColonyEconomy.Line> lines = eco.lines(t.getProductionBuilding());
        Map<String, Double> fractions = Shares.fractions(b.getAllocation(),
                lines.stream().map(ColonyEconomy.Line::code).toList());
        Map<String, Double> progress = Shares.parse(b.getProgress());
        return lines.stream().map(l -> new ColonyViews.RecipeShare(l.code(), l.productName(),
                percent(fractions.getOrDefault(l.code(), 0.0)),
                percent(Math.min(1, progress.getOrDefault(l.code(), 0.0))))).toList();
    }

    /** Lo que se puede encargar en la ranura: en una libre, lo que va en el sitio; en una ocupada, subir de nivel. */
    static List<ColonyViews.BuildOption> options(Map<String, ConstructionType> byCode, BuildRules.Site site,
                                                 BuildRules.Occupant occupant) {
        List<ColonyViews.BuildOption> out = new ArrayList<>();
        for (ConstructionType t : byCode.values()) {
            if (occupant != null && !occupant.typeCode().equals(t.getCode())) {
                continue;
            }
            if (BuildRules.placeProblem(t, site) != null || BuildRules.slotProblem(t, occupant) != null) {
                continue;
            }
            int level = BuildRules.targetLevel(t, occupant);
            String what = occupant == null ? t.getName() : "Subir a nivel " + level;
            out.add(new ColonyViews.BuildOption(t.getCode(), what + " · " + BuildRules.cost(t, level) + " cr · "
                    + ImperialCalendar.duration(BuildRules.seconds(t, level))));
        }
        return out;
    }

    private List<ColonyViews.QueueView> queueViews(List<ColonyConstruction> queue,
                                                   Map<String, ConstructionType> byCode, long now) {
        return queue.stream().map(c -> new ColonyViews.QueueView(c.getId(),
                name(byCode, c.getTypeCode()) + (c.getTargetLevel() > 1 ? " · nivel " + c.getTargetLevel() : ""),
                where(c.getPosition(), c.getSlot()), c.running(),
                c.running() ? ImperialCalendar.duration(Math.max(0, c.getEndsAtGameSeconds() - now)) : "en espera",
                c.getCostCredits())).toList();
    }

    static String where(int position, int slot) {
        return (position == ColonyLayout.ORBITAL_POSITION ? "Orbital" : "Distrito " + position) + ", ranura " + slot;
    }

    private static String name(Map<String, ConstructionType> byCode, String code) {
        ConstructionType t = byCode.get(code);
        return t == null ? code : t.getName();
    }
}