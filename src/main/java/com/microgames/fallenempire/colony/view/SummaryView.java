package com.microgames.fallenempire.colony.view;

import java.util.List;

/**
 * Página Resumen de la web de colonias (summary.html, docs/web-colonias.md): una dirección por sección, enlazadas en la
 * barra lateral. Registro (sus líneas las da {@code EmpireLog}), Combates y ataques (combates en curso, flotas hostiles en camino a tus colonias, tus asedios y los que sufres),
 * Comercio y rutas (órdenes logísticas con su cumplimiento) y Avisos de los sectores. Lo que la maqueta enseña y el
 * juego aún no tiene (fuerza de cada bando, intención de un atacante, mercado, contratos, avisos por sector) va como
 * hueco: en su sitio, apagado ("Próximamente"). Records sin entidades.
 */
public final class SummaryView {

    /** Tonos de una tarjeta (clases CSS de css/dominio-resumen.css): el color de su estado. */
    public static final String DANGER = "peligro";
    public static final String WARNING = "aviso";
    public static final String INFO = "info";
    public static final String OK = "ok";

    private SummaryView() {
    }

    /** {@code trade}: solo en su sección (null en las demás). */
    public record Page(DomainFrame frame, DomainSides.SummarySection section, Combat combat, Trade trade) {
    }

    /**
     * Combates y ataques.
     *
     * @param figures    cifras de la cabecera ("1 combate en curso"…)
     * @param shieldNote periodo de paz o protección de novato del jugador (vacía si no hay)
     */
    public record Combat(List<ColoniesView.Figure> figures, String shieldNote, List<Alert> alerts) {

        /** Sucesos abiertos: el número de aviso de su enlace. */
        public int count() {
            return alerts.size();
        }
    }

    /**
     * Una tarjeta de suceso.
     *
     * @param tone    color de su estado: {@link #DANGER}, {@link #WARNING} o {@link #INFO}
     * @param kind    el estado, arriba a la derecha ("En combate", "Asedio tuyo"…)
     * @param where   dónde, bajo el título
     * @param time    tiempo, a la derecha (vacío si no hay)
     * @param note    nota al pie (vacía si no hay)
     */
    public record Alert(String tone, String title, String kind, String where, String time, List<Datum> data,
                        String note, List<Action> actions) {
    }

    /**
     * Un dato de una tarjeta.
     *
     * @param alliance alianza tras el valor (vacía si no hay)
     * @param rival    el valor es un enemigo: va en el color de peligro
     * @param pending  el juego aún no tiene ese dato: se enseña el hueco
     */
    public record Datum(String label, String value, String alliance, boolean rival, boolean pending) {

        static Datum of(String label, String value) {
            return new Datum(label, value, "", false, false);
        }

        static Datum rival(String label, String value, String alliance) {
            return new Datum(label, value, alliance, true, false);
        }

        static Datum pending(String label) {
            return new Datum(label, "", "", false, true);
        }
    }

    /** Un botón de una tarjeta: texto, dirección dentro del juego y si es la acción principal. */
    public record Action(String label, String href, boolean main) {
    }

    /**
     * Comercio y rutas.
     *
     * @param figures cifras de la cabecera (cargueros, órdenes, cumplimiento medio)
     */
    public record Trade(List<ColoniesView.Figure> figures, List<RouteRow> orders) {
    }

    /**
     * Una orden logística.
     *
     * @param code     código de la mercancía (el de su icono)
     * @param path     camino por sistemas bajo la ruta ("Vela → Kesra · 1 salto", "Dentro de Vela")
     * @param percent  lo entregado en el ciclo frente al cupo, de 0 a 100
     * @param tone     color del cumplimiento ({@link #OK}, {@link #DANGER} o vacío: en marcha)
     * @param reason   motivo bajo la barra (vacío si va bien)
     */
    public record RouteRow(String code, String resource, String origin, String destination, String path,
                           String perCycle, int percent, String tone, String reason, String fleet) {
    }
}
