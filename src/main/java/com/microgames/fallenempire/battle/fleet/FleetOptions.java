package com.microgames.fallenempire.battle.fleet;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import com.microgames.fallenempire.battle.config.ShipValue;
import com.microgames.fallenempire.battle.entities.ShipClass;

/**
 * Las flotas de FleetTemplates listas para mostrar en la pantalla previa: cada fila con el nombre de la clase, sus
 * naves y su valor (ShipValue), y el total de la flota. Puro: recibe las clases ya cargadas.
 */
public final class FleetOptions {

    /** Una fila de la flota (un grupo): clase, naves y valor del grupo. */
    public record Row(int index, String classCode, String className, String size, int ships, double value) {
    }

    /** Una flota elegible con sus filas y totales. */
    public record Option(String code, String name, String description, boolean isDefault,
                         List<Row> rows, int totalShips, double totalValue, double budget) {
    }

    private FleetOptions() {
    }

    /** Todas las flotas, en el orden de FleetTemplates (la primera es la de por defecto). */
    public static List<Option> build(List<ShipClass> classes) {
        Map<String, ShipClass> byCode = classes.stream()
                .collect(Collectors.toMap(ShipClass::getCode, Function.identity(), (a, b) -> a));
        FleetTemplates.Template def = FleetTemplates.defaultTemplate();
        return FleetTemplates.ALL.stream().map(t -> option(t, byCode, t == def)).toList();
    }

    static Option option(FleetTemplates.Template t, Map<String, ShipClass> byCode, boolean isDefault) {
        List<FleetTemplates.Group> groups = t.groups();
        List<Row> rows = java.util.stream.IntStream.range(0, groups.size())
                .mapToObj(i -> row(i, groups.get(i), byCode.get(groups.get(i).classCode()))).toList();
        int ships = rows.stream().mapToInt(Row::ships).sum();
        double value = rows.stream().mapToDouble(Row::value).sum();
        return new Option(t.code(), t.name(), t.description(), isDefault, rows, ships, value, FleetTemplates.BUDGET);
    }

    /** Una fila; si la clase no está en el catálogo se muestra su código y valor 0. */
    static Row row(int index, FleetTemplates.Group g, ShipClass c) {
        if (c == null) {
            return new Row(index, g.classCode(), g.classCode(), "", g.ships(), 0);
        }
        return new Row(index, c.getCode(), c.getName(), c.getSize() == null ? "" : c.getSize().name(),
                g.ships(), g.ships() * ShipValue.of(c));
    }
}
