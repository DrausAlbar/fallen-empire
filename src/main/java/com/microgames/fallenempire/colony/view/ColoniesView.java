package com.microgames.fallenempire.colony.view;

import java.util.List;

/**
 * Página "Mis colonias" de la web de colonias (empire.html): el marco común, unas cifras del conjunto y una tarjeta
 * por colonia. Records sin entidades.
 */
public final class ColoniesView {

    private ColoniesView() {
    }

    public record Page(DomainFrame frame, List<Figure> figures, List<ColonyCard> colonies) {
    }

    /** Cifra de la entradilla: "3" "colonias". */
    public record Figure(String value, String label) {
    }

    /**
     * Una colonia.
     *
     * @param brillo      clave del color de su planeta (data-brillo)
     * @param model       clave del dibujo 3D de su planeta (data-planeta-tipo)
     * @param seed        semilla del dibujo (el planeta)
     * @param energyShort la energía no llega: se marca en el color de peligro
     */
    public record ColonyCard(long id, String name, String brillo, String model, long seed, List<Tag> tags,
                             String place, String planet, String population, String districts, String power,
                             String energy, boolean energyShort, String store, String buildings, String queue) {
    }

    /** Marca de estado de una colonia; kind elige su color (vacío = acento, info, ok, aviso o peligro). */
    public record Tag(String text, String kind) {
    }
}
