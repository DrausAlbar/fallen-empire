package com.microgames.fallenempire.colony.view;

import java.util.List;
import java.util.Map;

import com.microgames.fallenempire.colony.view.StartViews.StartChoice;

/**
 * Mapa de la galaxia de la web de colonias (galaxy.html): la página y los datos que dibujan js/mapa-galaxia.js y
 * js/mapa-galaxia-panel.js (los da {@link GalaxyMapService} por JSON). Los campos de los datos llevan los nombres que
 * esperan esos scripts, en español (forma de ejemplo en maqueta/mapa-datos.js).
 */
public final class GalaxyMap {

    private GalaxyMap() {
    }

    /**
     * La página: navegación, set de adornos, fecha de la partida, elección del sector inicial (null si no juega) y si
     * quien mira lo ve todo (personal).
     */
    public record Page(long gameId, String gameName, String date, String ornSet, DomainNav.Nav nav,
                       StartChoice start, boolean seesAll) {
    }

    /**
     * Todo lo que se dibuja. radio: radio de la galaxia en unidades del mapa (centro en 0,0); duenos: quién puede
     * controlar algo, por clave ("tuyo" es quien mira); nota: qué se ve y por qué, para el panel.
     */
    public record Data(double radio, List<Sector> sectores, List<SystemPoint> sistemas, List<Lane> rutas,
                       Map<String, Owner> duenos, List<Flow> flujos, List<Fleet> flotas, String nota) {
    }

    /** Un sector: tipo = clave del dibujo (js/sector-imagen.js); control = clave de dueño o null. */
    public record Sector(long id, String nombre, String tipo, String tipoNombre, int semilla, double x, double y,
                         double r, String control) {
    }

    /**
     * Un sistema. estrella = clave del dibujo (js/planeta-3d.js); energia = energía solar en %; vision = si se ven sus
     * planetas; colonias = cuántas hay de cada dueño (solo con visión); natal = el de la colonia natal de quien mira;
     * estacion y combate = texto o null; mias = colonias de quien mira (para enlazarlas).
     */
    public record SystemPoint(long id, String nombre, double x, double y, long sector, String estrella, int semilla,
                              String control, int energia, boolean vision, List<ColonyCount> colonias, boolean natal,
                              String estacion, String combate, List<OwnColony> mias) {
    }

    /** Colonias de un dueño en un sistema. */
    public record ColonyCount(String dueno, int n) {
    }

    /** Una colonia de quien mira. */
    public record OwnColony(long id, String nombre) {
    }

    /** Una ruta entre dos sistemas (por id). */
    public record Lane(long a, long b, boolean entreSectores) {
    }

    /**
     * Un dueño: nombre, alianza (o vacío) y tono, el color con que se pinta (variable CSS --mp-tono de
     * css/mapa-galaxia.css: tuyo, aliado, rival, imperio, legitimistas, constitucionalistas, autonomistas, faccion).
     */
    public record Owner(String nombre, String alianza, String tono) {
    }

    /** Un envío de logística de quien mira: la mercancía (código, el de su icono, y nombre) y el camino (ids de sistema, del origen al destino). */
    public record Flow(String codigo, String nombre, List<Long> camino) {
    }

    /**
     * Una flota que se ve: su punto (en su sistema o en el tramo que recorre), si es de quien mira, si viaja, su texto,
     * el sistema donde está (o el último que dejó) y el siguiente (null si está parada).
     */
    public record Fleet(double x, double y, boolean propia, boolean enViaje, String texto, long sistema, Long hacia) {
    }
}
