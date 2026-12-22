package com.microgames.fallenempire.map.view;

import java.util.List;

/** Lo que enseña la pantalla del mapa (galaxy.html y su JSON): records sin entidades. */
public final class GalaxyViews {

    private GalaxyViews() {
    }

    /** La galaxia entera: lo que conocen todos (sectores, estrellas y rutas) y qué sistemas ve este jugador. */
    public record GalaxyPage(long gameId, String gameName, int width, int height, boolean seesAll,
                             List<SectorView> sectors, List<LaneView> lanes, List<SystemView> systems,
                             List<FleetView> fleets) {
    }

    /**
     * Sector: nombre, papel (clase CSS y texto), centro y radio en el dibujo, y quién lo domina (control: mine, other
     * o vacío; todos lo saben, porque da los puntos de victoria).
     */
    public record SectorView(long id, String name, String role, String roleLabel, String typeName, int x, int y,
                             int r, int labelY, String control, String controlLabel) {
    }

    public record LaneView(int x1, int y1, int x2, int y2, boolean inter) {
    }

    /**
     * Sistema: su estrella (todos la conocen), si este jugador lo ve y, si lo ve, si tiene planeta natal y quién lo
     * controla (control: mine, other o vacío). station: tiene la estación de mercado de una facción no jugadora (todos
     * lo saben).
     */
    public record SystemView(long id, String name, String starName, String color, long sectorId, int x, int y,
                             boolean visible, boolean home, String control, String controlLabel, boolean station) {
    }

    /** Detalle de un sistema: su estrella y, si se ve, sus planetas y lunas. */
    /** Una flota dibujada en el mapa: su punto, si es del jugador, si viaja y su texto. */
    public record FleetView(int x, int y, boolean own, boolean moving, String label) {
    }

    public record SystemDetail(long id, String name, String sectorName, String starName, String color,
                               int solarEnergyPercent, boolean visible, List<BodyView> bodies) {
    }

    /** Planeta o luna, con sus rasgos, sus distritos y las lunas que cuelgan de él. */
    public record BodyView(long id, String name, String typeName, String sizeName, int habitabilityPercent,
                           boolean home, List<String> traits, List<DistrictView> districts, List<BodyView> moons) {
    }

    public record DistrictView(int position, List<String> kinds, List<SourceView> sources) {
    }

    /** Fuente: recurso, nivel de riqueza (nombre y estrellas) y de qué tipo de distrito sale. */
    public record SourceView(String resource, String richness, int stars, String kind) {
    }
}