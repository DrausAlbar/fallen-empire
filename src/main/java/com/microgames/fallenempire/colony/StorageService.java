package com.microgames.fallenempire.colony;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.microgames.fallenempire.colony.catalog.ReserveKind;
import com.microgames.fallenempire.colony.rules.ReserveGoal;
import com.microgames.fallenempire.colony.rules.Warehouse;
import com.microgames.fallenempire.economy.catalog.Resource;
import com.microgames.fallenempire.economy.catalog.ResourceRepository;
import com.microgames.fallenempire.economy.catalog.ResourceScope;
import com.microgames.fallenempire.economy.catalog.StorageType;

/**
 * El reparto del almacén que hace el jugador (docs/almacenes.md): subir y bajar el límite de un recurso,
 * repartir lo que queda libre de un tipo, el objetivo de las reservas de infraestructura y quitar de la lista los recursos que
 * no usa. Gratis y en cualquier momento.
 */
@Service
public class StorageService {

    /** De cuánto en cuánto se puede cambiar un límite. */
    public static final List<Integer> STEPS = List.of(Warehouse.STEP, 100, 1000);
    /** Menos que esto no cuenta como existencias. */
    public static final double EMPTY = 0.05;

    static final String NOT_YOURS = "Ese almacén no es tuyo.";
    static final String NO_RESOURCE = "Ese recurso no se guarda en el almacén.";
    static final String NO_STEP = "Elige cuánto cambia el límite: 10, 100 o 1000.";
    static final String NO_ROOM = "No queda espacio sin repartir para ese recurso.";
    static final String AT_MINIMUM = "El límite no puede bajar más: es lo guardado, lo que está en camino o el depósito de sus edificios.";
    static final String NO_TYPE = "Ese tipo de almacén no se reparte.";
    static final String NOTHING_FREE = "No queda espacio libre de ese tipo.";
    static final String NO_USERS = "No hay recursos de ese tipo en la lista: añade alguno.";
    static final String NO_RESERVE = "Ese recurso no tiene reserva.";
    static final String BAD_GOAL = "Elige uno de los objetivos de la lista.";

    static final String NOT_EMPTY = "Solo se puede quitar un recurso que está a 0.";
    static final String EXPECTED = "No se puede quitar: se produce, está en camino o un edificio lo espera.";

    private final ColonyRepository colonies;
    private final ColonyStocks stocks;
    private final ResourceRepository resources;
    private final ColonyEconomy economy;
    private final ExpectedGoods expected;

    public StorageService(ColonyRepository colonies, ColonyStocks stocks, ResourceRepository resources,
                          ColonyEconomy economy, ExpectedGoods expected) {
        this.economy = economy;
        this.expected = expected;
        this.colonies = colonies;
        this.stocks = stocks;
        this.resources = resources;
    }

    /**
     * Sube ({@code up}) o baja el límite de un recurso hasta {@code step}, lo que se pueda; devuelve los problemas. Subir uno
     * que se había quitado lo devuelve a la lista, aunque no quede espacio que darle.
     */
    @Transactional
    public List<String> change(long gameId, long userId, long colonyId, String code, int step, boolean up) {
        Optional<Colony> colony = own(gameId, userId, colonyId);
        String problem = problem(colony, code, STEPS.contains(step) ? null : NO_STEP);
        if (problem != null) {
            return List.of(problem);
        }
        ColonyStore store = stocks.open(colony.orElseThrow());
        if (up) {
            boolean back = store.unlisted(code);
            if (back) {
                store.line(code).setUnlisted(false);
            }
            return store.ledger().increase(code, step) || back ? List.of() : List.of(NO_ROOM);
        }
        return store.ledger().decrease(code, step) ? List.of() : List.of(AT_MINIMUM);
    }

    /** Reparte a partes iguales, entre los recursos de ese tipo que salen en la página, el espacio suyo que queda libre. */
    @Transactional
    public List<String> share(long gameId, long userId, long colonyId, String type) {
        Optional<Colony> colony = own(gameId, userId, colonyId);
        if (colony.isEmpty()) {
            return List.of(NOT_YOURS);
        }
        Optional<StorageType> chosen = Arrays.stream(StorageType.values())
                .filter(t -> t.name().equals(type) && !t.isInfrastructure()).findFirst();
        if (chosen.isEmpty()) {
            return List.of(NO_TYPE);
        }
        ColonyEconomy.Catalog catalog = economy.catalog();
        ColonyStore store = stocks.open(colony.get(), catalog);
        Set<String> awaited = expected.of(colony.get(), catalog);
        List<String> users = resources.findAll().stream()
                .filter(r -> r.getScope() == ResourceScope.GOOD && r.getStorageType() == chosen.get())
                .map(Resource::getCode).filter(code -> store.listed(code, awaited.contains(code))).sorted().toList();
        if (users.isEmpty()) {
            return List.of(NO_USERS);
        }
        return store.ledger().share(chosen.get(), users) ? List.of() : List.of(NOTHING_FREE);
    }

    /** Cambia hasta dónde se llena la reserva de un recurso antes que el almacén ({@link ReserveGoal}). */
    @Transactional
    public List<String> goal(long gameId, long userId, long colonyId, String code, int goal) {
        Optional<Colony> colony = own(gameId, userId, colonyId);
        if (colony.isEmpty()) {
            return List.of(NOT_YOURS);
        }
        Optional<ReserveKind> kind = ReserveKind.of(code);
        if (kind.isEmpty()) {
            return List.of(NO_RESERVE);
        }
        if (!ReserveGoal.options(kind.get()).contains(goal)) {
            return List.of(BAD_GOAL);
        }
        stocks.open(colony.get()).line(code).setReserveGoal(goal);
        return List.of();
    }

    /**
     * Quita de la lista un recurso que está a 0 y que no se espera ({@link ExpectedGoods}), y deja libre el espacio que tenía
     * asignado. Lo que le dan sus edificios no cambia: si vuelve a haber, se guarda y sale otra vez.
     */
    @Transactional
    public List<String> remove(long gameId, long userId, long colonyId, String code) {
        Optional<Colony> colony = own(gameId, userId, colonyId);
        String problem = problem(colony, code, null);
        if (problem != null) {
            return List.of(problem);
        }
        ColonyEconomy.Catalog catalog = economy.catalog();
        ColonyStore store = stocks.open(colony.orElseThrow(), catalog);
        if (store.amount(code) >= EMPTY) {
            return List.of(NOT_EMPTY);
        }
        if (expected.of(colony.orElseThrow(), catalog).contains(code)) {
            return List.of(EXPECTED);
        }
        ColonyStock line = store.line(code);
        line.setAssigned(0);
        line.setUnlisted(true);
        return List.of();
    }

    private String problem(Optional<Colony> colony, String code, String other) {
        if (colony.isEmpty()) {
            return NOT_YOURS;
        }
        Set<ResourceScope> stored = Set.of(ResourceScope.GOOD);
        if (resources.findByCode(code).filter(r -> stored.contains(r.getScope())).isEmpty()) {
            return NO_RESOURCE;
        }
        return other;
    }

    private Optional<Colony> own(long gameId, long userId, long colonyId) {
        return colonies.findById(colonyId).filter(c -> c.getGame().getId().equals(gameId)
                && c.getOwner().getUserId().equals(userId));
    }
}
