package com.microgames.fallenempire.colony;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;

import com.microgames.fallenempire.colony.catalog.ConstructionType;
import com.microgames.fallenempire.colony.rules.StabilityRules;
import com.microgames.fallenempire.colony.rules.StopReason;
import com.microgames.fallenempire.economy.catalog.Resource;
import com.microgames.fallenempire.economy.catalog.ResourceRepository;
import com.microgames.fallenempire.game.engine.EmpireLog;
import com.microgames.fallenempire.game.engine.LogKind;
import com.microgames.fallenempire.game.engine.PulseContext;
import com.microgames.fallenempire.game.rules.ImperialCalendar;

/**
 * Avisos en el registro de que falta un recurso o no cabe en el almacén (docs/almacenes.md): uno por colonia y turno, con
 * los edificios que para cada recurso, y otro si a la población le falta algo básico. Mientras dura el problema, o si va
 * y viene, no se repite: solo vuelve a avisar tras {@link #QUIET_SECONDS} sin él.
 */
@Component
public class StopNotices {

    /** Segundos de juego sin el problema para volver a avisar del mismo recurso. */
    public static final long QUIET_SECONDS = ImperialCalendar.CYCLE_SECONDS;

    private final EmpireLog log;
    private final ResourceRepository resources;

    public StopNotices(EmpireLog log, ResourceRepository resources) {
        this.log = log;
        this.resources = resources;
    }

    /** Un recurso y por qué avisa. */
    private record Cause(StopReason reason, String code) {
    }

    /** Avisa de los edificios que se han parado en este turno. */
    void production(PulseContext context, Colony colony, ColonyStore store, List<ColonyStops.Stop> stops,
                    ColonyEconomy.Catalog catalog) {
        Map<Cause, List<String>> buildings = new LinkedHashMap<>();
        for (ColonyStops.Stop s : stops) {
            buildings.computeIfAbsent(new Cause(s.reason(), s.code()), c -> new ArrayList<>())
                    .add(name(catalog, s.building()));
        }
        buildings.keySet().removeIf(c -> !isNew(store, c.reason(), c.code(), context.atGameSeconds()));
        if (buildings.isEmpty()) {
            return;
        }
        Map<String, String> names = names();
        log.add(context.game(), colony.getOwner(), context.atGameSeconds(), LogKind.NOTICE,
                "Producción parada en " + colony.getName(), buildings.entrySet().stream()
                        .map(e -> sentence(e.getKey(), names) + count(e.getValue()) + ".")
                        .collect(Collectors.joining(" ")));
    }

    /** Avisa de las necesidades básicas que la población no ha podido cubrir en este turno. */
    void needs(PulseContext context, Colony colony, ColonyStore store, List<String> missing) {
        List<String> fresh = missing.stream()
                .filter(code -> isNew(store, StopReason.NEED, code, context.atGameSeconds())).toList();
        if (fresh.isEmpty()) {
            return;
        }
        Map<String, String> names = names();
        log.add(context.game(), colony.getOwner(), context.atGameSeconds(), LogKind.NOTICE,
                "La población pasa necesidad en " + colony.getName(), "No hay bastante: "
                        + fresh.stream().map(c -> names.getOrDefault(c, c)).collect(Collectors.joining(", "))
                        + ". Si no llega, la estabilidad seguirá bajando; por debajo de "
                        + Math.round(StabilityRules.LEAVING_BELOW) + " la población se marcha.");
    }

    /** Si hay que avisar; en todo caso, apunta que el problema sigue. */
    private static boolean isNew(ColonyStore store, StopReason reason, String code, long now) {
        ColonyStock line = store.line(code);
        Long last = line.getStoppedAt(reason);
        line.setStoppedAt(reason, now);
        return last == null || now - last > QUIET_SECONDS;
    }

    private static String sentence(Cause c, Map<String, String> names) {
        String name = names.getOrDefault(c.code(), c.code());
        return c.reason() == StopReason.SPACE ? "Sin espacio para " + name + ": " : "Falta " + name + ": ";
    }

    /** "Mina (2), Refinería". Pura. */
    public static String count(Collection<String> names) {
        Map<String, Long> times = names.stream()
                .collect(Collectors.groupingBy(n -> n, TreeMap::new, Collectors.counting()));
        return times.entrySet().stream().map(e -> e.getValue() > 1 ? e.getKey() + " (" + e.getValue() + ")" : e.getKey())
                .collect(Collectors.joining(", "));
    }

    /** El nombre de un edificio en el catálogo. */
    public static String name(ColonyEconomy.Catalog catalog, ColonyBuilding b) {
        ConstructionType t = catalog.types().get(b.getTypeCode());
        return t == null ? b.getTypeCode() : t.getName();
    }

    private Map<String, String> names() {
        return resources.findAll().stream().collect(Collectors.toMap(Resource::getCode, Resource::getName, (a, b) -> a));
    }
}
