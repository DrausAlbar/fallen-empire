package com.microgames.fallenempire.colony.view;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.microgames.fallenempire.colony.Colony;
import com.microgames.fallenempire.colony.ColonyEconomy;
import com.microgames.fallenempire.colony.ColonyFlows;
import com.microgames.fallenempire.colony.ColonyRepository;
import com.microgames.fallenempire.colony.ColonyStocks;
import com.microgames.fallenempire.colony.ColonyStops;
import com.microgames.fallenempire.colony.ColonyStore;
import com.microgames.fallenempire.colony.ExpectedGoods;
import com.microgames.fallenempire.colony.ReserveNeeds;
import com.microgames.fallenempire.colony.StopNotices;
import com.microgames.fallenempire.colony.StorageService;
import com.microgames.fallenempire.colony.catalog.ReserveKind;
import com.microgames.fallenempire.colony.rules.EnergyBalance;
import com.microgames.fallenempire.colony.rules.ReserveGoal;
import com.microgames.fallenempire.colony.rules.StopReason;
import com.microgames.fallenempire.colony.rules.StorageLedger;
import com.microgames.fallenempire.colony.rules.Warehouse;
import com.microgames.fallenempire.economy.ReferencePrices;
import com.microgames.fallenempire.economy.catalog.Resource;
import com.microgames.fallenempire.economy.catalog.ResourceRepository;
import com.microgames.fallenempire.economy.catalog.ResourceScope;
import com.microgames.fallenempire.economy.catalog.ResourceTier;
import com.microgames.fallenempire.economy.catalog.StorageType;
import com.microgames.fallenempire.game.rules.ImperialCalendar;

/** Página de almacenes: el de una colonia (con el de sus lunas), agrupado por tipos (docs/almacenes.md). Solo del dueño. */
@Service
public class StorageViewService {

    /** Desde esta parte del límite se avisa de que está casi lleno. */
    static final int ALMOST_FULL = 90;
    /** Menos que esto no se enseña como existencias ni como flujo. */
    static final double ZERO = StorageService.EMPTY;
    /** Las reservas de agua y energía llevan el color de la infraestructura. */
    private static final int RESERVE_TIER = ResourceTier.T0.ordinal();
    private static final String FULL = "peligro";
    private static final String WARNING = "aviso";
    private static final String NO_SPACE = "No tiene sitio: asígnale un límite";
    private static final String INFRASTRUCTURE = "INFRASTRUCTURE";
    /** Los tipos que se reparten, en el orden de la página. */
    static final List<StorageType> TYPES = Arrays.stream(StorageType.values()).filter(t -> !t.isInfrastructure()).toList();

    private final ColonyRepository colonies;
    private final ColonyStocks stocks;
    private final ColonyEconomy economy;
    private final ColonyFlows flows;
    private final ResourceRepository resources;
    private final ColonyStops stops;
    private final ExpectedGoods expected;

    public StorageViewService(ColonyRepository colonies, ColonyStocks stocks, ColonyEconomy economy, ColonyFlows flows,
                              ResourceRepository resources, ColonyStops stops, ExpectedGoods expected) {
        this.expected = expected;
        this.stops = stops;
        this.colonies = colonies;
        this.stocks = stocks;
        this.economy = economy;
        this.flows = flows;
        this.resources = resources;
    }

    /** El almacén de esa colonia (o de la de su planeta); vacío si no es del jugador. */
    @Transactional(readOnly = true)
    public Optional<StorageView.Page> page(DomainFrameService.Owner owner, long colonyId) {
        List<Colony> mine = colonies.findByOwnerIdOrderById(owner.player().getId());
        return mine.stream().filter(c -> c.getId().equals(colonyId)).findFirst().map(ColonyStocks::warehouseOf)
                .map(root -> page(root, owner.game().getColony().getPulseSeconds()));
    }

    private StorageView.Page page(Colony root, long turnSeconds) {
        ColonyEconomy.Catalog catalog = economy.catalog();
        ColonyStore store = stocks.open(root, catalog);
        StorageLedger ledger = store.ledger();
        Warehouse w = store.warehouse();
        Map<String, ColonyFlows.Flow> net = flows.storeFlows(root, catalog);
        Map<String, String> stopped = stopped(stops.ofStore(root), catalog);
        Set<String> awaited = expected.of(root, catalog);
        List<StorageView.Group> groups = new ArrayList<>();
        List<StorageView.Addable> addable = new ArrayList<>();
        List<Resource> goods = goods(resources);
        FlowCards cards = new FlowCards(net, goods.stream()
                .collect(Collectors.toMap(Resource::getCode, Function.identity())));
        List<StorageView.Reserve> reserves = reserves(root, store, goods, catalog, turnSeconds);
        if (!reserves.isEmpty()) {
            groups.add(new StorageView.Group(INFRASTRUCTURE, "Infraestructura", null, false, false, List.of(), reserves));
        }
        for (StorageType type : TYPES) {
            List<StorageView.Row> rows = new ArrayList<>();
            List<StorageView.Option> hidden = new ArrayList<>();
            for (Resource r : goods.stream().filter(r -> r.getStorageType() == type).toList()) {
                String code = r.getCode();
                if (store.listed(code, awaited.contains(code))) {
                    double flow = net.containsKey(code) ? net.get(code).net() : 0;
                    rows.add(row(ledger, r, flow, cards.of(code), turnSeconds, stopped.getOrDefault(code, ""),
                            ledger.amount(code) < ZERO && !awaited.contains(code)));
                } else {
                    hidden.add(new StorageView.Option(code, r.getName()));
                }
            }
            if (!rows.isEmpty()) {
                groups.add(new StorageView.Group(type.name(), type.getLabel(), space(ledger.used(type), w.pool(type)),
                        ledger.unassigned(type) >= Warehouse.STEP, ledger.used(type) > w.pool(type), rows, List.of()));
            }
            if (!hidden.isEmpty()) {
                addable.add(new StorageView.Addable(type.getLabel(), hidden));
            }
        }
        String moons = String.join(", ", stocks.sharing(root).stream().filter(c -> c.getParent() != null)
                .map(Colony::getName).toList());
        return new StorageView.Page(root.getId(), root.getName(), moons,
                number(ledger.stored()), DomainText.number(w.total()),
                w.general() <= 0 ? null : space(ledger.generalUsed(), w.general()), groups, addable,
                StorageService.STEPS, (int) groups.stream().flatMap(g -> g.rows().stream())
                        .filter(r -> FULL.equals(r.state())).count());
    }

    /** La energía que se produce y se gasta por turno en las colonias que comparten el almacén. */
    private EnergyBalance energy(Colony root, ColonyEconomy.Catalog catalog) {
        List<EnergyBalance> each = stocks.sharing(root).stream().map(c -> economy.status(c, catalog).energy()).toList();
        return new EnergyBalance(each.stream().mapToInt(EnergyBalance::produced).sum(),
                each.stream().mapToInt(EnergyBalance::consumed).sum());
    }

    /** Las mercancías del catálogo, por código. */
    static List<Resource> goods(ResourceRepository resources) {
        return resources.findAll().stream().filter(r -> r.getScope() == ResourceScope.GOOD)
                .sorted(Comparator.comparing(Resource::getCode)).toList();
    }

    /** Los edificios que para cada recurso: "Falta, parados: Refinería (2)". */
    static Map<String, String> stopped(List<ColonyStops.Stop> stops, ColonyEconomy.Catalog catalog) {
        Map<String, String> out = new TreeMap<>();
        for (StopReason reason : StopReason.values()) {
            Map<String, List<String>> byCode = new TreeMap<>();
            stops.stream().filter(s -> s.reason() == reason).forEach(s -> byCode
                    .computeIfAbsent(s.code(), c -> new ArrayList<>()).add(StopNotices.name(catalog, s.building())));
            String text = reason == StopReason.SPACE ? "Sin espacio, parados: " : "Falta, parados: ";
            byCode.forEach((code, names) -> out.merge(code, text + StopNotices.count(names), (a, b) -> a + ". " + b));
        }
        return out;
    }

    static StorageView.Row row(StorageLedger ledger, Resource r, double net, ColonyViews.FlowCard flow,
                               long turnSeconds, String stops, boolean removable) {
        String code = r.getCode();
        double amount = ledger.amount(code);
        double blocked = ledger.blocked(code);
        long limit = ledger.limit(code);
        long own = ledger.warehouse().own(code);
        int percent = limit > 0 ? percent(amount, limit) : amount >= ZERO ? 100 : 0;
        return new StorageView.Row(code, r.getName(), number(amount), DomainText.number(limit),
                own > 0 ? DomainText.number(own) : "", percent, state(ledger, code, percent),
                flow, limit > 0 ? eta(amount, ledger.room(code), net, turnSeconds) : "", ledger.assignable(code) > 0,
                ledger.releasable(code) > 0, limit > 0 || !stops.isEmpty() ? stops : NO_SPACE,
                r.getTier().ordinal(), removable, blocked >= ZERO ? number(blocked) : "");
    }

    /** Lo que hay de un recurso para la colonia: con su reserva, si es de la población. */
    static double stock(StorageLedger ledger, String code) {
        return ledger.amount(code) + (forPeople(code) ? ledger.reserved(code) : 0);
    }

    /** Lo que se puede guardar de un recurso: su límite y, si es de la población, su reserva. */
    static long capacity(StorageLedger ledger, String code) {
        return ledger.limit(code) + (forPeople(code) ? ledger.warehouse().reserve(code) : 0);
    }

    private static boolean forPeople(String code) {
        return ReserveKind.of(code).filter(ReserveKind::isForPeople).isPresent();
    }

    /** La clase del saldo: si gana, si pierde o ninguna. */
    static String netState(double net) {
        return net <= -ZERO ? "mal" : net >= ZERO ? "bien" : "";
    }

    /** Lleno es que ya no entra más, ni en su reserva. */
    static boolean full(StorageLedger ledger, String code) {
        return ledger.amount(code) >= ZERO && ledger.room(code) < ZERO;
    }

    private static String state(StorageLedger ledger, String code, int percent) {
        if (full(ledger, code)) {
            return FULL;
        }
        return ledger.limit(code) == 0 || percent >= ALMOST_FULL ? WARNING : "";
    }

    static String eta(double amount, double room, double net, long turnSeconds) {
        if (net >= ZERO) {
            return room < ZERO ? "lleno" : "lleno en " + time(room / net, turnSeconds);
        }
        if (net <= -ZERO && amount >= ZERO) {
            return "se agota en " + time(amount / -net, turnSeconds);
        }
        return "";
    }

    private static String time(double turns, long turnSeconds) {
        return ImperialCalendar.duration((long) Math.ceil(turns * turnSeconds));
    }

    /** Las reservas de infraestructura que tiene la colonia: las de mercancías y la de energía. */
    private List<StorageView.Reserve> reserves(Colony root, ColonyStore store, List<Resource> goods,
                                               ColonyEconomy.Catalog catalog, long turnSeconds) {
        List<StorageView.Reserve> out = new ArrayList<>();
        Map<String, Double> perCycle = ReserveNeeds.perCycle(stocks.sharing(root), catalog);
        for (ReserveKind kind : ReserveKind.values()) {
            goods.stream().filter(r -> kind.getCodes().contains(r.getCode()))
                    .filter(r -> store.warehouse().reserve(r.getCode()) > 0 || store.ledger().reserved(r.getCode()) >= ZERO)
                    .map(r -> reserve(kind, r, store, perCycle.getOrDefault(r.getCode(), 0.0))).forEach(out::add);
        }
        Warehouse w = store.warehouse();
        if (w.energyReserve() > 0) {
            EnergyBalance energy = energy(root, catalog);
            out.add(new StorageView.Reserve(ReferencePrices.ENERGY, "Energía",
                    space(root.getEnergyReserve(), w.energyReserve()),
                    FlowCards.energy(energy.produced(), energy.consumed()), eta(root.getEnergyReserve(), w.energyReserve() - root.getEnergyReserve(),
                            energy.net(), turnSeconds), "Se carga con la energía que sobra y se gasta sola "
                            + "cuando falta.", RESERVE_TIER, List.of()));
        }
        return out;
    }

    /** {@code perCycle}: lo que gasta de ella la población en un ciclo. */
    private static StorageView.Reserve reserve(ReserveKind kind, Resource r, ColonyStore store, double perCycle) {
        String code = r.getCode();
        double reserved = store.ledger().reserved(code);
        int chosen = store.goal(kind, code);
        String lasts = kind.isForPeople() && perCycle > 0 && reserved >= ZERO
                ? "da para " + ImperialCalendar.duration((long) (reserved / perCycle * ImperialCalendar.CYCLE_SECONDS)) : "";
        return new StorageView.Reserve(code, kind.getCodes().size() > 1 ? r.getName() + " (reserva)" : kind.getLabel(),
                space(reserved, store.warehouse().reserve(code)), null, lasts,
                kind.isForPeople() ? "Solo para la población." : "Los edificios no la gastan.",
                r.getTier().ordinal(), ReserveGoal.options(kind).stream()
                        .map(g -> new StorageView.Goal(g, ReserveGoal.label(g), g == chosen)).toList());
    }

    static StorageView.Space space(double used, long capacity) {
        return new StorageView.Space(number(used), DomainText.number(capacity), percent(used, capacity),
                DomainText.number((long) Math.floor(Math.max(0, capacity - used))));
    }

    private static int percent(double used, double capacity) {
        return capacity <= 0 ? 0 : (int) Math.min(100, Math.round(used * 100 / capacity));
    }

    static String number(double v) {
        return DomainText.number(Math.round(v));
    }
}
