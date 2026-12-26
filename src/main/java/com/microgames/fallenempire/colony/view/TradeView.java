package com.microgames.fallenempire.colony.view;

import java.util.List;

/** Lo que enseña la página de comercio de una colonia (trade.html), con los textos ya hechos. */
public final class TradeView {

    private TradeView() {
    }

    /**
     * {@code routes}: las rutas ocupadas del jugador, de todas sus colonias; {@code free}: las que le quedan;
     * {@code total}, {@code capacity} y {@code duration}: cuántas tiene, lo que lleva cada una y lo que tarda;
     * {@code buy} y {@code sell}: lo que se puede comprar y lo que hay para vender, por tipo de almacén.
     */
    public record Page(long colonyId, String colonyName, boolean running, long credits, int total, int free,
                       int capacity, String duration, List<Route> routes, List<Group> buy, List<Group> sell) {
    }

    /**
     * Una ruta ocupada. {@code buying}: es una compra; {@code credits}: lo pagado o lo que se cobrará; {@code here}: es de
     * la colonia que se ve; {@code percent}: lo que lleva hecho; {@code ends}: la fecha imperial en la que termina.
     */
    public record Route(boolean buying, String kind, String code, String resource, String amount, String credits,
                        String colony, boolean here, int percent, String ends) {
    }

    public record Group(String type, List<Good> goods) {
    }

    /**
     * Un recurso: su precio por unidad (para las cuentas y como texto) y lo más que se puede mover en una ruta por el
     * almacén (el sitio libre al comprar, lo guardado al vender).
     */
    public record Good(String code, String name, double price, String priceText, int max) {
    }
}
