package com.microgames.fallenempire.warfare;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;

import com.microgames.fallenempire.colony.Colony;
import com.microgames.fallenempire.colony.ColonyBuilding;
import com.microgames.fallenempire.colony.ColonyBuildingRepository;
import com.microgames.fallenempire.colony.ColonyRepository;
import com.microgames.fallenempire.colony.catalog.ConstructionKind;
import com.microgames.fallenempire.colony.catalog.ConstructionType;
import com.microgames.fallenempire.colony.catalog.ConstructionTypeRepository;
import com.microgames.fallenempire.warfare.rules.DefenseRules;

/**
 * Las defensas de las colonias de una partida (docs/plan-colonias.md 7.4, {@link DefenseRules}): las que están en
 * servicio por sistema, para los encuentros y el combate, y su reparación fuera de combate.
 */
@Component
public class ColonyDefenses {

    private final ColonyRepository colonies;
    private final ColonyBuildingRepository buildings;
    private final ConstructionTypeRepository types;

    public ColonyDefenses(ColonyRepository colonies, ColonyBuildingRepository buildings,
                          ConstructionTypeRepository types) {
        this.colonies = colonies;
        this.buildings = buildings;
        this.types = types;
    }

    /** Un edificio de defensa: su colonia, la clase que pone en combate y las unidades en servicio. */
    public record Defense(Colony colony, ColonyBuilding building, String classCode, int units) {

        public long systemId() {
            return colony.getPlanet().getSystem().getId();
        }
    }

    /** Todos los edificios de defensa de la partida (también los que no tienen unidades), por sistema y en orden. */
    public Map<Long, List<Defense>> bySystem(long gameId) {
        Map<String, ConstructionType> defenseTypes = types.findAllByOrderByCode().stream()
                .filter(t -> t.getKind() == ConstructionKind.DEFENSE && !t.getDefenseClass().isBlank())
                .collect(Collectors.toMap(ConstructionType::getCode, t -> t));
        Map<Long, List<Defense>> out = new TreeMap<>();
        if (defenseTypes.isEmpty()) {
            return out;
        }
        for (Colony c : colonies.findByGameIdOrderById(gameId)) {
            for (ColonyBuilding b : buildings.findByColonyIdOrderById(c.getId())) {
                ConstructionType t = defenseTypes.get(b.getTypeCode());
                if (t != null) {
                    Defense d = new Defense(c, b, t.getDefenseClass(),
                            DefenseRules.units(b.getLevel(), t.getDefenseUnits(), b.getDefenseLost()));
                    out.computeIfAbsent(d.systemId(), k -> new ArrayList<>()).add(d);
                }
            }
        }
        return out;
    }

    /** Repara las defensas de los sistemas sin combate abierto. */
    public void repair(Map<Long, List<Defense>> bySystem, Set<Long> fighting) {
        bySystem.forEach((system, list) -> {
            if (fighting.contains(system)) {
                return;
            }
            for (Defense d : list) {
                ColonyBuilding b = d.building();
                if (b.getDefenseLost() > 0) {
                    b.setDefenseLost(DefenseRules.afterRepair(b.getDefenseLost()));
                    if (b.getDefenseLost() == 0) {
                        b.setDefenseDamage(0);
                    }
                }
            }
        });
    }
}
