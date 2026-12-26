package com.microgames.fallenempire.warfare;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.microgames.fallenempire.colony.Colony;
import com.microgames.fallenempire.colony.ColonyRepository;
import com.microgames.fallenempire.colony.Empire;
import com.microgames.fallenempire.colony.EmpireRepository;
import com.microgames.fallenempire.diplomacy.Diplomacy;
import com.microgames.fallenempire.diplomacy.rules.Relations;
import com.microgames.fallenempire.fleet.MapFleet;
import com.microgames.fallenempire.fleet.MapFleetRepository;
import com.microgames.fallenempire.fleet.MapFleetShipRepository;
import com.microgames.fallenempire.game.engine.EmpireLog;
import com.microgames.fallenempire.game.engine.LogKind;
import com.microgames.fallenempire.game.entities.Game;
import com.microgames.fallenempire.game.entities.GamePlayer;
import com.microgames.fallenempire.game.repository.GamePlayerRepository;
import com.microgames.fallenempire.game.repository.GameRepository;
import com.microgames.fallenempire.warfare.rules.ProtectionPolicies;
import com.microgames.fallenempire.warfare.rules.ProtectionPolicy;
import com.microgames.fallenempire.warfare.rules.SiegeObjective;
import com.microgames.fallenempire.warfare.rules.SiegeObjectives;
import com.microgames.fallenempire.warfare.rules.ShieldRules;
import com.microgames.fallenempire.warfare.rules.SiegeRules;

/** Órdenes de asedio de la pantalla de flotas (paso 7.5): declarar una intención contra una colonia y levantarla. */
@Service
public class SiegeOrders {

    static final String NO_EMPIRE = "No tienes un Dominio en esa partida.";
    static final String NO_FLEET = "Esa flota no existe o no es tuya.";
    static final String NO_OBJECTIVE = "Ese objetivo de asedio no existe.";
    static final String NO_COLONY = "Esa colonia no existe.";

    private final GameRepository games;
    private final GamePlayerRepository players;
    private final MapFleetRepository fleets;
    private final MapFleetShipRepository ships;
    private final ColonyRepository colonies;
    private final CombatCatalog catalog;
    private final EmpireRepository empires;
    private final Shields shields;
    private final EmpireLog log;

    private final Diplomacy diplomacy;

    /** Sin diplomacia: todos contra todos. */
    public SiegeOrders(GameRepository games, GamePlayerRepository players, MapFleetRepository fleets,
                       MapFleetShipRepository ships, ColonyRepository colonies, CombatCatalog catalog,
                       EmpireRepository empires, Shields shields, EmpireLog log) {
        this(games, players, fleets, ships, colonies, catalog, empires, shields, log, (game, now) -> Relations.freeForAll());
    }

    @Autowired
    public SiegeOrders(GameRepository games, GamePlayerRepository players, MapFleetRepository fleets,
                       MapFleetShipRepository ships, ColonyRepository colonies, CombatCatalog catalog,
                       EmpireRepository empires, Shields shields, EmpireLog log, Diplomacy diplomacy) {
        this.diplomacy = diplomacy;
        this.empires = empires;
        this.shields = shields;
        this.log = log;
        this.games = games;
        this.players = players;
        this.fleets = fleets;
        this.ships = ships;
        this.colonies = colonies;
        this.catalog = catalog;
    }

    /** La protección de una partida. */
    public static ProtectionPolicy protection(Game game) {
        return ProtectionPolicies.forMode(game.getColony().getProtection());
    }

    @Transactional
    public List<String> declare(long gameId, long userId, long fleetId, long colonyId, String objectiveCode) {
        Optional<Game> game = games.findById(gameId);
        Optional<GamePlayer> player = players.findByGameIdAndUserId(gameId, userId);
        if (game.isEmpty() || player.isEmpty()) {
            return List.of(NO_EMPIRE);
        }
        Optional<MapFleet> fleet = own(fleetId, gameId, player.get());
        if (fleet.isEmpty()) {
            return List.of(NO_FLEET);
        }
        Optional<SiegeObjective> objective = SiegeObjectives.REGISTRY.find(objectiveCode);
        if (objective.isEmpty()) {
            return List.of(NO_OBJECTIVE);
        }
        Optional<Colony> colony = colonies.findById(colonyId).filter(c -> c.getGame().getId().equals(gameId));
        if (colony.isEmpty()) {
            return List.of(NO_COLONY);
        }
        MapFleet f = fleet.get();
        Colony c = colony.get();
        long now = game.get().currentGameSeconds(Instant.now());
        boolean hostileHere = diplomacy.relations(gameId, now).hostile(player.get().getId(), c.getOwner().getId())
                && c.getPlanet().getSystem().getId().equals(f.getSystem().getId());
        boolean armed = CombatCatalog.armed(ships.findByFleetIdOrderByClassCode(f.getId()), catalog.load());
        List<String> errors = new ArrayList<>(SiegeRules.declare(!f.moving(), armed, hostileHere, objective.get(),
                protection(game.get())));
        if (Shields.peace(game.get(), now)) {
            errors.add(ShieldRules.PEACE);
        } else if (shields.shielded(game.get(), now).contains(c.getOwner().getId())) {
            errors.add(ShieldRules.TARGET_SHIELDED);
        }
        if (errors.isEmpty()) {
            f.setSiege(objective.get().code(), c.getId());
            dropNewcomerShield(game.get(), player.get(), now);
        }
        return errors;
    }

    @Transactional
    public List<String> lift(long gameId, long userId, long fleetId) {
        Optional<GamePlayer> player = players.findByGameIdAndUserId(gameId, userId);
        if (player.isEmpty()) {
            return List.of(NO_EMPIRE);
        }
        Optional<MapFleet> fleet = own(fleetId, gameId, player.get());
        if (fleet.isEmpty()) {
            return List.of(NO_FLEET);
        }
        fleet.get().clearSiege();
        return List.of();
    }

    /** Quien asedia pierde su protección de novato. */
    private void dropNewcomerShield(Game game, GamePlayer player, long now) {
        Optional<Empire> empire = empires.findByPlayerId(player.getId());
        if (empire.isPresent() && empire.get().getProtectedUntilGameSeconds() > now) {
            empire.get().setProtectedUntilGameSeconds(now);
            log.add(game, player, now, LogKind.ALERT, "Pierdes la protección de novato",
                    "Has declarado un asedio: tu Dominio ya no está protegido.");
        }
    }

    private Optional<MapFleet> own(long fleetId, long gameId, GamePlayer player) {
        return fleets.findById(fleetId).filter(f -> f.getGame().getId().equals(gameId)
                && f.getOwner().getId().equals(player.getId()));
    }
}