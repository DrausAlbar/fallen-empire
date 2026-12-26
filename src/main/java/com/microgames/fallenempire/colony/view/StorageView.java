package com.microgames.fallenempire.colony.view;

import java.util.List;

/**
 * Lo que enseñan las páginas de almacenes (storage.html, la de una colonia, y storage-total.html, la de todo el dominio;
 * docs/almacenes.md), con los textos ya hechos.
 */
public final class StorageView {

    private StorageView() {
    }

    /** {@code addable}: los recursos que no se ven porque ni hay ni se usan, para añadirlos. */
    public record Page(long colonyId, String colonyName, String shared, String stored, String capacity, Space general,
                       List<Group> groups, List<Addable> addable,
                       List<Integer> steps, int full) {
    }

    /** Todo el dominio: la suma, cada colonia y cada recurso con dónde está. */
    public record Total(Space space, List<ColonyRow> stores, List<TotalGroup> groups) {
    }

    /** El almacén de una colonia en la lista; {@code full}: cuántos recursos tiene llenos. */
    public record ColonyRow(long id, String name, Space space, int full) {
    }

    public record TotalGroup(String key, String name, List<TotalRow> rows) {
    }

    public record TotalRow(String code, String name, String amount, String net, String netState, List<Share> where,
                           int tier) {
    }

    /** Lo que hay de un recurso en una colonia. */
    public record Share(long colonyId, String colony, String amount, boolean full) {
    }

    /** Un espacio para repartir: lo usado, lo que cabe, su parte (0 a 100) y lo que queda libre. */
    public record Space(String used, String capacity, int percent, String free) {
    }

    /**
     * Una reserva de infraestructura ({@code code}: el icono de su recurso), con lo que gana o pierde por turno
     * ({@code flow}, nulo si no se sabe), para cuánto da o cuándo se agota ({@code eta}) y hasta dónde se puede pedir que se
     * llene antes que el almacén ({@code goals}, vacío si no se elige).
     */
    public record Reserve(String code, String name, Space space, ColonyViews.FlowCard flow, String eta, String note,
                          int tier, List<Goal> goals) {
    }

    /** Un objetivo de una reserva (colony.rules.ReserveGoal). */
    public record Goal(int value, String label, boolean chosen) {
    }

    /**
     * Una categoría de la tabla: la infraestructura, que solo tiene reservas y no se reparte ({@code space} nulo), o un tipo
     * de almacén con sus recursos. {@code overflows}: usa también espacio general; {@code shareable}: queda espacio del
     * tipo por repartir.
     */
    public record Group(String key, String name, Space space, boolean shareable, boolean overflows, List<Row> rows,
                        List<Reserve> reserves) {
    }

    /**
     * Un recurso. {@code limit}: lo que cabe ("0" si no se le ha dado sitio); {@code own}: el depósito de sus edificios, o
     * vacío; {@code state}: "peligro" (lleno), "aviso" (casi, o se espera y no tiene sitio) o vacío; {@code flow}: lo que se
     * produce, se gasta y queda por turno; {@code eta}: cuándo se llena o se agota; {@code stops}: los
     * edificios parados porque falta o no cabe, o que no tiene sitio, o vacío; {@code tier}: su nivel (0 a 4), que da el color de la franja;
     * {@code removable}: si se puede quitar de la lista (está a 0 y no se espera); {@code blocked}: el sitio que guarda lo comprado que está en
     * camino, o vacío.
     */
    public record Row(String code, String name, String amount, String limit, String own, int percent, String state,
                      ColonyViews.FlowCard flow, String eta, boolean canMore, boolean canLess, String stops, int tier, boolean removable,
                      String blocked) {
    }

    /** Los recursos ocultos de un tipo. */
    public record Addable(String type, List<Option> resources) {
    }

    public record Option(String code, String name) {
    }
}
