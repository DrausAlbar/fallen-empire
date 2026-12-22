package com.microgames.fallenempire.map;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ThreadLocalRandom;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.microgames.fallenempire.game.entities.Game;
import com.microgames.fallenempire.game.entities.GameType;
import com.microgames.fallenempire.game.names.PlaceNames;
import com.microgames.fallenempire.map.catalog.GalaxyTemplate;
import com.microgames.fallenempire.map.catalog.PlaceCatalog;
import com.microgames.fallenempire.map.catalog.PlaceCatalogLoader;
import com.microgames.fallenempire.map.generation.GalaxyGenerator;

/**
 * Mapa de las partidas que lo tienen (docs/plan-colonias.md 1.5): un tipo de partida con plantilla de galaxia genera
 * su mapa al crearse la partida, con una semilla al azar que se guarda y nunca se muestra, y para tantos jugadores
 * como plazas tenga la partida.
 */
@Service
public class GalaxyService {

    /** Nombres de los sectores y los sistemas del mapa. */
    public static final GalaxyGenerator.Names NAMES = new GalaxyGenerator.Names(PlaceNames.SECTORS, PlaceNames.SYSTEMS);

    private final PlaceCatalogLoader catalogs;
    private final GalaxyStore store;

    public GalaxyService(PlaceCatalogLoader catalogs, GalaxyRepository galaxies, SectorRepository sectors,
                         StarSystemRepository systems, HyperlaneRepository lanes, PlanetRepository planets,
                         PlanetDistrictRepository districts, DistrictSourceRepository sources,
                         PlanetTraitRepository traits) {
        this.catalogs = catalogs;
        this.store = new GalaxyStore(new GalaxyStore.Repos(galaxies, sectors, systems, lanes, planets, districts,
                sources, traits));
    }

    /** Si las partidas de este tipo tienen mapa. */
    public static boolean hasMap(GameType type) {
        return type.getColony().hasMap();
    }

    /** Lo que impide generar el mapa de una partida de este tipo con estas plazas (vacío si se puede o no tiene mapa). */
    @Transactional(readOnly = true)
    public List<String> problems(GameType type, int players) {
        return hasMap(type) ? problems(catalogs.load(), type.getColony().getGalaxyTemplateCode(), players) : List.of();
    }

    static List<String> problems(PlaceCatalog c, String templateCode, int players) {
        List<String> out = new ArrayList<>();
        Optional<GalaxyTemplate> template = c.galaxy(templateCode);
        if (template.isEmpty()) {
            out.add("Falta la plantilla de galaxia " + templateCode + " en el catálogo de lugares.");
        } else if (players < template.get().getMinPlayers() || players > template.get().getMaxPlayers()) {
            GalaxyTemplate g = template.get();
            out.add("El mapa (" + g.getName() + ") es para " + g.getMinPlayers() + "–" + g.getMaxPlayers()
                    + " jugadores.");
        }
        return out;
    }

    /** Nombre de una plantilla de galaxia, para describir las reglas (su código si no existe). */
    @Transactional(readOnly = true)
    public String templateName(String code) {
        return catalogs.load().galaxy(code).map(GalaxyTemplate::getName).orElse(code);
    }

    /** Genera y guarda el mapa de una partida recién creada, si sus reglas lo tienen. */
    @Transactional
    public Optional<Galaxy> generateFor(Game game) {
        if (!game.getColony().hasMap()) {
            return Optional.empty();
        }
        long seed = ThreadLocalRandom.current().nextLong();
        return Optional.of(store.save(game, GalaxyGenerator.generate(catalogs.load(),
                game.getColony().getGalaxyTemplateCode(),
                game.getMaxPlayers(), seed, NAMES)));
    }
}