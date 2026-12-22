package com.microgames.fallenempire.factions.view;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.microgames.fallenempire.factions.Markets;
import com.microgames.fallenempire.factions.rules.MarketRules;
import com.microgames.fallenempire.fleet.FleetOrders;
import com.microgames.fallenempire.fleet.MapFleet;
import com.microgames.fallenempire.fleet.MapFleetRepository;
import com.microgames.fallenempire.game.entities.GamePlayer;
import com.microgames.fallenempire.game.repository.GamePlayerRepository;

/**
 * Panel de mercado de la pantalla de flotas (paso 8.2): para cada flota del jugador parada en el sistema de una
 * estación, la facción, sus precios y lo que puede comprar o vender.
 */
@Service
public class MarketViewService {

    private static final Locale ES = Locale.forLanguageTag("es");

    private final GamePlayerRepository players;
    private final MapFleetRepository fleets;
    private final FleetOrders fleetOrders;
    private final Markets markets;

    public MarketViewService(GamePlayerRepository players, MapFleetRepository fleets, FleetOrders fleetOrders,
                             Markets markets) {
        this.players = players;
        this.fleets = fleets;
        this.fleetOrders = fleetOrders;
        this.markets = markets;
    }

    /** Un recurso a la venta: código y texto con sus dos precios. */
    public record QuoteView(String code, String label) {
    }

    /**
     * Panel de una flota: facción (nombre, color, idea), sistema, precios, si puede comerciar ahora (y por qué no),
     * hueco libre en la bodega y la venta de lo que lleva (vacía si no lleva nada que esta estación compre).
     */
    public record MarketPanel(String faction, String color, String idea, String system, List<QuoteView> quotes,
                              String blocked, int capacity, String space, String cargoSell, String cargoAmount) {
    }

    @Transactional(readOnly = true)
    public Map<Long, MarketPanel> byFleet(long gameId, long userId) {
        Optional<GamePlayer> player = players.findByGameIdAndUserId(gameId, userId);
        if (player.isEmpty()) {
            return Map.of();
        }
        Map<Long, Markets.Station> stations = markets.stations(gameId);
        Map<Long, MarketPanel> out = new LinkedHashMap<>();
        for (MapFleet f : fleets.findByOwnerIdOrderById(player.get().getId())) {
            Markets.Station st = f.moving() ? null : stations.get(f.getSystem().getId());
            if (st != null) {
                out.put(f.getId(), panel(f, st, markets.quotes(st.faction())));
            }
        }
        return out;
    }

    private MarketPanel panel(MapFleet f, Markets.Station st, List<Markets.Quote> quotes) {
        int capacity = fleetOrders.cargoCapacity(f);
        String blocked = f.isEngaged() ? MarketRules.ENGAGED : f.busy() ? MarketRules.BUSY
                : capacity <= 0 ? MarketRules.NO_HOLD : "";
        String sell = "";
        if (f.loaded()) {
            sell = quotes.stream().filter(q -> q.code().equals(f.getCargoResource())).findFirst()
                    .map(q -> "Vender " + number(f.getCargoAmount()) + " de " + q.name() + " por "
                            + MarketRules.revenue(f.getCargoAmount(), q.sell()) + " créditos")
                    .orElse("");
        }
        double free = Math.max(0, capacity - (f.loaded() ? f.getCargoAmount() : 0));
        List<QuoteView> views = quotes.stream().map(q -> new QuoteView(q.code(), q.name() + " (" + q.tier()
                + ") · compras a " + price(q.buy()) + " · vendes a " + price(q.sell()) + " por " + q.unit())).toList();
        return new MarketPanel(st.faction().getName(), st.faction().getColor(), st.faction().getIdea(),
                st.systemName(), views, blocked, capacity, number(free), sell, number(f.getCargoAmount()));
    }

    static String price(double v) {
        return String.format(ES, "%,.2f", v);
    }

    static String number(double v) {
        return v == Math.rint(v) ? String.format(ES, "%,d", (long) v) : String.format(ES, "%,.2f", v);
    }
}