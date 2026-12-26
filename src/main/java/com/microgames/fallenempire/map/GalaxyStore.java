package com.microgames.fallenempire.map;

import java.util.ArrayList;
import java.util.List;

import com.microgames.fallenempire.game.entities.Game;
import com.microgames.fallenempire.map.generation.GeneratedGalaxy;
import com.microgames.fallenempire.map.generation.GeneratedGalaxy.Body;
import com.microgames.fallenempire.map.generation.GeneratedGalaxy.District;
import com.microgames.fallenempire.map.generation.GeneratedGalaxy.Lane;
import com.microgames.fallenempire.map.generation.GeneratedGalaxy.SectorSpot;
import com.microgames.fallenempire.map.generation.GeneratedGalaxy.Source;
import com.microgames.fallenempire.map.generation.GeneratedGalaxy.SystemSpot;

/**
 * Guarda un mapa generado ({@link GeneratedGalaxy}) como entidades de una partida, en orden: la galaxia, sus sectores,
 * sistemas, rutas, planetas (antes que sus lunas), distritos con sus fuentes y rasgos. Cada nivel va en un solo
 * {@code saveAll}; los índices del mapa generado se traducen a las entidades recién guardadas.
 */
public final class GalaxyStore {

    public record Repos(GalaxyRepository galaxies, SectorRepository sectors, StarSystemRepository systems,
                        HyperlaneRepository lanes, PlanetRepository planets, PlanetDistrictRepository districts,
                        DistrictSourceRepository sources, PlanetTraitRepository traits) {
    }

    private final Repos r;

    public GalaxyStore(Repos repos) {
        this.r = repos;
    }

    public Galaxy save(Game game, GeneratedGalaxy map) {
        Galaxy galaxy = new Galaxy(game, map.seed(), map.width(), map.height());
        galaxy.setTemplateCode(map.templateCode());
        r.galaxies().save(galaxy);
        List<Sector> sectors = sectors(galaxy, map);
        List<StarSystem> systems = systems(galaxy, map, sectors);
        lanes(galaxy, map, systems);
        List<Planet> bodies = bodies(galaxy, map, systems);
        districts(map, bodies);
        traits(map, bodies);
        return galaxy;
    }

    private List<Sector> sectors(Galaxy galaxy, GeneratedGalaxy map) {
        List<Sector> out = new ArrayList<>();
        for (SectorSpot s : map.sectors()) {
            Sector e = new Sector(galaxy, s.name(), s.typeCode(), s.role(), s.x(), s.y());
            e.setZone(s.zone());
            e.setRichnessByFamily(s.richness());
            out.add(e);
        }
        r.sectors().saveAll(out);
        return out;
    }

    private List<StarSystem> systems(Galaxy galaxy, GeneratedGalaxy map, List<Sector> sectors) {
        List<StarSystem> out = new ArrayList<>();
        for (SystemSpot s : map.systems()) {
            StarSystem e = new StarSystem(galaxy, sectors.get(s.sector()), s.name(), s.starTypeCode(), s.x(), s.y());
            e.setSolarEnergyPercent(s.solarEnergyPercent());
            out.add(e);
        }
        r.systems().saveAll(out);
        return out;
    }

    private void lanes(Galaxy galaxy, GeneratedGalaxy map, List<StarSystem> systems) {
        List<Hyperlane> out = new ArrayList<>();
        for (Lane l : map.lanes()) {
            out.add(new Hyperlane(galaxy, systems.get(l.a()), systems.get(l.b()), l.interSector()));
        }
        r.lanes().saveAll(out);
    }

    /** Planetas primero y lunas después (necesitan el planeta guardado); la lista queda en el orden del mapa. */
    private List<Planet> bodies(Galaxy galaxy, GeneratedGalaxy map, List<StarSystem> systems) {
        List<Planet> out = new ArrayList<>();
        List<Planet> planets = new ArrayList<>();
        for (Body b : map.bodies()) {
            Planet e = b.isMoon() ? null : planet(galaxy, systems, null, b);
            out.add(e);
            if (e != null) {
                planets.add(e);
            }
        }
        r.planets().saveAll(planets);
        List<Planet> moons = new ArrayList<>();
        for (int i = 0; i < map.bodies().size(); i++) {
            Body b = map.bodies().get(i);
            if (b.isMoon()) {
                Planet e = planet(galaxy, systems, out.get(b.parent()), b);
                out.set(i, e);
                moons.add(e);
            }
        }
        r.planets().saveAll(moons);
        return out;
    }

    private static Planet planet(Galaxy galaxy, List<StarSystem> systems, Planet parent, Body b) {
        Planet e = new Planet(galaxy, systems.get(b.system()), parent, b.orbit(), b.name(), b.typeCode(), b.sizeCode());
        e.setOrbitBand(b.orbitBand());
        e.setHabitable(b.habitable());
        e.setDistrictCount(b.districts().size());
        e.setHome(b.home());
        return e;
    }

    private void districts(GeneratedGalaxy map, List<Planet> bodies) {
        List<PlanetDistrict> districts = new ArrayList<>();
        List<DistrictSource> sources = new ArrayList<>();
        for (int i = 0; i < map.bodies().size(); i++) {
            for (District d : map.bodies().get(i).districts()) {
                PlanetDistrict e = new PlanetDistrict(bodies.get(i), d.position(), d.kindCode(), d.slots(),
                        String.join(",", d.zones()));
                districts.add(e);
                for (Source s : d.sources()) {
                    sources.add(new DistrictSource(e, s.slot(), s.kindCode(), s.resourceCode(), s.richnessCode(),
                            s.yieldPercent()));
                }
            }
        }
        r.districts().saveAll(districts);
        r.sources().saveAll(sources);
    }

    private void traits(GeneratedGalaxy map, List<Planet> bodies) {
        List<PlanetTrait> out = new ArrayList<>();
        for (int i = 0; i < map.bodies().size(); i++) {
            for (String trait : map.bodies().get(i).traits()) {
                out.add(new PlanetTrait(bodies.get(i), trait));
            }
        }
        r.traits().saveAll(out);
    }
}