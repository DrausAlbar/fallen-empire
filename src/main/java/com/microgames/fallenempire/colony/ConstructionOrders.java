package com.microgames.fallenempire.colony;

import java.util.List;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import com.microgames.fallenempire.colony.catalog.ConstructionType;
import com.microgames.fallenempire.colony.catalog.ConstructionTypeRepository;
import com.microgames.fallenempire.colony.rules.BuildRules;
import com.microgames.fallenempire.colony.rules.ColonyLayout;
import com.microgames.fallenempire.game.engine.EmpireLog;
import com.microgames.fallenempire.game.engine.GameEventQueue;
import com.microgames.fallenempire.game.engine.LogKind;
import com.microgames.fallenempire.game.entities.Game;
import com.microgames.fallenempire.game.entities.GamePlayer;

/**
 * Obras de las colonias (docs/plan-colonias.md 4.3), con la partida ya bloqueada por quien llama: encargar (se paga
 * al encargar), cancelar (se devuelve), empezar la siguiente de la cola y terminar (evento {@link #DONE_EVENT}).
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

    public ConstructionOrders(ConstructionTypeRepository types, ColonyBuildingRepository buildings,
                              ColonyConstructionRepository constructions, EmpireRepository empires,
                              ColonySites sites, GameEventQueue events, EmpireLog log) {
        this(types, buildings, constructions, empires, sites, events, log, List.of());
    }

    @Autowired
    public ConstructionOrders(ConstructionTypeRepository types, ColonyBuildingRepository buildings,
                              ColonyConstructionRepository constructions, EmpireRepository empires,
                              ColonySites sites, GameEventQueue events, EmpireLog log,
                              List<ConstructionEffect> effects) {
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
        Optional<BuildRules.Site> site = ColonyLayout.validSlot(position, slot) ? sites.site(colony, position)
                : Optional.empty();
        if (site.isEmpty()) {
            return List.of("Esa ranura no existe.");
        }
        String problem = BuildRules.placeProblem(type.get(), site.get());
        if (problem == null) {
            problem = effect(type.get()).map(e -> e.problem(colony)).orElse(null);
        }
        if (problem != null) {
            return List.of(problem);
        }
        List<ColonyConstruction> queue = constructions.findByColonyIdOrderById(colony.getId());
        if (queue.size() >= ColonyLayout.MAX_QUEUE) {
            return List.of("La cola de obras está llena (" + ColonyLayout.MAX_QUEUE + ").");
        }
        if (queue.stream().anyMatch(c -> c.getPosition() == position && c.getSlot() == slot)) {
            return List.of("Ya hay una obra en esa ranura.");
        }
        BuildRules.Occupant occupant = buildings.findByColonyIdAndPositionAndSlot(colony.getId(), position, slot)
                .map(b -> new BuildRules.Occupant(b.getTypeCode(), b.getLevel())).orElse(null);
        problem = BuildRules.slotProblem(type.get(), occupant);
        if (problem != null) {
            return List.of(problem);
        }
        int level = BuildRules.targetLevel(type.get(), occupant);
        long cost = BuildRules.cost(type.get(), level);
        Optional<Empire> empire = empires.findByPlayerId(player.getId());
        if (empire.isEmpty()) {
            return List.of("No tienes imperio en esta partida.");
        }
        if (empire.get().getCredits() < cost) {
            return List.of("No tienes créditos suficientes: cuesta " + cost + ".");
        }
        empire.get().setCredits(empire.get().getCredits() - cost);
        ColonyConstruction c = constructions.save(new ColonyConstruction(colony, position, slot, typeCode, level,
                cost));
        if (queue.isEmpty()) {
            start(game, c, now);
        }
        return List.of();
    }

    /** Cancela una obra y devuelve su coste; si estaba en marcha, empieza la siguiente. */
    public List<String> cancel(Game game, GamePlayer player, ColonyConstruction c, long now) {
        if (!c.getColony().getOwner().getId().equals(player.getId())) {
            return List.of("No es tu colonia.");
        }
        empires.findByPlayerId(player.getId()).ifPresent(e -> e.setCredits(e.getCredits() + c.getCostCredits()));
        boolean wasRunning = c.running();
        Colony colony = c.getColony();
        constructions.delete(c);
        if (wasRunning) {
            startNext(game, colony, now);
        }
        return List.of();
    }

    /** Termina una obra (lo llama el evento): sube el edificio, la quita de la cola y empieza la siguiente. */
    public void complete(Game game, ColonyConstruction c, long at) {
        Colony colony = c.getColony();
        Optional<ColonyBuilding> existing = buildings.findByColonyIdAndPositionAndSlot(colony.getId(),
                c.getPosition(), c.getSlot());
        if (existing.isPresent()) {
            existing.get().setLevel(c.getTargetLevel());
        } else {
            buildings.save(new ColonyBuilding(colony, c.getPosition(), c.getSlot(), c.getTypeCode(),
                    c.getTargetLevel()));
        }
        constructions.delete(c);
        Optional<ConstructionType> type = types.findByCode(c.getTypeCode());
        String name = type.map(ConstructionType::getName).orElse(c.getTypeCode());
        log.add(game, colony.getOwner(), at, LogKind.REPORT, "Obra terminada en " + colony.getName(),
                name + (c.getTargetLevel() > 1 ? " sube al nivel " + c.getTargetLevel() : " ya funciona") + ".");
        type.flatMap(this::effect).ifPresent(e -> e.complete(game, colony, at));
        startNext(game, colony, at);
    }

    private Optional<ConstructionEffect> effect(ConstructionType type) {
        return effects.stream().filter(e -> e.kind() == type.getKind()).findFirst();
    }

    private void startNext(Game game, Colony colony, long at) {
        constructions.findByColonyIdOrderById(colony.getId()).stream().filter(x -> !x.running()).findFirst()
                .ifPresent(next -> start(game, next, at));
    }

    private void start(Game game, ColonyConstruction c, long at) {
        long seconds = types.findByCode(c.getTypeCode()).map(t -> BuildRules.seconds(t, c.getTargetLevel()))
                .orElse(1L);
        c.start(at, seconds);
        events.schedule(game, c.getEndsAtGameSeconds(), DONE_EVENT, c.getId(), "", at);
    }
}