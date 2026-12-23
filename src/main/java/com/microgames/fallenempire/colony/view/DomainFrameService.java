package com.microgames.fallenempire.colony.view;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.microgames.fallenempire.colony.Colony;
import com.microgames.fallenempire.colony.ColonyRepository;
import com.microgames.fallenempire.colony.ColonyStock;
import com.microgames.fallenempire.colony.ColonyStocks;
import com.microgames.fallenempire.colony.Empire;
import com.microgames.fallenempire.colony.EmpireRepository;
import com.microgames.fallenempire.diplomacy.AllianceMemberRepository;
import com.microgames.fallenempire.economy.catalog.Resource;
import com.microgames.fallenempire.economy.catalog.ResourceRepository;
import com.microgames.fallenempire.economy.catalog.ResourceTier;
import com.microgames.fallenempire.fleet.MapFleetRepository;
import com.microgames.fallenempire.game.entities.Game;
import com.microgames.fallenempire.game.entities.GamePlayer;
import com.microgames.fallenempire.game.repository.GamePlayerRepository;
import com.microgames.fallenempire.game.repository.GameRepository;
import com.microgames.fallenempire.game.rules.ImperialCalendar;
import com.microgames.fallenempire.map.GalaxyRepository;
import com.microgames.fallenempire.map.Sector;
import com.microgames.fallenempire.map.SectorRepository;
import com.microgames.fallenempire.player.PlayerAccount;
import com.microgames.fallenempire.player.PlayerAccountRepository;

/**
 * Monta el marco común de la web de colonias ({@link DomainFrame}) para el jugador que mira: cada pieza en su función
 * (jugador, recursos globales, existencias por categoría, el dominio como lugar) y {@link #frame} las junta. Solo para
 * quien tiene dominio en la partida ({@link #owner}).
 */
@Service
public class DomainFrameService {

    /** Nombre del conjunto de colonias y flotas del jugador mientras no lo cambien sus políticas. */
    public static final String DEFAULT_DOMAIN_NAME = "Dominio";
    /** Set de adornos mientras el jugador no pueda elegirlo. */
    public static final String DEFAULT_ORN_SET = "imperial";

    /** Una categoría de mercancías que se enseña: su tier, su número (data-tier, color) y su nombre. */
    record TierName(ResourceTier tier, int number, String name) {
    }

    /** Las categorías que se enseñan, en orden (la infraestructura, T0, no: no se almacena). */
    static final List<TierName> TIERS = List.of(
            new TierName(ResourceTier.T1, 1, "Materias primas"),
            new TierName(ResourceTier.T2, 2, "Materiales refinados"),
            new TierName(ResourceTier.T3, 3, "Componentes industriales"),
            new TierName(ResourceTier.T4, 4, "Productos manufacturados"));

    /** Quien mira: la partida, su plaza en ella y su dominio (entidad Empire). */
    public record Owner(Game game, GamePlayer player, Empire empire) {
    }

    private final GameRepository games;
    private final GamePlayerRepository players;
    private final EmpireRepository empires;
    private final PlayerAccountRepository accounts;
    private final AllianceMemberRepository members;
    private final ColonyRepository colonies;
    private final ColonyStocks stocks;
    private final ResourceRepository resources;
    private final MapFleetRepository fleets;
    private final GalaxyRepository galaxies;
    private final SectorRepository sectors;

    public DomainFrameService(GameRepository games, GamePlayerRepository players, EmpireRepository empires,
                              PlayerAccountRepository accounts, AllianceMemberRepository members,
                              ColonyRepository colonies, ColonyStocks stocks, ResourceRepository resources,
                              MapFleetRepository fleets, GalaxyRepository galaxies, SectorRepository sectors) {
        this.games = games;
        this.players = players;
        this.empires = empires;
        this.accounts = accounts;
        this.members = members;
        this.colonies = colonies;
        this.stocks = stocks;
        this.resources = resources;
        this.fleets = fleets;
        this.galaxies = galaxies;
        this.sectors = sectors;
    }

    /** El jugador con dominio en una partida con mapa, o vacío si no lo tiene. */
    @Transactional(readOnly = true)
    public Optional<Owner> owner(long gameId, long userId) {
        Optional<Game> game = games.findById(gameId).filter(g -> g.getColony().hasMap());
        Optional<GamePlayer> player = players.findByGameIdAndUserId(gameId, userId);
        Optional<Empire> empire = player.flatMap(p -> empires.findByPlayerId(p.getId()));
        if (game.isEmpty() || empire.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(new Owner(game.get(), player.get(), empire.get()));
    }

    /** El marco de una página: la navegación con la página actual marcada y el lugar que enseña. */
    @Transactional(readOnly = true)
    public DomainFrame frame(Owner o, DomainNav.Page page, DomainFrame.Place place) {
        Game g = o.game();
        long now = g.currentGameSeconds(Instant.now());
        String domainName = domainName(o.empire());
        List<Colony> mine = colonies.findByOwnerIdOrderById(o.player().getId());
        return new DomainFrame(g.getId(), g.getName(), ImperialCalendar.date(now), DEFAULT_ORN_SET, domainName,
                DomainNav.of(g.getId(), page, domainName), player(o), place, globalResources(o.empire()),
                tiers(mine));
    }

    /** El dominio entero como lugar: para las páginas generales (mis colonias…). */
    @Transactional(readOnly = true)
    public DomainFrame.Place domainPlace(Owner o) {
        List<Colony> mine = colonies.findByOwnerIdOrderById(o.player().getId());
        Set<Long> systems = new LinkedHashSet<>();
        Set<Long> sectorIds = new LinkedHashSet<>();
        double people = 0;
        for (Colony c : mine) {
            systems.add(c.getPlanet().getSystem().getId());
            sectorIds.add(c.getPlanet().getSystem().getSector().getId());
            people += c.getPopulation();
        }
        int fleetCount = fleets.findByOwnerIdOrderById(o.player().getId()).size();
        List<String> lines = List.of(
                DomainText.count(mine.size(), "colonia", "colonias") + " · "
                        + DomainText.count(systems.size(), "sistema", "sistemas") + " · "
                        + DomainText.count(sectorIds.size(), "sector", "sectores"),
                DomainText.count(Math.round(people), "habitante", "habitantes") + " · "
                        + DomainText.count(fleetCount, "flota", "flotas"),
                DomainText.count(o.empire().getPoints(), "punto de sector", "puntos de sector"));
        List<String> ruled = ruledSectors(o);
        String name = domainName(o.empire()) + " de " + playerName(o.player());
        return new DomainFrame.Place("dominio", "Tu " + domainName(o.empire()).toLowerCase(), name, lines, "", 0,
                "Sectores dominados:", ruled.isEmpty() ? "ninguno" : String.join(", ", ruled), "");
    }

    /** Nombre del dominio del jugador; cuando haya políticas, saldrá de ellas. */
    static String domainName(Empire empire) {
        return DEFAULT_DOMAIN_NAME;
    }

    private DomainFrame.Player player(Owner o) {
        return new DomainFrame.Player(playerName(o.player()), alliance(o), List.of());
    }

    private String playerName(GamePlayer p) {
        return accounts.findById(p.getUserId()).map(PlayerAccount::getUsername).orElse("Jugador " + p.getUserId());
    }

    /** La alianza a la que pertenece ahora (vacío si ninguna). */
    private String alliance(Owner o) {
        return alliances(o.game()).getOrDefault(o.player().getId(), "");
    }

    /** Alianza de cada jugador de la partida que está en una ahora: jugador ({@code GamePlayer}) → nombre. */
    @Transactional(readOnly = true)
    public Map<Long, String> alliances(Game game) {
        long now = game.currentGameSeconds(Instant.now());
        Map<Long, String> out = new HashMap<>();
        members.findByAllianceGameIdOrderById(game.getId()).stream().filter(m -> m.counts(now))
                .forEach(m -> out.put(m.getPlayer().getId(), m.getAlliance().getName()));
        return out;
    }

    /** Créditos y los recursos de progreso que aún no existen (se enseñan apagados, con su sitio en la barra). */
    static List<DomainFrame.GlobalResource> globalResources(Empire empire) {
        return List.of(
                new DomainFrame.GlobalResource("creditos", "Créditos", DomainText.number(empire.getCredits()), true),
                new DomainFrame.GlobalResource("investigacion", "Investigación", "—", false),
                new DomainFrame.GlobalResource("politico", "Control político", "—", false),
                new DomainFrame.GlobalResource("diplomatico", "Influencia diplomática", "—", false));
    }

    /** Existencias de todos los almacenes por categoría (una luna comparte el almacén de su planeta: no se suma). */
    private List<DomainFrame.TierPanel> tiers(List<Colony> mine) {
        Map<String, Double> held = new HashMap<>();
        for (Colony c : mine) {
            if (c.getParent() == null) {
                for (ColonyStock s : stocks.stock(c)) {
                    held.merge(s.getResourceCode(), s.getAmount(), Double::sum);
                }
            }
        }
        List<Resource> catalog = new ArrayList<>(resources.findAll());
        catalog.sort(Comparator.comparing(Resource::getCode));
        return tierPanels(catalog, held);
    }

    /** Una tarjeta por categoría, con todas sus mercancías en el orden del catálogo. Pura. */
    static List<DomainFrame.TierPanel> tierPanels(List<Resource> catalog, Map<String, Double> held) {
        List<DomainFrame.TierPanel> out = new ArrayList<>();
        for (TierName tier : TIERS) {
            List<DomainFrame.StockAmount> lines = new ArrayList<>();
            int withStock = 0;
            for (Resource r : catalog) {
                if (r.getTier() != tier.tier()) {
                    continue;
                }
                long amount = Math.round(held.getOrDefault(r.getCode(), 0.0));
                withStock += amount > 0 ? 1 : 0;
                lines.add(new DomainFrame.StockAmount(r.getName(), DomainText.number(amount),
                        DomainText.unit(r.getUnit()), amount <= 0));
            }
            out.add(new DomainFrame.TierPanel(tier.number(), tier.name(), withStock, lines));
        }
        return out;
    }

    /** Nombres de los sectores que domina el jugador. */
    private List<String> ruledSectors(Owner o) {
        return galaxies.findByGameId(o.game().getId())
                .map(g -> sectors.findByGalaxyIdOrderById(g.getId()).stream()
                        .filter(s -> o.player().getId().equals(s.getControllerId())).map(Sector::getName).toList())
                .orElse(List.of());
    }
}
