package com.microgames.fallenempire.colony;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.IntPredicate;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;

import com.microgames.fallenempire.colony.catalog.ConstructionKind;
import com.microgames.fallenempire.colony.catalog.ConstructionType;
import com.microgames.fallenempire.colony.catalog.ConstructionTypeRepository;
import com.microgames.fallenempire.colony.catalog.DistrictSpecialization;
import com.microgames.fallenempire.colony.rules.BuildCosts;
import com.microgames.fallenempire.colony.rules.BuildRules;
import com.microgames.fallenempire.colony.rules.ColonyLayout;
import com.microgames.fallenempire.colony.rules.DistrictBonus;
import com.microgames.fallenempire.colony.rules.Shares;
import com.microgames.fallenempire.colony.rules.SpecializationRules;
import com.microgames.fallenempire.economy.catalog.Resource;
import com.microgames.fallenempire.economy.catalog.ResourceRepository;
import com.microgames.fallenempire.game.engine.EmpireLog;
import com.microgames.fallenempire.game.engine.GameEventQueue;
import com.microgames.fallenempire.game.engine.LogKind;
import com.microgames.fallenempire.game.entities.Game;
import com.microgames.fallenempire.game.entities.GamePlayer;

/**
 * Obras de las colonias (docs/plan-colonias.md 4.3), con la partida ya bloqueada por quien llama: encargar (se paga
 * al encargar), cancelar (se devuelve), demoler un nivel (gratis, en la misma cola), especializar un edificio o un distrito, empezar la siguiente de la cola y terminar (evento {@link #DONE_EVENT}).
 */
@Component
public class ConstructionOrders {

    /** Tipo del evento de fin de obra; su refId es la obra. */
    public static final String DONE_EVENT = "COLONY_BUILD_DONE";

    private final ConstructionTypeRepository types;
    private final ColonyBuildingRepository buildings;
    private final ColonyConstructionRepository constructions;
    private final EmpireRepository empires;
    private final ColonySites sites;
    private final GameEventQueue events;
    private final EmpireLog log;
    private final List<ConstructionEffect> effects;
    private final ColonyStocks stocks;
    private final ResourceRepository resources;

    public ConstructionOrders(ConstructionTypeRepository types, ColonyBuildingRepository buildings,
                              ColonyConstructionRepository constructions, EmpireRepository empires,
                              ColonySites sites, GameEventQueue events, EmpireLog log,
                              List<ConstructionEffect> effects, ColonyStocks stocks, ResourceRepository resources) {
        this.stocks = stocks;
        this.resources = resources;
        this.effects = effects;
        this.types = types;
        this.buildings = buildings;
        this.constructions = constructions;
        this.empires = empires;
        this.sites = sites;
        this.events = events;
        this.log = log;
    }

    /** Encarga una obra en una ranura. Devuelve los errores (vacío = encargada). */
    public List<String> order(Game game, GamePlayer player, Colony colony, int position, int slot, String typeCode,
                              long now) {
        if (!colony.getOwner().getId().equals(player.getId())) {
            return List.of("No es tu colonia.");
        }
        Optional<ConstructionType> type = types.findByCode(typeCode);
        if (type.isEmpty()) {
            return List.of("Esa construcción no existe.");
        }
        Optional<BuildRules.Site> site = sites.site(colony, position, slot);
        if (site.isEmpty()) {
            return List.of("Esa ranura no existe.");
        }
        String problem = BuildRules.placeProblem(type.get(), site.get());
        if (problem == null) {
            problem = BuildRules.insteadProblem(types.findByCode(type.get().getInsteadOf()).orElse(null), site.get());
        }
        if (problem == null) {
            problem = effect(type.get()).map(e -> e.problem(colony)).orElse(null);
        }
        if (problem != null) {
            return List.of(problem);
        }
        List<ColonyConstruction> queue = constructions.findByColonyIdOrderById(colony.getId());
        problem = queueProblem(queue, position, slot);
        if (problem != null) {
            return List.of(problem);
        }
        BuildRules.Occupant occupant = buildings.findByColonyIdAndPositionAndSlot(colony.getId(), position, slot)
                .map(b -> new BuildRules.Occupant(b.getTypeCode(), b.getLevel())).orElse(null);
        problem = BuildRules.slotProblem(type.get(), occupant);
        if (problem == null) {
            problem = BuildRules.uniqueProblem(type.get(), occupant, presentKinds(colony, queue, p -> true));
        }
        if (problem == null) {
            problem = BuildRules.uniqueInDistrictProblem(type.get(), occupant,
                    presentKinds(colony, queue, p -> p == position));
        }
        int level = BuildRules.targetLevel(type.get(), occupant);
        if (problem == null) {
            problem = BuildRules.governmentProblem(type.get(), level, governmentLevel(colony));
        }
        if (problem != null) {
            return List.of(problem);
        }
        long cost = BuildCosts.credits(type.get(), level);
        Optional<Empire> empire = empires.findByPlayerId(player.getId());
        if (empire.isEmpty()) {
            return List.of("No tienes un Dominio en esta partida.");
        }
        if (empire.get().getCredits() < cost) {
            return List.of("No tienes créditos suficientes: cuesta " + cost + ".");
        }
        Map<String, Integer> goods = BuildCosts.goods(type.get(), level);
        problem = goodsProblem(colony, goods);
        if (problem != null) {
            return List.of(problem);
        }
        empire.get().setCredits(empire.get().getCredits() - cost);
        goods.forEach((code, q) -> stocks.take(colony, code, q));
        ColonyConstruction c = constructions.save(new ColonyConstruction(colony, position, slot, typeCode, level,
                cost, format(goods)));
        if (queue.isEmpty()) {
            start(game, c, now);
        }
        return List.of();
    }

    /** Encarga demoler el último nivel de un edificio ({@link BuildCosts#demolitionSeconds}). Devuelve los errores. */
    public List<String> demolish(Game game, GamePlayer player, ColonyBuilding b, long now) {
        Colony colony = b.getColony();
        if (!colony.getOwner().getId().equals(player.getId())) {
            return List.of("No es tu colonia.");
        }
        if (types.findByCode(b.getTypeCode()).filter(t -> !t.getKind().demolishable()).isPresent()) {
            return List.of(BuildRules.NOT_DEMOLISHABLE);
        }
        List<ColonyConstruction> queue = constructions.findByColonyIdOrderById(colony.getId());
        String problem = queueProblem(queue, b.getPosition(), b.getSlot());
        if (problem != null) {
            return List.of(problem);
        }
        ColonyConstruction c = constructions.save(ColonyConstruction.demolition(b));
        if (queue.isEmpty()) {
            start(game, c, now);
        }
        return List.of();
    }

    /** Por qué no cabe otra obra en esa ranura (la cola, llena, o ya hay una en ella), o {@code null}. */
    private static String queueProblem(List<ColonyConstruction> queue, int position, int slot) {
        if (queue.size() >= ColonyLayout.MAX_QUEUE) {
            return "La cola de obras está llena (" + ColonyLayout.MAX_QUEUE + ").";
        }
        return queue.stream().anyMatch(c -> c.getPosition() == position && c.getSlot() == slot)
                ? "Ya hay una obra en esa ranura." : null;
    }

    /** Nivel del centro de gobierno local de la colonia (0 = no tiene). */
    public int governmentLevel(Colony colony) {
        Set<String> governments = types.findAll().stream().filter(t -> t.getKind() == ConstructionKind.LOCAL_GOVERNMENT)
                .map(ConstructionType::getCode).collect(Collectors.toSet());
        return buildings.findByColonyIdOrderById(colony.getId()).stream()
                .filter(b -> governments.contains(b.getTypeCode())).mapToInt(ColonyBuilding::getLevel).max().orElse(0);
    }

    /** La primera mercancía que falta en el almacén, o {@code null}. */
    private String goodsProblem(Colony colony, Map<String, Integer> goods) {
        for (Map.Entry<String, Integer> e : goods.entrySet()) {
            double have = stocks.amount(colony, e.getKey());
            if (have < e.getValue()) {
                String name = resources.findByCode(e.getKey()).map(Resource::getName).orElse(e.getKey());
                return "Faltan mercancías en el almacén: " + name + " (" + (long) Math.floor(have) + " de "
                        + e.getValue() + ").";
            }
        }
        return null;
    }

    private static String format(Map<String, Integer> goods) {
        Map<String, Double> values = new LinkedHashMap<>();
        goods.forEach((code, q) -> values.put(code, q.doubleValue()));
        return Shares.format(values);
    }

    /** Cancela una obra y devuelve su coste (las mercancías, hasta lo que quepa en el almacén); si estaba en marcha, empieza la siguiente. */
    public List<String> cancel(Game game, GamePlayer player, ColonyConstruction c, long now) {
        if (!c.getColony().getOwner().getId().equals(player.getId())) {
            return List.of("No es tu colonia.");
        }
        empires.findByPlayerId(player.getId()).ifPresent(e -> e.setCredits(e.getCredits() + c.getCostCredits()));
        stocks.addAll(c.getColony(), Shares.parse(c.getCostGoods()));
        boolean wasRunning = c.running();
        Colony colony = c.getColony();
        constructions.delete(c);
        if (wasRunning) {
            startNext(game, colony, now);
        }
        return List.of();
    }

    /** Especializa un edificio en una de sus recetas ({@link SpecializationRules}) y cobra el cambio. */
    public List<String> specialize(GamePlayer player, ColonyBuilding b, ColonyEconomy.Catalog catalog, String recipe) {
        ConstructionType t = catalog.types().get(b.getTypeCode());
        List<ColonyEconomy.Line> lines = t == null ? List.of() : catalog.lines(t.getProductionBuilding());
        if (t == null || !SpecializationRules.available(t, lines.size())) {
            return List.of("Ese edificio no se especializa.");
        }
        if (b.getLevel() < SpecializationRules.MIN_LEVEL) {
            return List.of("Un edificio se especializa desde el nivel " + SpecializationRules.MIN_LEVEL + ".");
        }
        if (lines.stream().noneMatch(l -> l.code().equals(recipe))) {
            return List.of("Esa receta no es de este edificio.");
        }
        if (recipe.equals(b.getSpecialization())) {
            return List.of("Ya está especializado en esa receta.");
        }
        String problem = charge(player, SpecializationRules.cost(t, b.getSpecialization()));
        if (problem != null) {
            return List.of(problem);
        }
        b.setSpecialization(recipe);
        return List.of();
    }

    /**
     * Elige la especialización de un distrito en su gobierno de distrito ({@link DistrictBonus}): la primera vez, al momento;
     * cambiarla es una obra más de la cola, que se paga al encargarla.
     */
    public List<String> specializeDistrict(Game game, GamePlayer player, ColonyBuilding office, ConstructionType t,
                                           String choice, long now) {
        Optional<DistrictSpecialization> to = DistrictSpecialization.parse(choice);
        String problem = districtProblem(office, t, to);
        if (problem != null) {
            return List.of(problem);
        }
        if (office.getSpecialization().isEmpty()) {
            problem = charge(player, DistrictBonus.FIRST_CREDITS);
            if (problem != null) {
                return List.of(problem);
            }
            office.setSpecialization(to.get().name());
            return List.of();
        }
        List<ColonyConstruction> queue = constructions.findByColonyIdOrderById(office.getColony().getId());
        problem = queueProblem(queue, office.getPosition(), office.getSlot());
        if (problem == null) {
            problem = charge(player, DistrictBonus.changeCost(t));
        }
        if (problem != null) {
            return List.of(problem);
        }
        ColonyConstruction c = constructions.save(ColonyConstruction.specialization(office, to.get(),
                DistrictBonus.changeCost(t)));
        if (queue.isEmpty()) {
            start(game, c, now);
        }
        return List.of();
    }

    private static String districtProblem(ColonyBuilding office, ConstructionType t, Optional<DistrictSpecialization> to) {
        if (!DistrictBonus.chosenIn(t)) {
            return "Ese edificio no se especializa.";
        }
        if (office.getLevel() < DistrictBonus.MIN_LEVEL) {
            return "Un distrito se especializa con su gobierno de distrito a nivel " + DistrictBonus.MIN_LEVEL + ".";
        }
        if (to.isEmpty()) {
            return "Esa especialización no existe.";
        }
        return to.get().name().equals(office.getSpecialization()) ? "El distrito ya tiene esa especialización." : null;
    }

    /** Cobra esos créditos al jugador. Devuelve por qué no puede pagarlos, o {@code null}. */
    private String charge(GamePlayer player, long cost) {
        Optional<Empire> empire = empires.findByPlayerId(player.getId());
        if (empire.isEmpty()) {
            return "No tienes un Dominio en esta partida.";
        }
        if (cost > 0 && empire.get().getCredits() < cost) {
            return "No tienes créditos suficientes: cuesta " + cost + ".";
        }
        empire.get().setCredits(empire.get().getCredits() - cost);
        return null;
    }

    /** Termina una obra (lo llama el evento): la hace, la quita de la cola y empieza la siguiente. */
    public void complete(Game game, ColonyConstruction c, long at) {
        Colony colony = c.getColony();
        constructions.delete(c);
        if (c.isDemolition()) {
            demolished(game, colony, c, at);
        } else if (c.getSpecialization().isPresent()) {
            districtSpecialized(game, colony, c, c.getSpecialization().get(), at);
        } else {
            built(game, colony, c, at);
        }
        startNext(game, colony, at);
    }

    private void districtSpecialized(Game game, Colony colony, ColonyConstruction c, DistrictSpecialization to, long at) {
        buildings.findByColonyIdAndPositionAndSlot(colony.getId(), c.getPosition(), c.getSlot())
                .ifPresent(b -> b.setSpecialization(to.name()));
        log.add(game, colony.getOwner(), at, LogKind.REPORT, "Distrito especializado en " + colony.getName(),
                "Distrito " + c.getPosition() + ": especialización " + to.getLabel().toLowerCase(Locale.ROOT) + ".");
    }

    /** Sube el edificio (o lo pone, si es nuevo) y lo que pase al terminarlo. */
    private void built(Game game, Colony colony, ColonyConstruction c, long at) {
        Optional<ColonyBuilding> existing = buildings.findByColonyIdAndPositionAndSlot(colony.getId(),
                c.getPosition(), c.getSlot());
        if (existing.isPresent()) {
            existing.get().setLevel(c.getTargetLevel());
        } else {
            buildings.save(new ColonyBuilding(colony, c.getPosition(), c.getSlot(), c.getTypeCode(),
                    c.getTargetLevel()));
        }
        Optional<ConstructionType> type = types.findByCode(c.getTypeCode());
        String name = type.map(ConstructionType::getName).orElse(c.getTypeCode());
        log.add(game, colony.getOwner(), at, LogKind.REPORT, "Obra terminada en " + colony.getName(),
                name + (c.getTargetLevel() > 1 ? " sube al nivel " + c.getTargetLevel() : " ya funciona") + "."
                        + type.filter(t -> t.getStorage() > 0)
                        .map(t -> StorageNotice.built(t.getStorageSpace(), stocks.open(colony).ledger())).orElse(""));
        type.flatMap(this::effect).ifPresent(e -> e.complete(game, colony, at));
    }

    /** Quita el último nivel; sin niveles, el edificio desaparece y su ranura (con su yacimiento) queda libre. */
    private void demolished(Game game, Colony colony, ColonyConstruction c, long at) {
        Optional<ConstructionType> type = types.findByCode(c.getTypeCode());
        buildings.findByColonyIdAndPositionAndSlot(colony.getId(), c.getPosition(), c.getSlot()).ifPresent(b -> {
            if (c.getTargetLevel() <= 0) {
                buildings.delete(b);
            } else {
                lower(b, type, c.getTargetLevel());
            }
        });
        String name = type.map(ConstructionType::getName).orElse(c.getTypeCode());
        log.add(game, colony.getOwner(), at, LogKind.REPORT, "Demolición terminada en " + colony.getName(),
                name + (c.getTargetLevel() > 0 ? " baja al nivel " + c.getTargetLevel() + "."
                        : " ya no existe: su ranura queda libre."));
    }

    /** Baja un edificio a ese nivel, sin lo que ya no puede tener: la especialización y las defensas perdidas de más. */
    private static void lower(ColonyBuilding b, Optional<ConstructionType> type, int level) {
        b.setLevel(level);
        boolean district = type.filter(t -> t.getKind() == ConstructionKind.DISTRICT_OFFICE).isPresent();
        if (level < (district ? DistrictBonus.MIN_LEVEL : SpecializationRules.MIN_LEVEL)) {
            b.setSpecialization("");
        }
        b.setDefenseLost(Math.min(b.getDefenseLost(), level * type.map(ConstructionType::getDefenseUnits).orElse(0)));
    }

    /** Clases de construcción que ya hay en esas posiciones de la colonia, construidas o en obras. */
    private Set<ConstructionKind> presentKinds(Colony colony, List<ColonyConstruction> queue, IntPredicate positions) {
        Map<String, ConstructionType> byCode = new HashMap<>();
        types.findAll().forEach(t -> byCode.put(t.getCode(), t));
        List<String> codes = new ArrayList<>();
        buildings.findByColonyIdOrderById(colony.getId()).stream().filter(b -> positions.test(b.getPosition()))
                .forEach(b -> codes.add(b.getTypeCode()));
        queue.stream().filter(c -> positions.test(c.getPosition())).forEach(c -> codes.add(c.getTypeCode()));
        return BuildRules.kindsOf(codes, byCode);
    }

    private Optional<ConstructionEffect> effect(ConstructionType type) {
        return effects.stream().filter(e -> e.kind() == type.getKind()).findFirst();
    }

    private void startNext(Game game, Colony colony, long at) {
        constructions.findByColonyIdOrderById(colony.getId()).stream().filter(x -> !x.running()).findFirst()
                .ifPresent(next -> start(game, next, at));
    }

    /** Lo que tarda la obra; una demolición, según el nivel que derriba. */
    private static long seconds(ConstructionType t, ColonyConstruction c) {
        if (c.getSpecialization().isPresent()) {
            return DistrictBonus.changeSeconds(t);
        }
        return c.isDemolition() ? BuildCosts.demolitionSeconds(t, c.getTargetLevel() + 1)
                : BuildCosts.seconds(t, c.getTargetLevel());
    }

    private void start(Game game, ColonyConstruction c, long at) {
        long seconds = types.findByCode(c.getTypeCode()).map(t -> seconds(t, c)).orElse(1L);
        c.start(at, seconds);
        events.schedule(game, c.getEndsAtGameSeconds(), DONE_EVENT, c.getId(), "", at);
    }
}