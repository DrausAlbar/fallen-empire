package com.microgames.fallenempire.colony;

import static com.microgames.fallenempire.battle.core.doc.DocText.rule;
import static com.microgames.fallenempire.battle.core.doc.DocText.section;

import java.util.List;

import com.microgames.fallenempire.battle.core.doc.DocSection;
import com.microgames.fallenempire.colony.rules.ColonyLayout;
import com.microgames.fallenempire.colony.rules.PopulationRules;
import com.microgames.fallenempire.colony.rules.Warehouse;

/**
 * Ficha de la pestaña Mecánicas (modo colonias): edificios, obras, almacén y energía de las colonias. Lee sus
 * constantes en vivo; al cambiar estas reglas, cambiar aquí su texto.
 */
public final class ColonyDoc {

    private ColonyDoc() {
    }

    public static DocSection doc() {
        return section("col-colonias", "fa-city", "Colonias: edificios, población y producción",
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
                        rule("Energía", "(orbital " + ColonyLayout.ORBITAL_ENERGY + " + plantas) × factor solar − "
                                + "consumida", "No se guarda ni se transporta; con déficit la producción rinde en "
                                + "proporción."),
                        rule("Producción", "nivel × trabajadores × estabilidad × energía", "La extracción saca la "
                                + "fuente de su distrito según su riqueza; los demás edificios reparten su rendimiento "
                                + "entre sus recetas y cada lote tarda sus pulsos (Economía → Producción y precios). Un "
                                + "lote terminado espera a tener sus ingredientes."),
                        rule("Población", "capacidad = habitabilidad × distritos × "
                                + (long) PopulationRules.HOUSING_PER_DISTRICT + " + viviendas", "Con las básicas cubiertas "
                                + "crece hacia la capacidad; sin ellas baja. Empieza con "
                                + (long) PopulationRules.START_POPULATION + " habitantes."),
                        rule("Necesidades", "básicas, confort y lujo", "Se consumen del almacén en cada pulso. El confort "
                                + "sube la estabilidad (de " + Math.round(PopulationRules.BASE_STABILITY * 100)
                                + " % a 100 %); el lujo, los impuestos."),
                        rule("Impuestos", (long) PopulationRules.TAX_PER_1000 + " + " + (long) PopulationRules.LUXURY_TAX_PER_1000
                                + " × lujo cr por 1000 habitantes y pulso", "Van a los créditos del imperio.")),
                List.of("El coste de las obras es solo en créditos por ahora."));
    }
}