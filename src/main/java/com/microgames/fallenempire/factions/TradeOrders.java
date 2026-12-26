package com.microgames.fallenempire.factions;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.microgames.fallenempire.colony.Empire;
import com.microgames.fallenempire.colony.EmpireRepository;
import com.microgames.fallenempire.factions.rules.MarketRules;
import com.microgames.fallenempire.fleet.FleetOrders;
import com.microgames.fallenempire.fleet.MapFleet;
import com.microgames.fallenempire.fleet.MapFleetRepository;
import com.microgames.fallenempire.game.engine.EmpireLog;
import com.microgames.fallenempire.game.engine.LogKind;
import com.microgames.fallenempire.game.entities.Game;
import com.microgames.fallenempire.game.entities.GamePlayer;
import com.microgames.fallenempire.game.repository.GamePlayerRepository;
import com.microgames.fallenempire.game.repository.GameRepository;

/**
 * Comprar y vender en una estación de mercado desde la pantalla de flotas (paso 8.2): la mercancía entra o sale de la
 * bodega de la flota y los créditos del imperio pagan o cobran al momento.
 */
@Service
public class TradeOrders {

    static final String NO_EMPIRE = "No tienes un Dominio en esa partida.";
    static final String NO_FLEET = "Esa flota no existe o no es tuya.";

    private final GameRepository games;
    private final GamePlayerRepository players;
    private final MapFleetRepository fleets;
    private final FleetOrders fleetOrders;
    private final EmpireRepository empires;
    private final Markets markets;
    private final EmpireLog log;

    public TradeOrders(GameRepository games, GamePlayerRepository players, MapFleetRepository fleets,
                       FleetOrders fleetOrders, EmpireRepository empires, Markets markets, EmpireLog log) {
        this.games = games;
        this.players = players;
        this.fleets = fleets;
        this.fleetOrders = fleetOrders;
        this.empires = empires;
        this.markets = markets;
        this.log = log;
    }

    /** Lo que necesita una operación: partida, jugador, imperio, flota, estación y precio del recurso. */
    private record Deal(Game game, GamePlayer player, Empire empire, MapFleet fleet, Markets.Station station,
                        Optional<Markets.Quote> quote) {
    }

    /** La operación, o los errores que la impiden. */
    private record Found(Deal deal, List<String> errors) {

        static Found fail(String error) {
            return new Found(null, List.of(error));
        }
    }

    @Transactional
    public List<String> buy(long gameId, long userId, long fleetId, String resourceCode, double amount) {
        Found found = deal(gameId, userId, fleetId, resourceCode);
        if (found.deal() == null) {
            return found.errors();
        }
        Deal d = found.deal();
        MapFleet f = d.fleet();
        double unit = d.quote().map(Markets.Quote::buy).orElse(0.0);
        long cost = MarketRules.cost(amount, unit);
        List<String> errors = MarketRules.buy(state(f), d.quote().isPresent(), resourceCode, amount, cost,
                d.empire().getCredits());
        if (errors.isEmpty()) {
            double held = resourceCode.equals(f.getCargoResource()) ? f.getCargoAmount() : 0;
            f.load(resourceCode, held + amount);
            d.empire().setCredits(d.empire().getCredits() - cost);
            log.add(d.game(), d.player(), now(d.game()), LogKind.REPORT, "Compra en " + d.station().systemName(),
                    f.getName() + " compra " + amount(amount) + " de " + d.quote().get().name() + " a "
                            + d.station().faction().getName() + " por " + cost + " créditos.");
        }
        return errors;
    }

    @Transactional
    public List<String> sell(long gameId, long userId, long fleetId, double amount) {
        Optional<MapFleet> peek = fleets.findById(fleetId);
        String resource = peek.map(MapFleet::getCargoResource).orElse(null);
        Found found = deal(gameId, userId, fleetId, resource);
        if (found.deal() == null) {
            return found.errors();
        }
        Deal d = found.deal();
        MapFleet f = d.fleet();
        List<String> errors = MarketRules.sell(state(f), d.quote().isPresent(), amount);
        if (errors.isEmpty()) {
            long revenue = MarketRules.revenue(amount, d.quote().get().sell());
            f.keepCargo(f.getCargoAmount() - amount);
            d.empire().setCredits(d.empire().getCredits() + revenue);
            log.add(d.game(), d.player(), now(d.game()), LogKind.REPORT, "Venta en " + d.station().systemName(),
                    f.getName() + " vende " + amount(amount) + " de " + d.quote().get().name() + " a "
                            + d.station().faction().getName() + " por " + revenue + " créditos.");
        }
        return errors;
    }

    private Found deal(long gameId, long userId, long fleetId, String resourceCode) {
        Optional<Game> game = games.findById(gameId);
        Optional<GamePlayer> player = players.findByGameIdAndUserId(gameId, userId);
        Optional<Empire> empire = player.flatMap(p -> empires.findByPlayerId(p.getId()));
        if (game.isEmpty() || player.isEmpty() || empire.isEmpty()) {
            return Found.fail(NO_EMPIRE);
        }
        Optional<MapFleet> fleet = fleets.findById(fleetId).filter(f -> f.getGame().getId().equals(gameId)
                && f.getOwner().getId().equals(player.get().getId()));
        if (fleet.isEmpty()) {
            return Found.fail(NO_FLEET);
        }
        Markets.Station station = markets.stations(gameId).get(fleet.get().getSystem().getId());
        if (station == null) {
            return Found.fail(MarketRules.NO_MARKET);
        }
        Optional<Markets.Quote> quote = resourceCode == null ? Optional.empty()
                : markets.quotes(station.faction()).stream().filter(q -> q.code().equals(resourceCode)).findFirst();
        return new Found(new Deal(game.get(), player.get(), empire.get(), fleet.get(), station, quote), List.of());
    }

    private MarketRules.Fleet state(MapFleet f) {
        return new MarketRules.Fleet(f.moving(), f.isEngaged(), f.busy(), fleetOrders.cargoCapacity(f),
                f.getCargoResource(), f.getCargoAmount());
    }

    private static long now(Game game) {
        return game.currentGameSeconds(Instant.now());
    }

    static String amount(double amount) {
        return amount == Math.rint(amount) ? String.valueOf((long) amount) : String.format(java.util.Locale.ROOT,
                "%.2f", amount);
    }
}