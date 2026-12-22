package com.microgames.fallenempire.map.generation;

import java.util.List;
import java.util.Map;

import com.microgames.fallenempire.map.catalog.SectorRole;

/**
 * Mapa generado, sin base de datos: lo que {@link GalaxyGenerator} devuelve y lo que luego se guarda en las entidades
 * del paquete map. Todo va por índice dentro de sus listas (sector de un sistema, sistema y planeta padre de un cuerpo,
 * sistemas de una ruta), en el orden en que se generó. Dos mapas con la misma semilla y el mismo catálogo son iguales
 * ({@code equals}).
 */
public record GeneratedGalaxy(long seed, String templateCode, int width, int height, List<SectorSpot> sectors,
                              List<SystemSpot> systems, List<Lane> lanes, List<Body> bodies) {

    /** Sector: tipo, papel, zona de facción (1..3, o 0), centro y riqueza por familia en %. */
    public record SectorSpot(String name, String typeCode, SectorRole role, int zone, int x, int y,
                             Map<String, Integer> richness) {
    }

    /** Sistema: índice de su sector, estrella, energía solar copiada del tipo y posición. */
    public record SystemSpot(int sector, String name, String starTypeCode, int solarEnergyPercent, int x, int y) {
    }

    /** Ruta entre dos sistemas (índices, a &lt; b). */
    public record Lane(int a, int b, boolean interSector) {
    }

    /**
     * Planeta o luna: índice de su sistema y de su planeta ({@code -1} si es un planeta), órbita, tipo, tamaño,
     * habitabilidad con los rasgos aplicados, si es planeta natal, rasgos y distritos.
     */
    public record Body(int system, int parent, int orbit, String name, String typeCode, String sizeCode,
                       int habitabilityPercent, boolean home, List<String> traits, List<District> districts) {

        public boolean isMoon() {
            return parent >= 0;
        }
    }

    /** Distrito natural: posición (1..n), sus tipos y una fuente por cada tipo que la trae. */
    public record District(int position, List<String> kinds, List<Source> sources) {
    }

    /** Fuente: tipo de distrito que la trae, recurso, nivel de riqueza y su rendimiento. */
    public record Source(String kindCode, String resourceCode, String richnessCode, int yieldPercent) {
    }
}
