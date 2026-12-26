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

    /**
     * Planeta o luna, con su zona orbital, si es habitable, los cupos de su distrito orbital, sus rasgos, sus distritos y las lunas que
     * cuelgan de él.
     */
    public record BodyView(long id, String name, String typeName, String sizeName, String orbitBand,
                           boolean habitable, int orbitalSlots, boolean home, List<String> traits,
                           List<DistrictView> districts, List<BodyView> moons) {
    }

    /**
     * Distrito: posición, terreno, urbanizabilidad, cupos, clima y características (nombres, el clima primero) y sus
     * yacimientos, por cupo.
     */
    public record DistrictView(int position, String kind, String urbanizability, int slots, List<String> zones,
                               List<SourceView> sources) {
    }

    /** Yacimiento: recurso (código, el de su icono, y nombre), nivel de riqueza (nombre y estrellas) y de qué terreno sale. */
    public record SourceView(String code, String resource, String richness, int stars, String kind) {
    }
}
