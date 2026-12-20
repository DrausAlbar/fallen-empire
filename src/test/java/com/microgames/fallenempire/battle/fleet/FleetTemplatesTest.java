package com.microgames.fallenempire.battle.fleet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;

import com.microgames.fallenempire.battle.entities.ShipClass;
import com.microgames.fallenempire.battle.entities.ShipSize;
import com.microgames.fallenempire.battle.rules.BattleRules;

class FleetTemplatesTest {

    /** Firma, velocidad y maniobrabilidad del catálogo actual (dic 2026), para comprobar el presupuesto. */
    private static List<ShipClass> catalog() {
        return List.of(
                ship("LIGHT_FIGHTER", "Caza ligero", ShipSize.SMALL, 120, 158, 10),
                ship("HEAVY_FIGHTER", "Caza pesado", ShipSize.SMALL, 600, 100, 7),
                ship("DESTROYER", "Destructor", ShipSize.MEDIUM, 2400, 77, 5),
                ship("CRUISER", "Crucero", ShipSize.MEDIUM, 4800, 55, 2),
                ship("SUPPORT_SHIP", "Nave de apoyo", ShipSize.LARGE, 8000, 52, 2),
                ship("BATTLESHIP", "Acorazado", ShipSize.LARGE, 14600, 37, 1),
                ship("CAPITAL", "Capital", ShipSize.LARGE, 15000, 52, 1));
    }

    private static ShipClass ship(String code, String name, ShipSize size, int signature, int speed, double maneuver) {
        ShipClass c = new ShipClass();
        c.setCode(code);
        c.setName(name);
        c.setSize(size);
        c.setSignature(signature);
        c.setSpeed(speed);
        c.setManeuverability(maneuver);
        return c;
    }

    @Test
    void theFirstFleetIsTheDefaultOne() {
        assertEquals("BALANCED", FleetTemplates.defaultTemplate().code());
        assertEquals("BALANCED", FleetTemplates.orDefault(null).code());
        assertEquals("BALANCED", FleetTemplates.orDefault("NO_EXISTE").code());
        assertEquals("SWARM", FleetTemplates.orDefault("SWARM").code());
    }

    @Test
    void codesAreUniqueAndGroupsFitTheSideLimit() {
        Set<String> codes = new HashSet<>();
        for (FleetTemplates.Template t : FleetTemplates.ALL) {
            assertTrue(codes.add(t.code()), "código repetido " + t.code());
            assertTrue(t.groups().size() <= BattleRules.MAX_GROUPS_PER_SIDE, t.code());
            assertTrue(t.groups().stream().allMatch(g -> g.ships() > 0), t.code());
        }
        assertEquals(3, FleetTemplates.ALL.size());
    }

    @Test
    void everyFleetStaysWithinTheBudget() {
        for (FleetOptions.Option o : FleetOptions.build(catalog())) {
            assertTrue(o.totalValue() <= FleetTemplates.BUDGET, o.code() + " " + o.totalValue());
            assertTrue(o.totalValue() >= FleetTemplates.BUDGET * 0.99, o.code() + " " + o.totalValue());
        }
    }

    @Test
    void optionsListEachGroupWithItsClassAndValue() {
        FleetOptions.Option balanced = FleetOptions.build(catalog()).get(0);
        assertTrue(balanced.isDefault());
        assertEquals(8, balanced.rows().size());
        assertEquals(117, balanced.totalShips());
        FleetOptions.Row first = balanced.rows().get(0);
        assertEquals(0, first.index());
        assertEquals("Capital", first.className());
        assertEquals("LARGE", first.size());
        assertEquals(1, first.ships());
        assertEquals(balanced.totalValue(), balanced.rows().stream().mapToDouble(FleetOptions.Row::value).sum(), 1e-6);
    }

    @Test
    void anUnknownClassShowsItsCodeWithoutValue() {
        FleetOptions.Row row = FleetOptions.row(2, new FleetTemplates.Group("NUEVA", 5), null);
        assertEquals("NUEVA", row.className());
        assertEquals(0, row.value());
    }
}
