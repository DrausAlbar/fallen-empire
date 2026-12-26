package com.microgames.fallenempire.colony.view;

import java.util.List;

/**
 * Páginas Sectores y Sistemas de la web de colonias (domain.html y systems.html, docs/web-colonias.md): los sectores donde el jugador tiene
 * colonias, cada uno con sus sistemas y los planetas de cada sistema en orden, y la tarjeta de la estrella del sistema
 * elegido (static/js/dominio-estrella.js, que lee los datos de cada fila). Records sin entidades.
 */
public final class DomainView {

    private DomainView() {
    }

    /** maxSolar: energía solar de la estrella más fuerte del catálogo (escala de la barra de la tarjeta). */
    public record Page(DomainFrame frame, List<ColoniesView.Figure> figures, List<SectorCard> sectors,
                       int maxSolar) {
    }

    /** Los sistemas donde el jugador tiene colonias. */
    public record SystemsPage(DomainFrame frame, List<ColoniesView.Figure> figures, List<SystemLine> systems,
                              int maxSolar) {
    }

    /** Un sistema de la lista, con el nombre de su sector ("Sector Ardent"). */
    public record SystemLine(String sector, SystemRow system) {
    }

    /**
     * Un sector con colonias del jugador.
     *
     * @param visual     clave del dibujo del sector (data-sector-tipo)
     * @param rulerKind  quién lo domina: mine, other o vacío (nadie)
     * @param powerPercent el poder del jugador frente al de todo el sector (barra), de 0 a 100
     */
    public record SectorCard(long id, String name, String visual, long seed, String summary, String rulerKind,
                             String ruler, String rulerAlliance, String myPower, String totalPower,
                             int powerPercent, List<SystemRow> systems) {
    }

    /**
     * Un sistema del sector.
     *
     * @param control  tuyo, el nombre de quien lo controla o vacío (nadie, o no se ve)
     * @param jumps    sistemas vecinos por ruta de salto, separados por comas ("Kesra, Vela (Sector Ardent)")
     * @param visible  el jugador lo ve: se conocen sus planetas
     */
    public record SystemRow(long id, String name, String brillo, String visual, long seed, String starName,
                            int solar, String control, String jumps, boolean visible, List<PlanetDot> planets) {
    }

    /**
     * Un planeta en la órbita de su sistema.
     *
     * @param numeral  su nombre sin el del sistema ("III")
     * @param scale    tamaño relativo del dibujo (--t)
     * @param belt     es un cinturón: se dibuja con CSS
     * @param owner    tuyo, otro o vacío (sin colonizar)
     * @param ownerName nombre de la colonia (tuya) o del jugador (otra)
     */
    public record PlanetDot(String numeral, String brillo, String model, long seed, double scale, boolean belt,
                            String typeName, String owner, String ownerName) {
    }
}
