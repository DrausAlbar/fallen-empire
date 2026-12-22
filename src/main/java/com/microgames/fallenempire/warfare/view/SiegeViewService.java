package com.microgames.fallenempire.warfare.view;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.microgames.fallenempire.colony.Colony;
import com.microgames.fallenempire.colony.ColonyRepository;
import com.microgames.fallenempire.diplomacy.Diplomacy;
import com.microgames.fallenempire.diplomacy.rules.Relations;
import com.microgames.fallenempire.fleet.MapFleet;
import com.microgames.fallenempire.fleet.MapFleetRepository;
import com.microgames.fallenempire.game.entities.Game;
import com.microgames.fallenempire.game.entities.GamePlayer;
import com.microgames.fallenempire.game.repository.GamePlayerRepository;
import com.microgames.fallenempire.game.repository.GameRepository;
import com.microgames.fallenempire.colony.Empire;
import com.microgames.fallenempire.colony.EmpireRepository;
import com.microgames.fallenempire.game.rules.ImperialCalendar;
import com.microgames.fallenempire.warfare.Shields;
import com.microgames.fallenempire.warfare.SiegeOrders;
import com.microgames.fallenempire.warfare.rules.ShieldRules;
import com.microgames.fallenempire.warfare.rules.ProtectionPolicy;
import com.microgames.fallenempire.warfare.rules.SiegeObjective;
import com.microgames.fallenempire.warfare.rules.SiegeObjectives;

/** El asedio de cada flota propia parada, para la pantalla de flotas (paso 7.5). */
@Service
public class SiegeViewService {

    private final GameRepository games;
    private final GamePlayerRepository players;
    private final MapFleetRepository fleets;
    private final ColonyRepository colonies;
    private final EmpireRepository empires;

    private final Diplomacy diplomacy;

    public SiegeViewService(GameRepository games, GamePlayerRepository players, MapFleetRepository fleets,
                            ColonyRepository colonies, EmpireRepository empires, Diplomacy diplomacy) {
        this.diplomacy = diplomacy;
        this.empires = empires;
        this.games = games;
        this.players = players;
        this.fleets = fleets;
        this.colonies = colonies;
    }

    /** Un objetivo que se puede declarar: la colonia y el objetivo, con su texto. */
    public record SiegeOption(long colonyId, String objective, String label) {
    }

    /**
     * El asedio de una flota: el que tiene declarado (vacío si ninguno; {@code effective} si ya bloquea), lo que
     * puede declarar y los objetivos que la protección de la partida no permite.
     */
    public record SiegeRow(String current, boolean effective, List<SiegeOption> options, String forbidden) {
    }

    /** Aviso de paz o de protección de novato del jugador; vacío si no hay. */
    @Transactional(readOnly = true)
    public String shieldNote(long gameId, long userId) {
        Optional<Game> game = games.findById(gameId);
        Optional<GamePlayer> player = players.findByGameIdAndUserId(gameId, userId);
        if (game.isEmpty() || player.isEmpty()) {
            return "";
        }
        long now = game.get().currentGameSeconds(Instant.now());
        if (Shields.peace(game.get(), now)) {
            return "Periodo de paz: nadie combate ni asedia durante "
                    + ImperialCalendar.duration(ShieldRules.peaceEnds(game.get().getColony().getPeaceCycles()) - now) + ".";
        }
        Optional<Empire> empire = empires.findByPlayerId(player.get().getId());
        if (SiegeOrders.protection(game.get()).shields() && empire.isPresent()
                && empire.get().getProtectedUntilGameSeconds() > now) {
            return "Protección de novato durante " + ImperialCalendar.duration(empire.get().getProtectedUntilGameSeconds()
                    - now) + ": nadie te ataca ni te asedia. La pierdes si declaras un asedio.";
        }
        return "";
    }

    @Transactional(readOnly = true)
    public Map<Long, SiegeRow> byFleet(long gameId, long userId) {
        Optional<Game> game = games.findById(gameId);
        Optional<GamePlayer> player = players.findByGameIdAndUserId(gameId, userId);
        Map<Long, SiegeRow> out = new TreeMap<>();
        if (game.isEmpty() || player.isEmpty()) {
            return out;
        }
        Long me = player.get().getId();
        Relations relations = diplomacy.relations(gameId, game.get().currentGameSeconds(java.time.Instant.now()));
        ProtectionPolicy protection = SiegeOrders.protection(game.get());
        List<SiegeObjective> usable = new ArrayList<>();
        List<String> forbidden = new ArrayList<>();
        for (SiegeObjective o : SiegeObjectives.REGISTRY.all()) {
            if (o.ready() && protection.allows(o)) {
                usable.add(o);
            } else if (!protection.allows(o)) {
                forbidden.add(o.name());
            }
        }
        List<Colony> all = colonies.findByGameIdOrderById(gameId);
        Map<Long, Colony> byId = new TreeMap<>();
        all.forEach(c -> byId.put(c.getId(), c));
        for (MapFleet f : fleets.findByGameIdOrderById(gameId)) {
            if (!f.getOwner().getId().equals(me) || f.moving()) {
                continue;
            }
            Long system = f.getSystem().getId();
            List<SiegeOption> options = new ArrayList<>();
            for (Colony c : all) {
                if (relations.hostile(me, c.getOwner().getId()) && c.getPlanet().getSystem().getId().equals(system)) {
                    for (SiegeObjective o : usable) {
                        options.add(new SiegeOption(c.getId(), o.code(), o.name() + " " + c.getName()));
                    }
                }
            }
            String current = "";
            boolean effective = false;
            if (f.besieging()) {
                Colony target = byId.get(f.getSiegeColonyId());
                String name = SiegeObjectives.REGISTRY.find(f.getSiegeObjective()).map(SiegeObjective::name)
                        .orElse(f.getSiegeObjective());
                current = name + " " + (target == null ? "?" : target.getName());
                effective = target != null && target.isBlockaded();
            }
            if (!options.isEmpty() || !current.isEmpty()) {
                out.put(f.getId(), new SiegeRow(current, effective, options,
                        options.isEmpty() ? "" : String.join(", ", forbidden)));
            }
        }
        return out;
    }
}