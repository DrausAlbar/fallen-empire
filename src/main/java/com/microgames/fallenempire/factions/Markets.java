package com.microgames.fallenempire.factions;

import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.microgames.fallenempire.economy.ReferencePrices;
import com.microgames.fallenempire.economy.catalog.Resource;
import com.microgames.fallenempire.economy.catalog.ResourceRepository;
import com.microgames.fallenempire.economy.catalog.ResourceScope;
import com.microgames.fallenempire.factions.catalog.Faction;
import com.microgames.fallenempire.factions.catalog.FactionRepository;
import com.microgames.fallenempire.factions.rules.MarketRules;
import com.microgames.fallenempire.map.Galaxy;
import com.microgames.fallenempire.map.GalaxyRepository;
import com.microgames.fallenempire.map.NpcStations;
import com.microgames.fallenempire.map.Sector;
import com.microgames.fallenempire.map.StarSystem;
import com.microgames.fallenempire.map.StarSystemRepository;
import com.microgames.fallenempire.map.catalog.SectorRole;

/**
 * Estaciones de mercado de una partida y sus precios (docs/plan-colonias.md 8.1–8.2): la del Imperio Caído en el
 * sistema imperial del núcleo y la de cada facción en su zona ({@link NpcStations}); cada una comercia las mercancías
 * de sus niveles a precio fijo ({@link MarketRules}).
 */
@Component
public class Markets {

    private final GalaxyRepository galaxies;
    private final StarSystemRepository systems;
    private final FactionRepository factions;
    private final ResourceRepository resources;
    private final ReferencePrices prices;

    public Markets(GalaxyRepository galaxies, StarSystemRepository systems, FactionRepository factions,
                   ResourceRepository resources, ReferencePrices prices) {
        this.galaxies = galaxies;
        this.systems = systems;
        this.factions = factions;
        this.resources = resources;
        this.prices = prices;
    }

    /** Una estación: su facción y su sistema. */
    public record Station(Faction faction, long systemId, String systemName) {
    }

    /** Precio de un recurso en una estación: lo que paga el jugador al comprar y lo que cobra al vender, por unidad. */
    public record Quote(String code, String name, String tier, String unit, double reference, double buy,
                        double sell) {
    }

    /** Las estaciones de la partida por id de sistema, en orden de facción. */
    @Transactional(readOnly = true)
    public Map<Long, Station> stations(long gameId) {
        Optional<Galaxy> galaxy = galaxies.findByGameId(gameId);
        if (galaxy.isEmpty()) {
            return Map.of();
        }
        List<StarSystem> all = systems.findByGalaxyIdOrderById(galaxy.get().getId());
        Map<Long, StarSystem> byId = new HashMap<>();
        all.forEach(s -> byId.put(s.getId(), s));
        List<Faction> list = factions.findAllByOrderByCode();
        Map<Long, Station> out = new LinkedHashMap<>();
        NpcStations.stations(all).values().stream().sorted().forEach(systemId -> {
            StarSystem s = byId.get(systemId);
            factionOf(s.getSector(), list).ifPresent(f -> out.put(systemId, new Station(f, systemId, s.getName())));
        });
        return out;
    }

    /** La facción de un sector no jugador: la del núcleo, o la de su número de zona. */
    public static Optional<Faction> factionOf(Sector sector, List<Faction> list) {
        SectorRole role = sector.getRole();
        if (!NpcStations.npc(role)) {
            return Optional.empty();
        }
        return list.stream().filter(f -> f.role() == role
                && (role == SectorRole.IMPERIAL_CORE || f.getZone() == sector.getZone())).findFirst();
    }

    /** Lo que comercia el Imperio Caído y a qué precio; vacío si no está en el catálogo. */
    @Transactional(readOnly = true)
    public List<Quote> imperialQuotes() {
        return factions.findAllByOrderByCode().stream().filter(f -> f.role() == SectorRole.IMPERIAL_CORE).findFirst()
                .map(this::quotes).orElse(List.of());
    }

    /** Lo que comercia una facción, por código de recurso: mercancías de sus niveles con precio. */
    @Transactional(readOnly = true)
    public List<Quote> quotes(Faction f) {
        Map<String, Double> reference = prices.prices();
        List<String> tiers = f.tiers();
        return resources.findAll().stream()
                .filter(r -> r.getScope() == ResourceScope.GOOD && tiers.contains(r.getTier().name()))
                .filter(r -> reference.getOrDefault(r.getCode(), 0.0) > 0)
                .sorted(Comparator.comparing(Resource::getCode))
                .map(r -> quote(r, reference.get(r.getCode()), f.getSpreadPercent()))
                .toList();
    }

    static Quote quote(Resource r, double reference, double spread) {
        return new Quote(r.getCode(), r.getName(), r.getTier().name(), r.getUnit().getLabel(), reference,
                MarketRules.sellPrice(reference, spread), MarketRules.buyPrice(reference, spread));
    }
}