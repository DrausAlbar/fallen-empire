package com.microgames.fallenempire.colony.view;

import java.util.List;

/** Lo que enseñan la pantalla de colonia y el resumen del imperio (docs/plan-colonias.md 4.7). */
public final class ColonyViews {

    private ColonyViews() {
    }

    /** Cabecera común: la partida, la fecha imperial y los créditos del imperio. */
    public record EmpireHead(long gameId, String gameName, String date, long credits, long points, boolean running) {
    }

    /** Resumen del imperio: sus colonias, la natal primero. */
    public record EmpirePage(EmpireHead head, String homeSector, String homePlanet, List<ColonyRow> colonies) {
    }

    /** Una colonia en el resumen. */
    public record ColonyRow(long id, String name, String planet, String system, boolean moon, int buildings,
                            int queue, int energyNet, long stored, long capacity) {
    }

    /** Pantalla de una colonia. */
    public record ColonyPage(EmpireHead head, long colonyId, String name, String planet, String planetType,
                             String size, String system, String star, int solarPercent, int habitability,
                             ColonyLink parent, List<ColonyLink> moons, Population population, Energy energy, Store store,
                             List<SiteView> sites, List<QueueView> queue, int queueMax, List<ColonyLink> others,
                             boolean blockaded) {
    }

    /** Enlace a otra colonia del mismo jugador. */
    public record ColonyLink(long id, String name) {
    }

    /** Población: habitantes, capacidad, puestos, % de trabajadores, necesidades cubiertas, estabilidad e impuestos. */
    public record Population(long people, long capacity, long jobs, int staffingPercent, int basicPercent,
                             int comfortPercent, int luxuryPercent, int stabilityPercent, String taxesPerPulse) {
    }

    /** Balance de energía: lo generado, lo consumido y el % de la demanda cubierta. */
    public record Energy(int produced, int consumed, int net, int coveragePercent) {
    }

    /** Almacén (el de la colonia del planeta, si es una subcolonia) y sus existencias. */
    public record Store(long stored, long capacity, boolean shared, List<StockLine> lines) {
    }

    public record StockLine(String name, long amount) {
    }

    /** Un distrito (el orbital en la posición 0) con sus ranuras. */
    public record SiteView(int position, String title, List<String> kinds, String source, int sourceStars,
                           List<SlotView> slots) {
    }

    /**
     * Una ranura: lo que hay (nombre vacío = libre), si tiene obra en cola y lo que se puede encargar en ella (en una
     * ocupada, solo subir de nivel).
     */
    public record SlotView(int slot, long buildingId, String building, int level, int maxLevel, String queued,
                           List<BuildOption> options, List<RecipeShare> recipes, String defense) {
    }

    /** Una receta de un edificio: su parte de la producción (%) y lo hecho del lote en curso (%). */
    public record RecipeShare(String code, String product, int percent, int batchPercent) {
    }

    /** Una obra que se puede encargar: código, texto con su coste y tiempo. */
    public record BuildOption(String code, String label) {
    }

    /** Una obra de la cola. */
    public record QueueView(long id, String label, String where, boolean running, String remaining, long cost) {
    }
}