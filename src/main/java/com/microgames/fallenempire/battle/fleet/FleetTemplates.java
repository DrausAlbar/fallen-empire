package com.microgames.fallenempire.battle.fleet;

import java.util.List;
import java.util.Optional;

/**
 * Flotas que puede elegir cada jugador en la pantalla previa de la batalla, todas por debajo de BUDGET puntos de valor
 * (ShipValue). Cada fila es un grupo de la flota: una clase y sus naves (una misma clase puede ir en varios grupos).
 * La primera es la flota por defecto: la de quien no elige y la del bot.
 */
public final class FleetTemplates {

    /** Valor de referencia de una flota (puntos de ShipValue). */
    public static final double BUDGET = 200_000;

    /** Una fila de la flota: un grupo de naves de una clase. */
    public record Group(String classCode, int ships) {
    }

    /** Una flota elegible: código, nombre, descripción y sus grupos en orden. */
    public record Template(String code, String name, String description, List<Group> groups) {
    }

    private static final int FIGHTER_WING = 40;        // cazas ligeros por grupo
    private static final int HEAVY_WING = 14;          // cazas pesados por grupo

    public static final List<Template> ALL = List.of(
            new Template("BALANCED", "Flota equilibrada",
                    "De todo un poco: núcleo de acorazados con escolta, línea media y dos alas de cazas.",
                    List.of(new Group("CAPITAL", 1), new Group("BATTLESHIP", 4), new Group("CRUISER", 6),
                            new Group("DESTROYER", 10), new Group("SUPPORT_SHIP", 2),
                            new Group("HEAVY_FIGHTER", HEAVY_WING),
                            new Group("LIGHT_FIGHTER", FIGHTER_WING), new Group("LIGHT_FIGHTER", FIGHTER_WING))),
            new Template("BATTLE_LINE", "Línea de batalla",
                    "Pocas naves y muy pesadas: seis acorazados y siete cruceros, casi sin cazas.",
                    List.of(new Group("CAPITAL", 1), new Group("BATTLESHIP", 6), new Group("CRUISER", 7),
                            new Group("DESTROYER", 8), new Group("SUPPORT_SHIP", 2), new Group("LIGHT_FIGHTER", 11))),
            new Template("SWARM", "Enjambre",
                    "Más de 300 naves: diez alas de cazas con destructores de escolta y poca línea.",
                    List.of(new Group("CAPITAL", 1), new Group("CRUISER", 2), new Group("DESTROYER", 12),
                            new Group("SUPPORT_SHIP", 2),
                            new Group("HEAVY_FIGHTER", HEAVY_WING), new Group("HEAVY_FIGHTER", HEAVY_WING),
                            new Group("HEAVY_FIGHTER", HEAVY_WING), new Group("HEAVY_FIGHTER", HEAVY_WING),
                            new Group("LIGHT_FIGHTER", FIGHTER_WING), new Group("LIGHT_FIGHTER", FIGHTER_WING),
                            new Group("LIGHT_FIGHTER", FIGHTER_WING), new Group("LIGHT_FIGHTER", FIGHTER_WING),
                            new Group("LIGHT_FIGHTER", FIGHTER_WING), new Group("LIGHT_FIGHTER", FIGHTER_WING))));

    private FleetTemplates() {
    }

    /** La flota por defecto: la primera (la más equilibrada). */
    public static Template defaultTemplate() {
        return ALL.get(0);
    }

    public static Optional<Template> byCode(String code) {
        return ALL.stream().filter(t -> t.code().equals(code)).findFirst();
    }

    /** La flota de ese código o, si no existe (o es null), la de por defecto. */
    public static Template orDefault(String code) {
        return code == null ? defaultTemplate() : byCode(code).orElse(defaultTemplate());
    }
}
