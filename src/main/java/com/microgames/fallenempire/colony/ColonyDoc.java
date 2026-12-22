package com.microgames.fallenempire.colony;

import static com.microgames.fallenempire.battle.core.doc.DocText.rule;
import static com.microgames.fallenempire.battle.core.doc.DocText.section;

import java.util.List;

import com.microgames.fallenempire.battle.core.doc.DocSection;
import com.microgames.fallenempire.colony.rules.ColonyLayout;
import com.microgames.fallenempire.colony.rules.Warehouse;

/**
 * Ficha de la pestaña Mecánicas (modo colonias): edificios, obras, almacén y energía de las colonias. Lee sus
 * constantes en vivo; al cambiar estas reglas, cambiar aquí su texto.
 */
public final class ColonyDoc {

    private ColonyDoc() {
    }

    public static DocSection doc() {
        return section("col-colonias", "fa-city", "Colonias: edificios, obras y almacén",
                "Cada colonia tiene su distrito orbital (la base del planeta) y los distritos naturales de su planeta. "
                        + "Las construcciones (Economía → Construcciones) dicen en qué distritos van; las de extracción "
                        + "solo donde está la fuente que sacan.",
                List.of(
                        rule("Ranuras", ColonyLayout.DISTRICT_SLOTS + " por distrito, " + ColonyLayout.ORBITAL_SLOTS
                                + " en el orbital", "Una ranura ocupada solo admite subir de nivel su edificio."),
                        rule("Nivel n", "n × coste y n × tiempo del nivel 1", "Se paga al encargar; cancelar lo "
                                + "devuelve entero."),
                        rule("Cola de obras", ColonyLayout.MAX_QUEUE + " por colonia", "Una en marcha; al terminar "
                                + "(evento de fin) empieza la siguiente."),
                        rule("Almacén", Warehouse.BASE_CAPACITY + " + almacenes", "Una capacidad para todas las "
                                + "mercancías, compartida con las subcolonias de las lunas. Lo que no cabe se pierde."),
                        rule("Energía", "generada × factor solar − consumida", "No se guarda ni se transporta; con "
                                + "déficit la producción rinde en proporción (llega con 4.5).")),
                List.of("El coste es solo en créditos hasta decidir P5c."));
    }
}