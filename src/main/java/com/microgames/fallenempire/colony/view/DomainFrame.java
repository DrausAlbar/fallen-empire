package com.microgames.fallenempire.colony.view;

import java.util.List;

/**
 * El marco común de las páginas de la web de colonias (fragments/colonias_fr.html, docs/web-colonias.md): la barra de
 * enlaces, la cabecera del jugador con el lugar que se está viendo, la barra de recursos globales y las existencias de
 * todo el dominio por categoría. Cada página lo lleva en su modelo, junto a lo suyo. Records sin entidades.
 *
 * @param ornSet     set de adornos (imperial, industrial, cientifico, militar): carpeta de images/ornaments y clase
 *                   orn-&lt;set&gt; del cuerpo
 * @param domainName nombre del conjunto de colonias y flotas del jugador ("Dominio"; podrá cambiar con sus políticas)
 */
public record DomainFrame(long gameId, String gameName, String date, String ornSet, String domainName,
                          DomainNav.Nav nav, Player player, Place place, List<GlobalResource> resources,
                          List<TierPanel> tiers) {

    /** El jugador: nombre, alianza (vacía = sin alianza) y títulos (aún no existen en el juego: lista vacía). */
    public record Player(String name, String alliance, List<String> titles) {
    }

    /**
     * El lugar que se está viendo, a la derecha de la cabecera.
     *
     * @param kind       dominio, sistema, planeta o sector (data-lugar: elige el dibujo del fondo)
     * @param visual     clave del dibujo (tipo de estrella, de planeta o de sector; vacía en el dominio)
     * @param seed       semilla del dibujo: el mismo lugar se ve igual para todos
     * @param rulerLabel texto antes de quién domina ("Sectores dominados:", "Domina el sector:")
     * @param ruler      quién domina (o qué domina, en el dominio)
     * @param rulerAlliance su alianza (vacía si no tiene)
     */
    public record Place(String kind, String label, String name, List<String> lines, String visual, long seed,
                        String rulerLabel, String ruler, String rulerAlliance) {
    }

    /** Un recurso global (créditos…): clave de su icono y color, nombre, cifra y si ya existe en el juego. */
    public record GlobalResource(String key, String name, String value, boolean available) {
    }

    /** Una categoría de mercancías (tier) con la suma de los almacenes de todas las colonias. */
    public record TierPanel(int tier, String name, int held, List<StockAmount> lines) {

        public String id() {
            return "cat-t" + tier;
        }
    }

    /** Una mercancía en la tarjeta de su categoría; empty = no hay nada en ningún almacén. */
    public record StockAmount(String name, String amount, String unit, boolean empty) {
    }
}
