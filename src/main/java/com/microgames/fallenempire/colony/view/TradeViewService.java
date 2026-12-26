package com.microgames.fallenempire.colony.view;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.ToDoubleFunction;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.microgames.fallenempire.colony.Colony;
import com.microgames.fallenempire.colony.ColonyRepository;
import com.microgames.fallenempire.colony.ColonyStocks;
import com.microgames.fallenempire.colony.rules.StorageLedger;
import com.microgames.fallenempire.economy.catalog.Resource;
import com.microgames.fallenempire.economy.catalog.ResourceRepository;
import com.microgames.fallenempire.economy.catalog.StorageType;
import com.microgames.fallenempire.factions.Markets;
import com.microgames.fallenempire.factions.TradeRoute;
import com.microgames.fallenempire.factions.TradeRouteRepository;
import com.microgames.fallenempire.factions.rules.TradeKind;
import com.microgames.fallenempire.factions.rules.TradeRouteRules;
import com.microgames.fallenempire.game.entities.GameStatus;
import com.microgames.fallenempire.game.rules.ImperialCalendar;

/** Página de comercio de una colonia: las rutas del jugador y lo que puede comprar y vender al Imperio Caído. */
@Service
public class TradeViewService {

    private static final Locale ES = Locale.forLanguageTag("es");

    private final ColonyRepository colonies;
    private final ColonyStocks stocks;
    private final ResourceRepository resources;
    private final Markets markets;
    private final TradeRouteRepository routes;

    public TradeViewService(ColonyRepository colonies, ColonyStocks stocks, ResourceRepository resources,
                            Markets markets, TradeRouteRepository routes) {
        this.colonies = colonies;
        this.stocks = stocks;
        this.resources = resources;
        this.markets = markets;
        this.routes = routes;
    }

    /** La primera colonia del jugador, para entrar al comercio sin elegir una; vacío si no tiene. */
    @Transactional(readOnly = true)
    public Optional<Long> first(DomainFrameService.Owner owner) {
        return colonies.findByOwnerIdOrderById(owner.player().getId()).stream().findFirst()
                .map(c -> ColonyStocks.warehouseOf(c).getId());
    }

    /** El comercio de esa colonia (o de la de su planeta: comparten almacén); vacío si no es del jugador. */
    @Transactional(readOnly = true)
    public Optional<TradeView.Page> page(DomainFrameService.Owner owner, long colonyId) {
        return colonies.findByOwnerIdOrderById(owner.player().getId()).stream()
                .filter(c -> c.getId().equals(colonyId)).findFirst().map(ColonyStocks::warehouseOf)
                .map(root -> page(owner, root));
    }

    private TradeView.Page page(DomainFrameService.Owner owner, Colony root) {
        StorageLedger ledger = stocks.open(root).ledger();
        Map<String, Resource> goods = resources.findAll().stream()
                .collect(Collectors.toMap(Resource::getCode, Function.identity()));
        List<Markets.Quote> quotes = markets.imperialQuotes();
        long now = owner.game().currentGameSeconds(Instant.now());
        List<TradeView.Route> busy = routes.findByOwnerIdOrderById(owner.player().getId()).stream()
                .map(r -> route(r, root, goods, now)).toList();
        return new TradeView.Page(root.getId(), root.getName(), owner.game().getStatus() == GameStatus.RUNNING,
                owner.empire().getCredits(), TradeRouteRules.ROUTES, Math.max(0, TradeRouteRules.ROUTES - busy.size()),
                TradeRouteRules.CAPACITY, ImperialCalendar.duration(TradeRouteRules.SECONDS), busy,
                groups(quotes, goods, Markets.Quote::buy, q -> ledger.shelfRoom(q.code()), true),
                groups(quotes, goods, Markets.Quote::sell, q -> ledger.amount(q.code()), false));
    }

    private static TradeView.Route route(TradeRoute r, Colony here, Map<String, Resource> goods, long now) {
        Resource resource = goods.get(r.getResourceCode());
        return new TradeView.Route(r.getKind() == TradeKind.BUY, r.getKind().getLabel(), r.getResourceCode(),
                resource == null ? r.getResourceCode() : resource.getName(), DomainText.number(r.getAmount()),
                DomainText.number(r.getCredits()), r.getColony().getName(),
                r.getColony().getId().equals(here.getId()),
                TradeRouteRules.percent(r.getStartedAtGameSeconds(), r.getEndsAtGameSeconds(), now),
                ImperialCalendar.date(r.getEndsAtGameSeconds()));
    }

    /** Los recursos por tipo de almacén; {@code all}: también aquellos de los que no se puede mover nada ahora. */
    private static List<TradeView.Group> groups(List<Markets.Quote> quotes, Map<String, Resource> goods,
                                                ToDoubleFunction<Markets.Quote> price,
                                                ToDoubleFunction<Markets.Quote> available, boolean all) {
        List<TradeView.Group> out = new ArrayList<>();
        for (StorageType type : StorageType.values()) {
            List<TradeView.Good> list = quotes.stream()
                    .filter(q -> goods.get(q.code()).getStorageType() == type)
                    .map(q -> good(q, price.applyAsDouble(q), available.applyAsDouble(q)))
                    .filter(g -> all || g.max() > 0).toList();
            if (!list.isEmpty()) {
                out.add(new TradeView.Group(type.getLabel(), list));
            }
        }
        return out;
    }

    private static TradeView.Good good(Markets.Quote q, double price, double available) {
        return new TradeView.Good(q.code(), q.name(), price, String.format(ES, "%.2f", price),
                (int) Math.min(TradeRouteRules.CAPACITY, Math.floor(available)));
    }
}
