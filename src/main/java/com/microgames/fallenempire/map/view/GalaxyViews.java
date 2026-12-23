package com.microgames.fallenempire.map.view;

import java.util.List;

/**
 * Detalle de un sistema que pide el panel del mapa de la galaxia (js/mapa-galaxia-panel.js) por JSON: records sin
 * entidades. El mapa entero lo da colony/view/GalaxyMapService.
 */
public final class GalaxyViews {

    private GalaxyViews() {
    }

    /** Detalle de un sistema: su estrella y, si se ve, sus planetas y lunas. */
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
