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
     * Planeta o luna: índice de su sistema y de su planeta ({@code -1} si es un planeta), órbita, tipo, tamaño, zona
     * orbital (la de su planeta si es una luna; vacía si el catálogo no tiene), si es habitable, si es planeta natal, rasgos y distritos.
     */
    public record Body(int system, int parent, int orbit, String name, String typeCode, String sizeCode,
                       String orbitBand, boolean habitable, boolean home, List<String> traits,
                       List<District> districts) {

        public boolean isMoon() {
            return parent >= 0;
        }
    }

    /**
     * Distrito natural: posición (1..n), terreno y sus cupos, clima y características (el clima primero) y sus yacimientos,
     * por cupo.
     */
    public record District(int position, String kindCode, int slots, List<String> zones,
                           List<Source> sources) {
    }

    /** Yacimiento: cupo del distrito (1..n), terreno que lo trae, recurso, nivel de riqueza y su rendimiento. */
    public record Source(int slot, String kindCode, String resourceCode, String richnessCode, int yieldPercent) {
    }
}
