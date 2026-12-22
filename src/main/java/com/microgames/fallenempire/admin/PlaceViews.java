package com.microgames.fallenempire.admin;

import java.util.List;

/** Lo que enseña la pestaña Lugares de la herramienta (records para la plantilla fragments/admin_places.html). */
final class PlaceViews {

    private PlaceViews() {
    }

    /** Enlace del submenú: una página por catálogo. */
    record Nav(String slug, String label, String icon, int count) {
    }

    record Option(String value, String label) {
    }

    /** Un campo del formulario de una ficha, con su valor y sus opciones (listas y casillas). */
    record FieldView(String key, String label, String type, String help, String value, List<String> selected,
                     List<Option> options, int min, int max, boolean optional) {
    }

    /** Una ficha: su formulario y quién la nombra (si alguien, no se puede borrar). */
    record EntryView(String code, String name, String notes, List<FieldView> fields, String facts,
                     List<String> usages) {
    }

    /** Una celda de una tabla de porcentajes: clave del formulario, valor escrito y parte de la fila (pesos). */
    record Cell(String key, String value, String share) {
    }

    record MatrixRow(String code, String name, List<Cell> cells, String total) {
    }

    /** Una tabla de porcentajes que se edita entera. */
    record Matrix(String table, String label, String help, String modeHelp, List<Option> columns,
                  List<MatrixRow> rows) {
    }

    /** Página de un catálogo: sus fichas, una en blanco para crear y sus tablas de porcentajes. */
    record KindPage(String slug, String label, String singular, String help, List<EntryView> entries,
                    EntryView blank, List<Matrix> matrices) {
    }

    /** Fila de una tabla de la cascada; la primera celda enlaza a su ficha. */
    record Row(String slug, String code, List<String> cells) {
    }

    record Table(String title, String help, List<String> head, List<Row> rows) {
    }

    record Stat(String label, String value) {
    }

    /** Sector en el dibujo del mapa: su círculo, su papel (clase CSS) y su nombre encima. */
    record MapSector(String name, String role, int x, int y, int r, int labelY) {
    }

    /** Sistema en el dibujo: su estrella (color), si tiene planeta natal y lo que dice al pasar el ratón. */
    record MapSystem(String name, int x, int y, int r, String color, boolean home, String title) {
    }

    record MapLane(int x1, int y1, int x2, int y2, boolean inter) {
    }

    /** Dibujo SVG de un mapa, en unidades de mapa. */
    record MapView(int width, int height, List<MapSector> sectors, List<MapLane> lanes, List<MapSystem> systems) {
    }

    /**
     * Vista previa de un mapa de muestra: la plantilla y las plazas elegidas, avisos si no se pudo generar, recuento,
     * dibujo y tablas de equidad y reparto (sus filas no enlazan a fichas).
     */
    record Preview(List<Option> templates, String template, int players, int minPlayers, int maxPlayers,
                   List<String> problems, List<Stat> stats, MapView map, List<Table> tables) {
    }

    /** Resumen: avisos, recuento y la cascada de probabilidades en tablas. */
    record Summary(List<String> problems, List<Stat> stats, List<Table> tables) {
    }
}
