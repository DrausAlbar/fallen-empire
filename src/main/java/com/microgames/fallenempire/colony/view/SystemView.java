package com.microgames.fallenempire.colony.view;

import java.util.List;

/**
 * Página de un sistema de la web de colonias (system.html, docs/web-colonias.md): la estrella, los planetas en orden
 * sobre su órbita con sus lunas, los puntos de salto, las flotas y las instalaciones; a la derecha, la ficha del
 * planeta elegido (js/sistema-vista.js), con el enlace para gestionar la colonia si es tuya. Lo de dentro del sistema
 * solo se ve con visión, como en el mapa. Records sin entidades.
 */
public final class SystemView {

    private SystemView() {
    }

    /**
     * @param visible el jugador lo ve: se conocen sus planetas, flotas ajenas e instalaciones
     * @param combat  aviso de combate abierto (vacío si no hay o no se ve)
     */
    public record Page(DomainFrame frame, Head head, boolean visible, String combat, List<Body> planets,
                       List<Jump> jumps, List<FleetRow> fleets, List<String> facilities) {
    }

    /**
     * Cabecera del sistema.
     *
     * @param control      quién lo controla: "tu dominio", un jugador o vacío (nadie, o no se ve)
     * @param controlMine  lo controla el jugador
     * @param natal        está aquí su colonia natal
     */
    public record Head(long id, String name, String starName, String visual, long seed, int solar,
                       String sectorName, String control, boolean controlMine, boolean natal, int myColonies) {
    }

    /**
     * Planeta o luna.
     *
     * @param key       clave para elegirlo en la página ("III", una luna "III-a")
     * @param numeral   su nombre sin el del sistema
     * @param scale     tamaño relativo del dibujo en la órbita (--t)
     * @param owner     tuyo, otro o vacío (sin colonizar)
     * @param ownerName nombre de la colonia (tuya) o del jugador (otra)
     * @param colonyId  colonia tuya en él (0 si no): su página es la de gestión
     * @param districts distritos por clase ("3 Habitable")
     * @param sources   yacimientos ("Hematita · Rica ★★")
     * @param parent    numeral de su planeta, si es una luna (vacío si no)
     */
    public record Body(String key, String numeral, String name, String model, String brillo, long seed, double scale,
                       boolean belt, String typeName, String sizeName, boolean habitable, String owner,
                       String ownerName, long colonyId, String population, List<String> traits,
                       List<String> districts, List<Source> sources, String parent, List<Body> moons) {

        public boolean moon() {
            return !parent.isEmpty();
        }
    }

    /** Un punto de salto: el sistema vecino, su sector si es otro (vacío si es el mismo) y la página de ese sistema. */
    public record Jump(String name, String sector, String href) {
    }

    /** Una flota en el sistema o de camino: tuya o de otro, dónde está y sus naves. */
    public record FleetRow(String name, boolean mine, String owner, String where, String detail) {
    }

    /** Un yacimiento: código del recurso (el de su icono) y texto ("Hematita · Rica ★★"). */
    public record Source(String code, String label) {
    }
}
