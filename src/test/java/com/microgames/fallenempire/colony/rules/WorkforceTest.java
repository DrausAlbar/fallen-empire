package com.microgames.fallenempire.colony.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

/** Grupos de población y su reparto entre los edificios. */
class WorkforceTest {

    private static Workforce.Post auto(long id, int spaces) {
        return new Workforce.Post(id, spaces, null, false);
    }

    private static Workforce.Post fixed(long id, int spaces, int wanted) {
        return new Workforce.Post(id, spaces, wanted, false);
    }

    @Test
    void onlyWholeGroupsCount() {
        assertEquals(13, Workforce.groupsOf(1327));
        assertEquals(0, Workforce.groupsOf(99.9));
        assertEquals(1, Workforce.groupsOf(100));
    }

    @Test
    void automaticBuildingsTakeOneGroupEachAndTheRestIsIdle() {
        assertEquals(Map.of(1L, 2, 2L, 1, 3L, 2), Workforce.assign(5, List.of(auto(1, 4), auto(2, 1), auto(3, 4)))
                .assigned());
        Workforce rich = Workforce.assign(13, List.of(auto(1, 4), auto(2, 1), auto(3, 4)));
        assertEquals(9, rich.workers());
        assertEquals(4, rich.idle());
    }

    @Test
    void fixedGoFirstThenEnergyThenTheOthers() {
        List<Workforce.Post> posts = List.of(auto(1, 2), new Workforce.Post(2, 2, null, true), fixed(3, 4, 3));
        assertEquals(Map.of(1L, 1, 2L, 2, 3L, 3), Workforce.assign(6, posts).assigned());
        assertEquals(Map.of(1L, 0, 2L, 0, 3L, 2), Workforce.assign(2, posts).assigned(), "si baja la población");
        assertEquals(0.75, Workforce.assign(6, posts).staffing(3));
        assertEquals(1, Workforce.assign(6, posts).staffing(99), "un edificio sin espacios no necesita a nadie");
    }

    @Test
    void groupsAlreadyFixedElsewhereCannotBeFixedAgain() {
        List<Workforce.Post> posts = List.of(auto(1, 4), fixed(2, 4, 3));
        assertNull(Workforce.fixProblem(5, posts, 1, 2));
        assertEquals(Workforce.NO_GROUPS_LEFT, Workforce.fixProblem(5, posts, 1, 3));
        assertNull(Workforce.fixProblem(1, posts, 1, 0), "quitar siempre se puede");
        assertEquals(Workforce.NOT_A_WORKPLACE, Workforce.fixProblem(5, posts, 9, 1));
    }
}
